package org.phellang.integration.psi

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol

class PhelCrossFileUsagesTest : PhelIntegrationTestCase() {

    private val prefix: String get() = getTestName(true).lowercase()

    private fun ns(short: String) = "$prefix.$short"

    private fun file(short: String, text: String): PsiFile =
        myFixture.addFileToProject("src/$prefix/$short.phel", text)

    private fun definitionIn(file: PsiFile, name: String): PhelSymbol =
        PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).first { it.text == name }

    private class Fixture(val a: PsiFile, val b: PsiFile, val c: PsiFile, val d: PsiFile)

    /** `b` uses `helper` qualified, `d` refers it, `c` has an unrelated `helper` of its own. */
    private fun fixture(): Fixture = Fixture(
        a = file("a", "(ns ${ns("a")})\n(defn helper [] 1)\n"),
        b = file("b", "(ns ${ns("b")}\n  (:require ${ns("a")} :as a))\n(defn g [] (a/helper))\n"),
        c = file("c", "(ns ${ns("c")})\n(defn helper [] 3)\n(defn k [] (helper))\n"),
        d = file("d", "(ns ${ns("d")}\n  (:require ${ns("a")} :refer [helper]))\n(defn h [] (helper))\n"),
    )

    fun testUsagesComeFromTheNamespaceAndItsImportersOnly() {
        val files = fixture()
        val definition = definitionIn(files.a, "helper")

        val usageFiles = (definition.reference as PsiPolyVariantReference).multiResolve(false)
            .mapNotNull { it.element?.containingFile?.virtualFile?.path }
            .toSet()

        assertTrue("qualified use in b: $usageFiles", files.b.virtualFile.path in usageFiles)
        assertTrue("referred use in d: $usageFiles", files.d.virtualFile.path in usageFiles)
        assertFalse("c has its own helper: $usageFiles", files.c.virtualFile.path in usageFiles)
    }

    fun testUsagesHoldTheNameInAReferVector() {
        val files = fixture()
        val usages = (definitionIn(files.a, "helper").reference as PsiPolyVariantReference).multiResolve(false)

        assertEquals(2, usages.count { it.element?.containingFile == files.d })
    }

    fun testUsagesHoldTheArgumentOfAKeywordCall() {
        val file = file("a", "(ns ${ns("a")})\n(def opts {:require 1})\n(println (:require opts))\n")
        val usages = (definitionIn(file, "opts").reference as PsiPolyVariantReference).multiResolve(false)

        assertEquals(1, usages.size)
    }

    private fun filesUsing(name: String, definedIn: PsiFile): List<String> =
        (definitionIn(definedIn, name).reference as PsiPolyVariantReference).multiResolve(false)
            .map { it.element!!.containingFile.name }

    fun testANameOfSeveralWordsIsFoundInAnotherFile() {
        val a = file("a", "(ns ${ns("a")})\n(defn make-map! [] 1)\n")
        file("b", "(ns ${ns("b")}\n  (:require ${ns("a")} :as a))\n(defn g [] (a/make-map!))\n")
        file("c", "(ns ${ns("c")}\n  (:require ${ns("a")} :as a))\n(defn make [map] map)\n")

        assertEquals(listOf("b.phel"), filesUsing("make-map!", definedIn = a))
    }

    fun testANameWithoutLettersIsFoundInAnotherFile() {
        val a = file("a", "(ns ${ns("a")})\n(defn <+> [x y] x)\n")
        file("b", "(ns ${ns("b")}\n  (:require ${ns("a")} :as a))\n(defn g [] (a/<+> 1 2))\n")

        assertEquals(listOf("b.phel"), filesUsing("<+>", definedIn = a))
    }

    /** The word index splits such a name in its own way. */
    fun testANameWithAnEmojiIsFoundInAnotherFile() {
        val a = file("a", "(ns ${ns("a")})\n(defn love-\u2764\uFE0F [] 1)\n")
        file("b", "(ns ${ns("b")}\n  (:require ${ns("a")} :as a))\n(defn g [] (a/love-\u2764\uFE0F))\n")

        assertEquals(listOf("b.phel"), filesUsing("love-\u2764\uFE0F", definedIn = a))
    }

    fun testAUseThatIsNotSavedYetIsFound() {
        val a = file("a", "(ns ${ns("a")})\n(defn helper [] 1)\n")
        val b = file("b", "(ns ${ns("b")}\n  (:require ${ns("a")} :as a))\n(defn g [] 1)\n")
        assertEmpty(filesUsing("helper", definedIn = a))

        val document = PsiDocumentManager.getInstance(project).getDocument(b)!!
        WriteCommandAction.runWriteCommandAction(project) { document.insertString(document.textLength, "(a/helper)") }
        PsiDocumentManager.getInstance(project).commitAllDocuments()

        assertTrue(FileDocumentManager.getInstance().isDocumentUnsaved(document))
        assertEquals(listOf("b.phel"), filesUsing("helper", definedIn = a))
    }

    /** No index knows the words of these files. */
    fun testAUseInAnExcludedVendorFolderIsFound() {
        val core = myFixture.addFileToProject(
            "vendor/phel-lang/phel-lang/src/phel/core.phel", "(ns phel.core)\n(defn helper [] 1)\n",
        )

        withExcludedPhelFile("core/more.phel", "(in-ns phel.core)\n(defn more [] (helper))\n") {
            assertEquals(listOf("more.phel"), filesUsing("helper", definedIn = core))
        }
    }

    fun testAnImporterThatNeverSpellsTheNameIsNotRead() {
        val a = file("a", "(ns ${ns("a")})\n(defn helper [] 1)\n")
        val b = file("b", "(ns ${ns("b")}\n  (:require ${ns("a")} :as a))\n(defn g [] 1)\n")

        assertEmpty(filesUsing("helper", definedIn = a))
        assertNull(FileDocumentManager.getInstance().getCachedDocument(b.virtualFile))
    }

    /** Missing a vector-entry refer would let Safe Delete remove a function still called. */
    fun testRenameReachesAVectorEntryRefer() {
        val a = file("a", "(ns ${ns("a")})\n(defn helper [] 1)\n")
        val e = file("e", "(ns ${ns("e")}\n  (:require [${ns("a")} :refer [helper]]))\n(defn m [] (helper))\n")

        myFixture.renameElement(definitionIn(a, "helper"), "assist")

        assertEquals("(ns ${ns("e")}\n  (:require [${ns("a")} :refer [assist]]))\n(defn m [] (assist))\n", e.text)
    }

    fun testRenameLeavesAnUnrelatedNamespaceAlone() {
        val files = fixture()

        myFixture.renameElement(definitionIn(files.a, "helper"), "assist")

        assertTrue(files.b.text, files.b.text.contains("(a/assist)"))
        assertTrue(files.d.text, files.d.text.contains("(assist)"))
        assertTrue("the :refer vector itself: ${files.d.text}", files.d.text.contains(":refer [assist]"))
        assertEquals("(ns ${ns("c")})\n(defn helper [] 3)\n(defn k [] (helper))\n", files.c.text)
    }
}
