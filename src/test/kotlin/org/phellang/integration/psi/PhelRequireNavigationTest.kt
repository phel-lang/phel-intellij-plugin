package org.phellang.integration.psi

import com.intellij.psi.PsiManager
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

class PhelRequireNavigationTest : PhelIntegrationTestCase() {
    fun testRequireResolvesToTargetNamespaceDeclaration() {
        myFixture.addFileToProject("src/util.phel", "(ns app\\util)\n(defn helper [] 1)\n")
        val caller = myFixture.addFileToProject(
            "src/main.phel", "(ns app\\main\n  (:require app\\util))\n"
        )

        val target = resolveAtMarker(caller, "app\\util)")
        assertTrue("require should resolve to the ns name symbol", target is PhelSymbol)
        assertEquals("app\\util", (target as PhelSymbol).text)
        assertEquals("util.phel", target.containingFile.name)
    }

    fun testRequireWithVectorSpecResolves() {
        myFixture.addFileToProject("src/math.phel", "(ns app\\math)\n")
        val caller = myFixture.addFileToProject(
            "src/main.phel", "(ns app\\main\n  (:require [app\\math :as m]))\n"
        )

        val target = resolveAtMarker(caller, "app\\math :as")
        assertTrue(target is PhelSymbol)
        assertEquals("math.phel", (target as PhelSymbol).containingFile.name)
    }

    fun testRequireVendorNamespaceDotForm() {
        myFixture.addFileToProject("composer.json", "{}")
        myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/string.phel", "(ns phel\\string)\n")
        val caller = myFixture.addFileToProject(
            "src/main.phel", "(ns app\\main\n  (:require phel.string))\n"
        )

        val target = resolveAtMarker(caller, "phel.string)")
        assertTrue("(:require phel.string) should resolve to the vendor file", target is PhelSymbol)
        assertEquals("string.phel", (target as PhelSymbol).containingFile.name)
    }

    fun testRequireVendorNamespaceBackslashForm() {
        myFixture.addFileToProject("composer.json", "{}")
        myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/string.phel", "(ns phel\\string)\n")
        val caller = myFixture.addFileToProject(
            "src/main.phel", "(ns app\\main\n  (:require phel\\string))\n"
        )

        val target = resolveAtMarker(caller, "phel\\string)")
        assertTrue(target is PhelSymbol)
        assertEquals("string.phel", (target as PhelSymbol).containingFile.name)
    }

    fun testRequireOfAClojureNameResolvesToThePhelNamespace() {
        myFixture.addFileToProject("composer.json", "{}")
        myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/string.phel", "(ns phel.string)\n")
        val caller = myFixture.addFileToProject("src/main.phel", "(ns app.main\n  (:require clojure.string))\n")

        assertEquals("string.phel", resolveAtMarker(caller, "clojure.string)")?.containingFile?.name)
    }

    /** A Phel release can add a namespace before the plugin lists it. */
    fun testRequireOfAVendorNamespaceThePluginDoesNotListResolves() {
        myFixture.addFileToProject("composer.json", "{}")
        myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/newer.phel", "(ns phel.newer)\n")
        val caller = myFixture.addFileToProject("src/main.phel", "(ns app.main\n  (:require phel.newer))\n")

        assertEquals("newer.phel", resolveAtMarker(caller, "phel.newer)")?.containingFile?.name)

        val clojureCaller = myFixture.addFileToProject("src/other.phel", "(ns app.other\n  (:require clojure.newer))\n")
        assertEquals("newer.phel", resolveAtMarker(clojureCaller, "clojure.newer)")?.containingFile?.name)
    }

    /** As in a repository of several packages, where one of them uses Phel. */
    fun testRequireResolvesIntoTheVendorFolderThatHoldsPhel() {
        for (packageFolder in listOf("api", "docs", "lib", "shop", "web")) {
            val inVendor = if (packageFolder == "lib") "phel-lang/phel-lang/src/phel/string.phel" else "autoload.php"
            myFixture.addFileToProject("$packageFolder/composer.json", "{}")
            myFixture.addFileToProject("$packageFolder/vendor/$inVendor", "(ns phel.string)\n")
        }
        val caller = myFixture.addFileToProject("lib/src/main.phel", "(ns app.main\n  (:require phel.string))\n")

        assertEquals("string.phel", resolveAtMarker(caller, "phel.string)")?.containingFile?.name)
    }

    fun testRequireOfAClojureNamespaceOfTheProjectResolves() {
        myFixture.addFileToProject("src/clojure/data/csv.phel", "(ns clojure.data.csv)\n")
        val caller = myFixture.addFileToProject("src/main.phel", "(ns app.main\n  (:require clojure.data.csv))\n")

        assertEquals("csv.phel", resolveAtMarker(caller, "clojure.data.csv)")?.containingFile?.name)
    }

    fun testADiscardedRequireResolves() {
        myFixture.addFileToProject("src/kit.phel", "(ns kit)\n")
        val caller = myFixture.addFileToProject("src/main.phel", "(ns app.main\n  (:require #_[kit :as k] #_kit))\n")

        assertEquals("kit.phel", resolveAtMarker(caller, "kit :as")?.containingFile?.name)
        assertEquals("kit.phel", resolveAtMarker(caller, "kit)")?.containingFile?.name)
    }

    fun testAnAliasAndAReferredNameAreNoNamespaces() {
        myFixture.addFileToProject("src/kit.phel", "(ns kit)\n")
        myFixture.addFileToProject("src/hammer.phel", "(ns hammer)\n")
        myFixture.addFileToProject("src/tools.phel", "(ns app.tools)\n(defn hammer [] 1)\n")

        for ((i, spec) in listOf(
            "app.tools :as kit :refer [hammer]", "[app.tools :as kit :refer [hammer]]",
            "#_[app.tools :as kit :refer [hammer]]", "#?(:phel [app.tools :as kit :refer [hammer]])",
        ).withIndex()) {
            val caller = myFixture.addFileToProject("src/main$i.phel", "(ns app.main$i\n  (:require $spec))\n")

            assertNull(spec, resolveAtMarker(caller, "kit :refer"))
            assertFalse(spec, resolveAtMarker(caller, "hammer]")?.containingFile?.name == "hammer.phel")
        }
    }

    private fun resolveAtMarker(file: com.intellij.psi.PsiFile, marker: String): com.intellij.psi.PsiElement? {
        val phelFile = PsiManager.getInstance(project).findFile(file.virtualFile) as PhelFile
        val offset = phelFile.text.indexOf(marker) + 1 // inside the namespace symbol
        return phelFile.findReferenceAt(offset)?.resolve()
    }
}
