package org.phellang.integration.annotator

import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElementVisitor
import org.phellang.inspection.PhelArityMismatchInspection
import org.phellang.inspection.PhelInvalidFormInspection
import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.inspection.PhelUnusedImportInspection
import org.phellang.inspection.PhelUnusedPrivateDefinitionInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVisitor
import java.util.concurrent.ConcurrentHashMap

/** After an edit the IDE highlights again what the edit can change, and no more. */
class PhelChangeLocalityDetectorTest : PhelIntegrationTestCase() {

    private val probe = SymbolProbe()
    private var fileIndex = 0

    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(probe)
        myFixture.enableInspections(
            PhelArityMismatchInspection::class.java,
            PhelInvalidFormInspection::class.java,
            PhelUnresolvedSymbolInspection::class.java,
            PhelUnusedImportInspection::class.java,
            PhelUnusedPrivateDefinitionInspection::class.java,
        )
    }

    fun testTheBodyOfAFunction() {
        assertHighlightsOnly("f", "(defn f [x] (str x 1))", "str x 1", "str 2 x")
        assertHighlightsOnly("f", "(defn f \"Doc.\" {:private true} [x] (str x 1))", "str x 1", "str x")
        assertHighlightsOnly("f", "(defmacro f ([x] (str x 1)) ([x y] (str x y)))", "str x 1", "str x 2")
    }

    fun testTheValueOfADefinition() {
        assertHighlightsOnly("f", "(def f \"Doc.\" {:a 1})", ":a 1", ":a 2 :b 3")
        assertHighlightsOnly("f", "(defonce f [1 2])", "1 2", "1 2 3")
    }

    fun testTheBodyOfATest() {
        assertHighlightsOnly("f", "(deftest f (is (= 1 2)))", "= 1 2", "= 1 1")
        assertHighlightsOnly("f", "(t/deftest f (is (= 1 2)))", "= 1 2", "= 1 1")
    }

    fun testTheMethodsOfAType() {
        assertHighlightsOnly("f", "(defrecord f [x] Countable (count [this] (str x 1)))", "str x 1", "str x 2")
    }

    fun testAFormThatDefinesNothing() {
        assertHighlightsOnly("println", "(println (str 1 2))", "str 1 2", "str 1 3")
    }

    fun testWhatADefinitionShowsToTheOthers() {
        for ((from, to) in listOf("[x]" to "[x y]", "defn f" to "defn g", "defn f" to "defn- f", "defn f" to "defmacro f")) {
            assertHighlightsAll("(defn f [x] (str x))", from, to)
        }
        assertHighlightsAll("(defn f ([x] x) ([x y] y))", "[x y]", "[x y z]")
        assertHighlightsAll("(def f \"Doc.\" 1)", "\"Doc.\"", ":private")
        assertHighlightsAll("(defprotocol p (f [this]))", "[this]", "[this x]")
        assertHighlightsAll("(defstruct f [x])", "[x]", "[x y]")
        // The vector is a mistake here, not the parameters of a body.
        assertHighlightsAll("(defprotocol p [] (f [this]))", "[this]", "[this x]")
    }

    /** The definition finder reads them wherever they stand. */
    fun testADefinitionInsideAForm() {
        assertHighlightsAll("(defn f [x] (str x))", "(str x)", "(def g x)")
        assertHighlightsAll("(defn f [x] (def g x))", "(def g x)", "(str x)")
        assertHighlightsAll("(comment (defn f [x] (str x)))", "(comment", "(do")
    }

    fun testTheNamespaceForm() {
        open("(ns app.main\n  (:require phel.string :as s))\n(defn f [x] (s/trim x))\n")

        assertContainsElements(edit(":as s", ":as t"), "ns", "s/trim")
        assertContainsElements(edit(":as t", ":as s"), "ns", "s/trim")
        assertContainsElements(edit("app.main", "app.main []"), "ns", "s/trim")
        assertContainsElements(edit(":as s", ":as t"), "ns", "s/trim")
    }

    /** `|` makes a function of the list behind it. */
    fun testTheMarkerOfAnOldShortFunction() {
        open("(ns app.main)\n|(inc $1)\n")

        edit("|", "x|")
        assertSameElements(problems(), "Cannot resolve symbol 'x|'", "Cannot resolve symbol '$1'")
        edit("x|", "|")
        assertEmpty(problems())
    }

    /** What is used in one file of a namespace counts for the others too. */
    fun testAnotherOpenFileOfTheNamespace() {
        val shape = myFixture.addFileToProject("shape.phel", "(ns app.shape\n  (:require phel.string :as s))\n(s/trim 1)\n")
        val more = myFixture.addFileToProject("more.phel", "(in-ns app.shape)\n(defn f [x] (s/trim x))\n")
        myFixture.openFileInEditor(shape.virtualFile)
        edit("(s/trim 1)", "")
        assertEmpty(problems())

        myFixture.openFileInEditor(more.virtualFile)
        myFixture.doHighlighting()
        edit("s/trim x", "str x")

        myFixture.openFileInEditor(shape.virtualFile)
        assertSameElements(problems(), "Unused import")
    }

    /** They report in one form what they read in the others. */
    fun testInspectionsOfTheWholeFile() {
        open(
            "(ns app.main\n  (:require phel.string :as s))\n(defn- helper [] 1)\n(def total)\n" +
                "(defn f [x] (s/trim (helper)))\n(def total 2)\n"
        )
        assertEmpty(problems())

        assertSameElements(edit("s/trim (helper)", "str x"), "defn", "f", "str", "x")
        assertSameElements(problems(), "Unused import", "Private definition 'helper' is never used.")

        edit("(def total)", "(def total 1)")
        assertContainsElements(problems(), "[PHEL004] 'total' is already defined on line 4")
    }

    fun testAnEditOfTwoFormsAtOnce() {
        open("(ns app.main)\n(defn f [x] (str x 1))\n(defn g [x] (str x 1))\n(f 1)\n")

        edit("[x] (str x 1))\n(defn g [x]", "[x y] (str x 1))\n(defn g [x y]")
        assertSameElements(problems(), "Wrong number of args (1) passed to 'f'. Expected: 2.")
    }

    /** The IDE does not ask about the first of these changes, as it touches the forms right in the `defn`. */
    fun testAChangeThatIsTakenBackInSteps() {
        open("(ns app.main)\n(defn f [x] (str x 1))\n(f 1)\n")

        edit("[x] (str x 1)", "[x y] (str x 1) y")
        assertSameElements(problems(), "Wrong number of args (1) passed to 'f'. Expected: 2.")
        edit("[x y]", "[x]")
        assertSameElements(problems(), "Cannot resolve symbol 'y'")
    }

    /** The files of the other cases are closed, as they are of the same namespace. */
    private fun open(text: String) {
        val editors = FileEditorManager.getInstance(project)
        editors.openFiles.forEach(editors::closeFile)
        myFixture.configureByText("main${fileIndex++}.phel", text)
        myFixture.doHighlighting()
    }

    /** [definition] stands between two calls of `f`, which are not to be read again. */
    private fun assertHighlightsOnly(name: String, definition: String, from: String, to: String) {
        open("(ns app.main)\n(def before (f 1))\n$definition\n(def after (f 1))\n")

        for (read in listOf(edit(from, to), edit(to, from))) {
            assertContainsElements(read, name)
            assertDoesntContain(read, "ns", "before", "after")
        }
    }

    private fun assertHighlightsAll(definition: String, from: String, to: String) {
        open("(ns app.main)\n(def before (f 1))\n$definition\n(def after (f 1))\n")

        assertContainsElements(edit(from, to), "ns", "before", "after")
        assertContainsElements(edit(to, from), "ns", "before", "after")
    }

    /** Replaces [from], and returns the names in what is highlighted again. All that is shown then has to be right. */
    private fun edit(from: String, to: String): Set<String> {
        val document = myFixture.editor.document
        WriteCommandAction.runWriteCommandAction(project) {
            val at = document.text.indexOf(from)
            document.replaceString(at, at + from.length, to)
        }
        PsiDocumentManager.getInstance(project).commitDocument(document)

        probe.names.clear()
        val shown = shown()
        val read = probe.names.toSet()

        DaemonCodeAnalyzer.getInstance(project).restart(myFixture.file, "compare with highlighting everything")
        assertEquals(shown(), shown)

        return read
    }

    /** The IDE moves what it does not highlight again with the text, so only the actual offsets are right. */
    private fun shown(): String = myFixture.doHighlighting().map { info ->
        val attributes = info.forcedTextAttributesKey ?: info.type.attributesKey

        "${info.actualStartOffset}-${info.actualEndOffset} '${info.text}' ${attributes.externalName} ${info.description}"
    }.sorted().joinToString("\n")

    private fun problems(): List<String> = myFixture.doHighlighting().mapNotNull { it.description }

    /** Notes the names that inspections are asked about. */
    private class SymbolProbe : LocalInspectionTool() {
        val names: MutableSet<String> = ConcurrentHashMap.newKeySet()

        override fun getShortName(): String = "PhelSymbolProbe"

        override fun getDisplayName(): String = shortName

        override fun getGroupDisplayName(): String = shortName

        override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = object : PhelVisitor() {
            override fun visitSymbol(symbol: PhelSymbol) {
                names += symbol.text
            }
        }
    }
}
