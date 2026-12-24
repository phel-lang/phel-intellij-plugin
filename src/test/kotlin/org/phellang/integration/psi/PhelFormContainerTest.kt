package org.phellang.integration.psi

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMetadata
import org.phellang.language.psi.PhelPsiFactory
import org.phellang.language.psi.PhelReaderMacro
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelFormContainer
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.readActiveForms

/** A list keeps its forms, so every kind of change has to make it read them again. */
class PhelFormContainerTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun load(source: String): PhelFile =
        myFixture.configureByText("container${fileIndex++}.phel", source) as PhelFile

    private fun containersOf(file: PhelFile): List<PhelFormContainer> =
        PsiTreeUtil.collectElements(file) { it is PhelFormContainer }.map { it as PhelFormContainer }

    private fun topLevelTexts(file: PhelFile): List<String> = PhelPsiUtils.activeForms(file).map { it.text }

    /** Every container reads its forms before the change, and has to agree with the tree after it. */
    private fun assertUpToDateAfter(source: String, expected: String, change: (PhelFile) -> Unit) {
        val file = load(source)
        containersOf(file).forEach { it.activeForms }
        PhelPsiUtils.activeForms(file)

        WriteCommandAction.runWriteCommandAction(project) { change(file) }
        PsiDocumentManager.getInstance(project).commitAllDocuments()

        assertEquals(expected, file.text)
        for (container in containersOf(file)) {
            val element = container as PhelForm
            assertEquals("forms of ${element.text}", readActiveForms(element), container.activeForms)
        }
        assertEquals(readActiveForms(file), PhelPsiUtils.activeForms(file))
    }

    private fun assertUpToDateAfterTyping(source: String, old: String, new: String) =
        assertUpToDateAfter(source, source.replaceFirst(old, new)) { file ->
            val at = source.indexOf(old)
            myFixture.getDocument(file).replaceString(at, at + old.length, new)
        }

    fun testAFormIsAdded() = assertUpToDateAfterTyping("(defn f [a] (g a))", "(g a)", "(g a b)")

    fun testAFormIsRemoved() = assertUpToDateAfterTyping("(defn f [a b] (g a b))", " b))", "))")

    fun testAFormIsReplacedByOneOfAnotherKind() = assertUpToDateAfterTyping("(def x [1 {:a 1}])", "{:a 1}", "(list 1)")

    fun testANameInANestedListChanges() = assertUpToDateAfterTyping("(defn f [a] (when a (g a)))", "(g a)", "(h a)")

    fun testAFormIsDiscarded() = assertUpToDateAfterTyping("(f 1 2 3)", "2", "#_2")

    fun testADiscardedFormComesBack() = assertUpToDateAfterTyping("(f 1 #_2 3)", "#_", "")

    fun testAFormGetsAPrefix() = assertUpToDateAfterTyping("(f [x] (g x))", "(g x)", "'(g x)")

    fun testAClosingBracketMoves() = assertUpToDateAfterTyping("(f (g x) y)", ") y)", " y))")

    fun testAClosingBracketIsMissing() = assertUpToDateAfterTyping("(f (g x) y)\n(h)\n", "x)", "x")

    fun testATopLevelFormIsAdded() = assertUpToDateAfterTyping("(f 1)\n(h 3)\n", "\n(h", "\n(g 2)\n(h")

    fun testTheTreeIsChangedWithoutTheText() =
        assertUpToDateAfter("(f (g x) y)", "(f (h x) y)") { file ->
            val inner = PsiTreeUtil.findChildrenOfType(file, PhelList::class.java).last()
            inner.replace(PhelPsiFactory.createList(project, "(h x)"))
        }

    fun testThePrefixesOfAContainer() {
        val sources = listOf(
            "(a)", "'(a)", "^int (a)", "^a '(a)", "'#:ns{:a 1}", "#_(b) '(a)", "['(a) ^int [b] {:a ~(c)} (d)]",
            "' ; why\n (a)", "~@ [a]", "^:private\n^{:doc \"x\"} '{:a 'b}", "'",
        )

        for (form in sources.flatMap { PsiTreeUtil.findChildrenOfType(load(it), PhelForm::class.java) }) {
            assertEquals(form.text, PsiTreeUtil.getChildrenOfTypeAsList(form, PhelReaderMacro::class.java), form.readerMacros)
            assertEquals(form.text, PsiTreeUtil.getChildrenOfTypeAsList(form, PhelMetadata::class.java), form.metas)
        }
    }

    fun testAnEditKeepsTheFormsOfTheOtherFunctions() {
        val file = load("(defn f [a] (g a))\n(defn h [b] (g b))\n")
        val other = PhelPsiUtils.activeForms(file)[1] as PhelFormContainer
        val before = other.activeForms

        WriteCommandAction.runWriteCommandAction(project) { myFixture.getDocument(file).insertString(0, "(def x 1)\n") }
        PsiDocumentManager.getInstance(project).commitAllDocuments()

        assertEquals(listOf("(def x 1)", "(defn f [a] (g a))", "(defn h [b] (g b))"), topLevelTexts(file))
        assertSame(other, PhelPsiUtils.activeForms(file)[2])
        assertSame(before, other.activeForms)
    }
}
