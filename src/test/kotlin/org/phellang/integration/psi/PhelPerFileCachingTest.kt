package org.phellang.integration.psi

import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Document
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.PhelVendorUtils
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.references.PhelDefinitionFinder
import org.phellang.language.psi.references.PhelLocalScopeResolver
import org.phellang.language.psi.references.PhelUsageFinder
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * What the per-file caches keep, and what invalidates them.
 *
 * Every per-file value used to depend on the global PSI modification count, so a keystroke in any
 * file threw away every other file's cached `ns` form, alias map and definitions, and the next
 * project-wide lookup rebuilt them all. They now depend on their own file only. These pin both
 * directions: another file's edit keeps the cache, the file's own edit refreshes it.
 */
class PhelPerFileCachingTest : PhelIntegrationTestCase() {

    private fun phelFile(path: String, text: String): PhelFile = myFixture.addFileToProject(path, text) as PhelFile

    private fun edit(file: PhelFile, change: (Document) -> Unit) {
        val documentManager = PsiDocumentManager.getInstance(project)
        val document = documentManager.getDocument(file)!!
        WriteCommandAction.runWriteCommandAction(project) { change(document) }
        documentManager.commitDocument(document)
    }

    /** A fresh list comes back from every compute, so the same instance means the cache survived. */
    fun testEditingOneFileKeepsAnotherFilesCaches() {
        val other = phelFile("src/other.phel", "(ns app.other\n  (:require app.util :as u))\n")
        val edited = phelFile("src/edited.phel", "(ns app.edited)\n(defn f [] 1)\n")
        val before = PhelNamespaceUtils.extractImports(other)

        edit(edited) { it.insertString(it.textLength, "(defn g [] 2)\n") }

        assertSame(before, PhelNamespaceUtils.extractImports(other))
    }

    fun testEditingAFileRefreshesItsOwnCaches() {
        val file = phelFile("src/own.phel", "(ns app.own\n  (:require app.util :as u))\n")
        assertEquals("app.util", PhelNamespaceUtils.importedNamespaceFor(file, "u"))

        edit(file) { document ->
            val at = document.text.indexOf(":as u") + ":as ".length
            document.replaceString(at, at + 1, "v")
        }

        assertEquals("app.util", PhelNamespaceUtils.importedNamespaceFor(file, "v"))
        assertNull("the old alias must not survive the edit", PhelNamespaceUtils.importedNamespaceFor(file, "u"))
    }

    fun testTheDefinitionsOfAFileAreCollectedOnce() {
        val file = phelFile("src/defs.phel", "(ns app.defs)\n(defn helper [] 1)\n")

        assertSame(
            PhelDefinitionFinder.collectDefinitionsIn(file, "helper"),
            PhelDefinitionFinder.collectDefinitionsIn(file, "helper"),
        )
    }

    fun testADefinitionAddedByAnEditIsFound() {
        val file = phelFile("src/later.phel", "(ns app.later)\n(defn helper [] 1)\n")
        assertEmpty(PhelDefinitionFinder.collectDefinitionsIn(file, "later"))

        edit(file) { it.insertString(it.textLength, "(defn later [] 2)\n") }

        assertEquals(listOf("later"), PhelDefinitionFinder.collectDefinitionsIn(file, "later").map { it.text })
    }

    /** The cached lookup must answer exactly what walking every list did: nested forms too, in document order. */
    fun testTheCachedLookupMatchesTheFullWalk() {
        val file = phelFile(
            "src/walk.phel",
            "(ns app.walk)\n(def x 1)\n(comment (def x 2))\n(defn f [] (def x 3))\n(defn x [] 4)\n(def y 5)\n",
        )

        for (name in listOf("x", "y", "f", "missing")) {
            val walked = PsiTreeUtil.findChildrenOfType(file, PhelList::class.java)
                .flatMap(PhelDefinitionFinder::definitionsIn)
                .mapNotNull { (defined, symbol) -> symbol.takeIf { defined == name } }

            assertEquals("definitions of '$name'", walked, PhelDefinitionFinder.collectDefinitionsIn(file, name))
        }
        assertEquals(4, PhelDefinitionFinder.collectDefinitionsIn(file, "x").size)
    }

    fun testTheParametersOfAFileAreCollectedOnce() {
        val file = phelFile("src/params.phel", "(ns app.params)\n(defn f [x] x)\n")

        assertSame(
            PhelLocalScopeResolver.findAllParametersIn(file, "x"),
            PhelLocalScopeResolver.findAllParametersIn(file, "x"),
        )
    }

    /** Destructured and nested parameters too, in document order, exactly as the full walk found them. */
    fun testTheCachedParameterLookupMatchesTheFullWalk() {
        val file = phelFile(
            "src/paramwalk.phel",
            "(ns app.paramwalk)\n(defn f [x {:keys [y]}] (fn [x z] x))\n(defn g [[x & more]] more)\n(def h 1)\n",
        )

        for (name in listOf("x", "y", "z", "more", "h", "missing")) {
            val walked = PsiTreeUtil.findChildrenOfType(file, PhelList::class.java)
                .flatMap { list ->
                    PhelParameterAnalyzer.findParameterVector(list)
                        ?.let(PhelDestructuringAnalyzer::parameterSymbols)
                        .orEmpty()
                }
                .filter { name == it.text }

            assertEquals("parameters named '$name'", walked, PhelLocalScopeResolver.findAllParametersIn(file, name))
        }
        assertEquals(3, PhelLocalScopeResolver.findAllParametersIn(file, "x").size)
    }

    fun testAParameterAddedByAnEditIsFound() {
        val file = phelFile("src/paramedit.phel", "(ns app.paramedit)\n(defn f [x] x)\n")
        assertEmpty(PhelLocalScopeResolver.findAllParametersIn(file, "fresh"))

        edit(file) { it.insertString(it.textLength, "(defn g [fresh] fresh)\n") }

        assertEquals(listOf("fresh"), PhelLocalScopeResolver.findAllParametersIn(file, "fresh").map { it.text })
    }

    fun testTheSymbolsOfANameInAFileAreCollectedOnce() {
        val file = phelFile("src/usages.phel", "(ns app.usages)\n(defn helper [] 1)\n(defn f [] (helper))\n")

        assertSame(PhelUsageFinder.symbolsNamed(file, "helper"), PhelUsageFinder.symbolsNamed(file, "helper"))
    }

    /** What the full walk matched: a qualified use by its name part, no type tags, in document order. */
    fun testTheCachedUsageLookupMatchesTheFullWalk() {
        val file = phelFile(
            "src/usagewalk.phel",
            "(ns app.usagewalk)\n(defn helper [^helper h] h)\n(defn f [] (helper) (u/helper) [helper])\n",
        )

        for (name in listOf("helper", "h", "f", "missing")) {
            val walked = PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)
                .filter { name == PhelPsiUtils.getName(it) && !PhelTypeTags.isTypeTag(it) }

            assertEquals("symbols named '$name'", walked, PhelUsageFinder.symbolsNamed(file, name))
        }
        assertEquals(4, PhelUsageFinder.symbolsNamed(file, "helper").size)
    }

    fun testAUseAddedByAnEditIsFound() {
        val file = phelFile("src/usageedit.phel", "(ns app.usageedit)\n(defn helper [] 1)\n")
        assertEquals(1, PhelUsageFinder.symbolsNamed(file, "helper").size)

        edit(file) { it.insertString(it.textLength, "(defn g [] (helper))\n") }

        assertEquals(2, PhelUsageFinder.symbolsNamed(file, "helper").size)
    }

    fun testTheStdlibFolderIsFoundOnceItExists() {
        assertNull("precondition: no vendor folder yet", PhelVendorUtils.findPhelLibraryFolder(project))

        myFixture.addFileToProject("composer.json", "{}")
        myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/core.phel", "(ns phel.core)\n")

        assertEquals("phel", PhelVendorUtils.findPhelLibraryFolder(project)?.name)
    }

    fun testTheStdlibFolderIsForgottenOnceDeleted() {
        myFixture.addFileToProject("composer.json", "{}")
        val core = myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/core.phel", "(ns phel.core)\n")
        assertNotNull("precondition: vendor folder found", PhelVendorUtils.findPhelLibraryFolder(project))

        val vendor = generateSequence(core.virtualFile) { it.parent }.first { it.name == "vendor" }
        WriteAction.runAndWait<Throwable> { vendor.delete(this) }

        assertNull(PhelVendorUtils.findPhelLibraryFolder(project))
    }
}
