package org.phellang.integration.psi

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import org.phellang.inspection.analysis.PhelDuplicateDefinitionFinder
import org.phellang.inspection.analysis.PhelUnusedPrivateDefinitionFinder
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.analysis.PhelTopLevelForm
import org.phellang.language.psi.analysis.PhelUnusedImportFinder
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.PhelDefinitionFinder

class PhelTopLevelFormTest : PhelIntegrationTestCase() {

    private fun load(text: String): PhelFile = myFixture.configureByText("${getTestName(true)}.phel", text) as PhelFile

    private fun replace(old: String, new: String) {
        val document = myFixture.editor.document
        val start = document.text.indexOf(old)
        WriteCommandAction.runWriteCommandAction(project) { document.replaceString(start, start + old.length, new) }
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    fun testWhatStandsInAForm() {
        val form = PhelTopLevelForm.allIn(load("(defn area [side] (* side #{side ::u/unit}))")).single()

        assertEquals(listOf("defn", "area", "side", "*", "side", "side"), form.symbols.map { it.text })
        assertEquals(listOf("::u/unit"), form.keywords.map { it.text })
        assertEquals(listOf("(defn area [side] (* side #{side ::u/unit}))"), form.definitions.map { it.text })
    }

    fun testDefinitionsInsideAForm() {
        val form = PhelTopLevelForm.allIn(load("#?(:phel (do (def x 1) '(defn y []) #_(def z 2) (f x)))")).single()

        assertEquals(listOf("(def x 1)", "'(defn y [])", "(def z 2)"), form.definitions.map { it.text })
    }

    fun testAFormWithoutBrackets() {
        val forms = PhelTopLevelForm.allIn(load("^:private answer\n:key\n42"))

        assertEquals(listOf("answer"), forms[0].symbols.map { it.text })
        assertEquals(listOf(":private"), forms[0].keywords.map { it.text })
        assertEquals(listOf(":key"), forms[1].keywords.map { it.text })
        assertSize(3, forms)
        assertEmpty(forms[2].symbols + forms[2].keywords + forms[2].definitions)
    }

    fun testAnEditConcernsOneForm() {
        val file = load("(def a 1)\n(defn f [x]\n  (inc x))\n(def b 2)")
        val before = PhelTopLevelForm.allIn(file)

        replace("inc", "dec")

        val after = PhelTopLevelForm.allIn(file)
        assertSame(before[0], after[0])
        assertEquals(listOf("defn", "f", "x", "dec", "x"), after[1].symbols.map { it.text })
        assertSame(before[2], after[2])
    }

    fun testWhatIsReadFromTheFormsFollowsAnEdit() {
        val file = load(
            "(ns app.main (:require phel.string :as s))\n" +
                "(defn- helper [] 1)\n" +
                "(defn f [] (s/trim (helper)))\n" +
                "(defn g [] 2)"
        )
        assertEmpty(PhelUnusedImportFinder.unusedImportsIn(file))
        assertEmpty(PhelUnusedPrivateDefinitionFinder.unusedPrivateDefinitionsIn(file))
        assertEmpty(PhelDuplicateDefinitionFinder.problemsIn(file))
        assertSize(1, PhelDefinitionFinder.collectDefinitionsIn(file, "g"))

        replace("(s/trim (helper))", "1")
        replace("g []", "f []")

        assertEquals(listOf("phel.string"), PhelUnusedImportFinder.unusedImportsIn(file).map { it.text })
        assertEquals("helper", PhelUnusedPrivateDefinitionFinder.unusedPrivateDefinitionsIn(file).single().text)
        assertEquals(listOf("f"), PhelDuplicateDefinitionFinder.problemsIn(file).map { it.name })
        assertSize(2, PhelDefinitionFinder.collectDefinitionsIn(file, "f"))
        assertEmpty(PhelDefinitionFinder.collectDefinitionsIn(file, "g"))
    }
}
