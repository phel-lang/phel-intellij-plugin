package org.phellang.integration.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol

/**
 * As `SymbolResolver::resolveWithoutAlias`: a bare name is a local, a `:refer`'d definition, one of the current
 * namespace or one of `phel.core`. Fixtures prefix namespaces and paths with the test name, as tests share
 * one light project and the namespace lookup is project-wide.
 */
class PhelCrossFileResolutionTest : PhelIntegrationTestCase() {

    private val prefix: String get() = getTestName(true).lowercase()

    private fun ns(short: String) = "$prefix.$short"

    private fun file(short: String, text: String): PsiFile =
        myFixture.addFileToProject("src/$prefix/$short.phel", text)

    private fun vendorFile(relative: String, text: String): PsiFile {
        if (myFixture.findFileInTempDir("composer.json") == null) myFixture.addFileToProject("composer.json", "{}")
        return myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/$relative", text)
    }

    private fun use(file: PsiFile, text: String): PhelSymbol =
        PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).last { it.text == text }

    private fun targets(symbol: PhelSymbol): List<PsiElement> =
        (symbol.reference as PsiPolyVariantReference).multiResolve(false).mapNotNull { it.element }

    private fun fileOf(element: PsiElement?): String? = element?.containingFile?.virtualFile?.path

    fun testANameDefinedOnlyInAnUnrequiredNamespaceHasNoTarget() {
        file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (helper))\n")

        assertEmpty(targets(use(main, "helper")))
    }

    fun testAReferredNameResolvesOnlyIntoTheReferredNamespace() {
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        file("other", "(ns ${ns("other")})\n(defn helper [] 2)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require ${ns("util")} :refer [helper]))\n(defn f [] (helper))\n")

        val found = targets(use(main, "helper"))

        assertEquals(1, found.size)
        assertEquals(util.virtualFile.path, fileOf(found.single()))
    }

    /** The vector entry the compiler also accepts (`NsSymbol::analyzeRequireVectorEntry`). */
    fun testAVectorEntryReferResolvesIntoTheReferredNamespace() {
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require [${ns("util")} :refer [helper]]))\n(defn f [] (helper))\n")

        assertEquals(util.virtualFile.path, fileOf(use(main, "helper").reference?.resolve()))
    }

    fun testAReferredPrivateDefinitionHasNoTarget() {
        file("util", "(ns ${ns("util")})\n(defn- secret [] 1)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require ${ns("util")} :refer [secret]))\n(defn f [] (secret))\n")

        assertEmpty(targets(use(main, "secret")))
    }

    fun testACoreNameResolvesToPhelCoreEvenWhenAnotherNamespaceDefinesIt() {
        val core = vendorFile("core.phel", "(ns phel.core)\n(defn map [f xs] xs)\n")
        file("other", "(ns ${ns("other")})\n(defn map [x] x)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (map inc [1]))\n")

        val found = targets(use(main, "map"))

        assertEquals(1, found.size)
        assertEquals(core.virtualFile.path, fileOf(found.single()))
    }

    /** The compiler checks refers before the current namespace (`SymbolResolver.php:273`). */
    fun testAReferWinsOverASameFileDefinition() {
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val main = file(
            "main",
            "(ns ${ns("main")}\n  (:require ${ns("util")} :refer [helper]))\n(defn helper [] 2)\n(defn f [] (helper))\n",
        )

        assertEquals(util.virtualFile.path, fileOf(use(main, "helper").reference?.resolve()))
    }

    fun testAQualifiedNameReachesAFileThatJoinsTheNamespaceWithInNs() {
        file("util", "(ns ${ns("util")})\n(defn base [] 1)\n")
        val extra = file("util_extra", "(in-ns ${ns("util")})\n(defn extra [] 2)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require ${ns("util")} :as u))\n(defn f [] (u/extra))\n")

        assertEquals(extra.virtualFile.path, fileOf(use(main, "u/extra").reference?.resolve()))
    }

    fun testAPrivateDefinitionInAnotherFileOfTheSameNamespaceResolves() {
        val util = file("util", "(ns ${ns("util")})\n(defn f [] (hidden))\n")
        val extra = file("util_extra", "(in-ns ${ns("util")})\n(defn- hidden [] 1)\n")

        assertEquals(extra.virtualFile.path, fileOf(use(util, "hidden").reference?.resolve()))
    }

    fun testAStandardLibraryReferResolvesToTheStandardLibraryFile() {
        val string = vendorFile("string.phel", "(ns phel.string)\n(defn join [sep xs] xs)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require phel.string :refer [join]))\n(defn f [] (join \",\" [1]))\n")

        assertEquals(string.virtualFile.path, fileOf(use(main, "join").reference?.resolve()))
    }

    fun testACurrentFileDefinitionResolvesFirst() {
        file("other", "(ns ${ns("other")})\n(defn helper [] 2)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn helper [] 1)\n(defn f [] (helper))\n")

        assertEquals(main.virtualFile.path, fileOf(use(main, "helper").reference?.resolve()))
    }

    /** A qualifier that is no alias names the namespace literally (`SymbolResolver::resolveWithAlias`). */
    fun testAFullyQualifiedNameResolvesWithoutARequire() {
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (${ns("util")}/helper))\n")

        assertEquals(util.virtualFile.path, fileOf(use(main, "${ns("util")}/helper").reference?.resolve()))
    }

    fun testAFullyQualifiedNameResolvesAlongsideItsRequire() {
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require ${ns("util")}))\n(defn f [] (${ns("util")}/helper))\n")

        assertEquals(util.virtualFile.path, fileOf(use(main, "${ns("util")}/helper").reference?.resolve()))
    }

    fun testAFullyQualifiedNameResolvesAlongsideAnAlias() {
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require ${ns("util")} :as u))\n(defn f [] (${ns("util")}/helper))\n")

        assertEquals(util.virtualFile.path, fileOf(use(main, "${ns("util")}/helper").reference?.resolve()))
    }

    fun testAnAliasOfAProjectNamespaceNeverReachesTheStandardLibrary() {
        vendorFile("string.phel", "(ns phel.string)\n(defn join [sep xs] xs)\n")
        val own = file("string", "(ns ${ns("string")})\n(defn join [a b] a)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require ${ns("string")} :as s))\n(defn f [] (s/join 1 2))\n")

        assertEquals(listOf(own.virtualFile.path), targets(use(main, "s/join")).map(::fileOf))
    }

    fun testAnUnrequiredStandardLibraryQualifierReachesTheVendorFile() {
        val string = vendorFile("string.phel", "(ns phel.string)\n(defn join [sep xs] xs)\n")
        val coercer = vendorFile("schema/coercer.phel", "(ns phel.schema.coercer)\n(defn coerce [x] x)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (string/join \",\" [1]) (schema.coercer/coerce 1))\n")

        assertEquals(string.virtualFile.path, fileOf(use(main, "string/join").reference?.resolve()))
        assertEquals(coercer.virtualFile.path, fileOf(use(main, "schema.coercer/coerce").reference?.resolve()))
    }

    /** A Phel release can add a namespace before the plugin lists it. */
    fun testAVendorNamespaceThePluginDoesNotListResolves() {
        val newer = vendorFile("newer.phel", "(ns phel.newer)\n(defn go [] 1)\n")
        val required = file("required", "(ns ${ns("required")}\n  (:require phel.newer :as n))\n(defn f [] (n/go))\n")
        val unrequired = file("unrequired", "(ns ${ns("unrequired")})\n(defn f [] (newer/go))\n")

        assertEquals(newer.virtualFile.path, fileOf(use(required, "n/go").reference?.resolve()))
        assertEquals(newer.virtualFile.path, fileOf(use(unrequired, "newer/go").reference?.resolve()))
    }

    /** Phel's own repository has no Phel under `vendor/`: `phel.core` is a namespace of the project there. */
    fun testACoreNameResolvesIntoAProjectThatDeclaresPhelCore() {
        val core = file("core", "(ns phel.core)\n(defn $prefix-fn [] 1)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] ($prefix-fn))\n")

        assertEquals(core.virtualFile.path, fileOf(use(main, "$prefix-fn").reference?.resolve()))
    }

    /** Without a require, the qualifier is matched against short namespace names. */
    fun testAnUnrequiredQualifierStillResolvesByShortNamespace() {
        // A dot-free namespace, so its short name is unique to this test too.
        val lib = "${prefix}lib"
        val util = file("lib", "(ns $lib)\n(defn helper [] 1)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] ($lib/helper))\n")

        assertEquals(util.virtualFile.path, fileOf(use(main, "$lib/helper").reference?.resolve()))
    }
}
