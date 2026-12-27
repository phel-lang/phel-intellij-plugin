package org.phellang.integration.psi

import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.impl.PsiManagerEx
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelList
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

    private fun use(file: PsiFile, text: String): PhelSymbol = symbols(file, text).last()

    private fun symbols(file: PsiFile, text: String): List<PhelSymbol> =
        PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).filter { it.text == text }

    private fun targets(symbol: PhelSymbol): List<PsiElement> =
        (symbol.reference as PsiPolyVariantReference).multiResolve(false).mapNotNull { it.element }

    private fun fileOf(element: PsiElement?): String? = element?.containingFile?.virtualFile?.path

    private fun parsed(file: VirtualFile): PsiFileImpl = psiManager.findFile(file) as PsiFileImpl

    /** As the garbage collector does with a file that no editor shows. */
    private fun forgetParsed(vararg files: VirtualFile) {
        val fileManager = (psiManager as PsiManagerEx).fileManager
        WriteAction.run<Throwable> { files.forEach { fileManager.setViewProvider(it, null) } }
    }

    private fun replaceText(file: PsiFile, text: String) {
        val documents = PsiDocumentManager.getInstance(project)
        WriteCommandAction.runWriteCommandAction(project) { documents.getDocument(file)!!.setText(text) }
        documents.commitAllDocuments()
    }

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

    /** Phel 1.0 warns: "helper already refers to: #'util/helper, being replaced by: #'main/helper". */
    fun testADefinitionOfTheFileWinsOverARefer() {
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val main = file(
            "main",
            "(ns ${ns("main")}\n  (:require ${ns("util")} :refer [helper]))\n(defn helper [] 2)\n(defn f [] (helper))\n",
        )

        assertEquals(listOf(main.virtualFile.path), targets(use(main, "helper")).map(::fileOf))

        val inTheRefer = symbols(main, "helper").first()
        assertEquals(listOf(util.virtualFile.path), targets(inTheRefer).map(::fileOf))
    }

    fun testADefinitionInAnotherFileOfTheNamespaceWinsOverARefer() {
        file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val main = file("main", "(ns ${ns("main")}\n  (:require ${ns("util")} :refer [helper]))\n(defn f [] (helper))\n")
        val more = file("main_more", "(in-ns ${ns("main")})\n(defn helper [] 2)\n")

        assertEquals(listOf(more.virtualFile.path), targets(use(main, "helper")).map(::fileOf))
    }

    fun testADefinitionTheCompilerNeverSeesHidesNothing() {
        val core = vendorFile("core.phel", "(ns phel.core)\n(defn map [f xs] xs)\n")
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n")
        val wrappers =
            listOf("#_%s", "(comment %s)", "(comment (do %s))", "'%s", "(defmacro m [] `%s)", "#?(:clj %s :phel nil)")

        for ((i, wrapper) in wrappers.withIndex()) {
            val main = file(
                "main$i",
                "(ns ${ns("main$i")}\n  (:require ${ns("util")} :refer [helper]))\n" +
                    "${wrapper.format("(defn helper [] 2)")}\n${wrapper.format("(defn map [] 2)")}\n" +
                    "(defn f [] (map helper []))\n",
            )

            assertEquals(wrapper, listOf(util.virtualFile.path), targets(use(main, "helper")).map(::fileOf))
            assertEquals(wrapper, listOf(core.virtualFile.path), targets(use(main, "map")).map(::fileOf))
        }
    }

    /** Phel reads a file from top to bottom. */
    fun testADefinitionFurtherDownHidesNothing() {
        val core = vendorFile("core.phel", "(ns phel.core)\n(defn map [f xs] xs)\n").virtualFile.path
        val util = file("util", "(ns ${ns("util")})\n(defn helper [] 1)\n").virtualFile.path
        val file = file(
            "main",
            "(ns ${ns("main")}\n  (:require ${ns("util")} :refer [helper]))\n(defn f [] (map helper later))\n" +
                "(defn helper [] 2)\n(defn map [f xs] (map f xs))\n(def later [])\n",
        )
        val main = file.virtualFile.path
        fun target(name: String, index: Int): String? = fileOf(targets(symbols(file, name)[index]).single())

        assertEquals(util, target("helper", 1))
        assertEquals(core, target("map", 0))
        assertEquals("a function that calls itself", main, target("map", 2))
        assertEquals("a name that only this file has", main, target("later", 0))
    }

    fun testADeclareAboveTheUseIsEnoughToHideACoreFunction() {
        vendorFile("core.phel", "(ns phel.core)\n(defn count [xs] 1)\n")
        val forms = listOf("(declare count)", "(defn f [] (count 1 2))", "(defn count [a b] a)")
        val main = file("main", "(ns ${ns("main")})\n${forms.joinToString("\n")}\n")

        val targets = targets(symbols(main, "count")[1]).map { PsiTreeUtil.getParentOfType(it, PhelList::class.java)?.text }

        assertEquals(listOf(forms[0], forms[2]), targets)
    }

    fun testADefinitionHidesACoreFunctionInItsOwnMetadata() {
        vendorFile("core.phel", "(ns phel.core)\n(defn count [xs] 1)\n")
        val main = file("main", "(ns ${ns("main")})\n(def ^{:size (count [1 2])} count 5)\n")

        assertEquals(listOf(main.virtualFile.path), targets(symbols(main, "count").first()).map(::fileOf))
    }

    fun testTheNameOfTheNamespaceIsNoDefinition() {
        val util = file("util", "(ns ${ns("util")})\n(defn config [] 1)\n")
        val config = file("config", "(ns config\n  (:require ${ns("util")} :refer [config]))\n(defn f [] (config))\n")

        assertEquals(listOf(util.virtualFile.path), targets(use(config, "config")).map(::fileOf))
    }

    fun testTheNameOfAnNsFormLeadsToItself() {
        val config = file("config", "(ns ${ns("config")})\n(defn f [] 1)\n")

        assertEquals(listOf(use(config, ns("config"))), targets(use(config, ns("config"))))
    }

    fun testTheNameOfAnInNsFormLeadsToTheNsForm() {
        val util = file("util", "(ns ${ns("util")})\n(defn base [] 1)\n")
        val extra = file("util_extra", "(in-ns ${ns("util")})\n(defn extra [] 2)\n")

        assertEquals(listOf(use(util, ns("util"))), targets(use(extra, ns("util"))))
        assertEmpty(problemsIn(extra, PhelUnresolvedSymbolInspection::class.java))
    }

    fun testTheNameThatAMacroGivesANamespaceIsALocal() {
        val main = file("main", "(ns ${ns("main")})\n(defmacro in-new [title] `(ns ~title))\n")
        val (parameter, use) = symbols(main, "title")

        assertEquals(listOf(parameter), targets(use))
    }

    /** Without the sources of Phel in the project. */
    fun testADefinitionInACommentIsNotFoundForAFunctionOfPhel() {
        val main = file(
            "main",
            "(ns ${ns("main")}\n  (:require phel.string :refer [join]))\n" +
                "(comment (defn map [] 1))\n#_(defn join [] 1)\n(defn f [] (map join []))\n",
        )

        assertEmpty(targets(use(main, "map")))
        assertEmpty(targets(use(main, "join")))
    }

    fun testADefinitionInACommentIsFoundWhenNothingElseHasItsName() {
        val main = file("main", "(ns ${ns("main")})\n(comment\n  (defn helper [] 1)\n  (helper))\n")

        assertEquals(listOf(main.virtualFile.path), targets(use(main, "helper")).map(::fileOf))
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

    /** `phel.core` has about 30 files. */
    fun testACoreNameIsLookedUpInTheFileThatDefinesItOnly() {
        val numbers = vendorFile("core/numbers.phel", "(in-ns phel.core)\n(defn inc [x] x)\n").virtualFile
        val lists = vendorFile("core/lists.phel", "(in-ns phel.core)\n(defn map [f xs] xs)\n").virtualFile
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (map inc [1]))\n")
        targets(use(main, "inc"))
        forgetParsed(numbers, lists)

        assertEquals(listOf(lists.path), targets(use(main, "map")).map(::fileOf))

        assertFalse(parsed(numbers).isContentsLoaded)
    }

    fun testADefinitionThatIsNotSavedYetIsFound() {
        val core = vendorFile("core.phel", "(ns phel.core)\n(defn inc [x] x)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (map inc [1]))\n")
        assertEmpty(targets(use(main, "map")))

        replaceText(core, "(ns phel.core)\n(defn map [f xs] xs)\n")
        forgetParsed(core.virtualFile)

        assertEquals(listOf(core.virtualFile.path), targets(use(main, "map")).map(::fileOf))
        assertEmpty(targets(use(main, "inc")))
    }

    fun testANameThatIsLookedUpBeforeAnEditIsCommittedIsFoundAfterwards() {
        val core = vendorFile("core.phel", "(ns phel.core)\n(defn inc [x] x)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (map inc [1]))\n")
        val documents = PsiDocumentManager.getInstance(project)

        WriteCommandAction.runWriteCommandAction(project) {
            documents.getDocument(core)!!.setText("(ns phel.core)\n(defn map [f xs] xs)\n")
            assertEmpty(targets(use(main, "map")))
        }
        documents.commitAllDocuments()

        assertEquals(listOf(core.virtualFile.path), targets(use(main, "map")).map(::fileOf))
    }

    fun testADefinitionThatAQuickFixDeletesIsGoneBeforeTheDocumentFollows() {
        val core = vendorFile("core.phel", "(ns phel.core)\n(defn map [f xs] xs)\n")
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (map inc [1]))\n")
        assertSize(1, targets(use(main, "map")))

        WriteCommandAction.runWriteCommandAction(project) {
            PsiTreeUtil.getChildrenOfTypeAsList(core, PhelList::class.java).last().delete()
            assertEmpty(targets(use(main, "map")))
        }
    }

    fun testAFileThatIsWrittenOutsideTheEditorIsReadAgain() {
        val core = vendorFile("core.phel", "(ns phel.core)\n(defn inc [x] x)\n").virtualFile
        val main = file("main", "(ns ${ns("main")})\n(defn f [] (map inc [1]))\n")
        assertEmpty(targets(use(main, "map")))
        forgetParsed(core)

        WriteAction.run<Throwable> { VfsUtil.saveText(core, "(ns phel.core)\n(defn map [f xs] xs)\n") }

        assertEquals(listOf(core.path), targets(use(main, "map")).map(::fileOf))
        assertEmpty(targets(use(main, "inc")))
    }

    fun testAnExcludedFileThatLeavesPhelCoreIsNotSearched() {
        withExcludedPhelFile("core/lists.phel", "(in-ns phel.core)\n(defn map [f xs] xs)\n") {
            val lists = myFixture.findFileInTempDir("vendor/phel-lang/phel-lang/src/phel/core/lists.phel")
            val main = file("main", "(ns ${ns("main")})\n(defn f [] (map inc [1]))\n")
            assertEquals(listOf(lists.path), targets(use(main, "map")).map(::fileOf))

            replaceText(parsed(lists), "(ns phel.core.lists)\n(defn map [f xs] xs)\n")

            assertEmpty(targets(use(main, "map")))
        }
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
