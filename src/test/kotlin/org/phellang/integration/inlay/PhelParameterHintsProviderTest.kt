package org.phellang.integration.inlay

import com.intellij.codeInsight.hints.declarative.CollapseState
import com.intellij.codeInsight.hints.declarative.CollapsiblePresentationTreeBuilder
import com.intellij.codeInsight.hints.declarative.HintFormat
import com.intellij.codeInsight.hints.declarative.InlayActionData
import com.intellij.codeInsight.hints.declarative.InlayPayload
import com.intellij.codeInsight.hints.declarative.InlayPosition
import com.intellij.codeInsight.hints.declarative.InlayTreeSink
import com.intellij.codeInsight.hints.declarative.InlineInlayPosition
import com.intellij.codeInsight.hints.declarative.PresentationTreeBuilder
import com.intellij.codeInsight.hints.declarative.SharedBypassCollector
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.inlay.PhelParameterHintsProvider
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.files.PhelFile

class PhelParameterHintsProviderTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun shown(call: String, definitions: String = ""): String {
        val file = myFixture.configureByText("hints${fileIndex++}.phel", "(ns app.hints\n  (:require phel.string :as s))\n$definitions\n$call") as PhelFile

        val collector = PhelParameterHintsProvider().createCollector(file, myFixture.editor) as SharedBypassCollector
        val sink = RecordingSink()
        PsiTreeUtil.findChildrenOfType(file, PhelList::class.java).forEach { collector.collectFromElement(it, sink) }

        val start = file.text.length - call.length
        return sink.hints.filterKeys { it >= start }.entries.sortedByDescending { it.key }
            .fold(StringBuilder(call)) { text, (offset, hint) -> text.insert(offset - start, hint) }
            .toString()
    }

    fun testTheArgumentsOfAProjectFunctionAreNamed() {
        assertEquals("(greet name:\"a\" greeting:\"b\")", shown("(greet \"a\" \"b\")", "(defn greet [name greeting] 1)"))
    }

    fun testTheArgumentsOfAConstructorCallAreNamed() {
        assertEquals("(point. x:1 y:2)", shown("(point. 1 2)", "(defstruct point [x y])"))
        assertEquals("(greet. name:1)", shown("(greet. 1)", "(defn greet [name] 1)"))
        assertEquals("(Person. name:\"a\" age:1)", shown("(Person. \"a\" 1)", "(defrecord Person [name age])"))
        assertEquals("(Box v:1)", shown("(Box 1)", "(deftype Box [v])"))
    }

    fun testTheArgumentsOfARecordInAnotherNamespaceAreNamed() {
        myFixture.addFileToProject("src/lib/people.phel", "(ns lib.people)\n(defrecord Person [name age])\n")

        assertEquals("(lib.people/Person. name:\"a\" age:1)", shown("(lib.people/Person. \"a\" 1)"))
    }

    fun testTheArgumentCountPicksTheArity() {
        val definitions = "(defn greet ([name] 1) ([greeting name & others] 2))"

        assertEquals("(greet name:1)", shown("(greet 1)", definitions))
        assertEquals("(greet greeting:1 name:2 others:3 others:4)", shown("(greet 1 2 3 4)", definitions))
        assertEquals("(greet)", shown("(greet)", definitions))
    }

    fun testTheArgumentsOfAStandardLibraryFunctionAreNamed() {
        assertEquals("(s/repeat s:\"a\" n:3)", shown("(s/repeat \"a\" 3)"))
    }

    fun testTheArgumentsOfADivisionAreNamed() {
        assertEquals("(/ x:1 y:2)", shown("(/ 1 2)"))
    }

    fun testAnArgumentSpelledLikeItsParameterHasNoHint() {
        val definitions = "(def name 1)\n(defn greet [name greeting] 1)"

        assertEquals("(greet name greeting:2)", shown("(greet name 2)", definitions))
    }

    fun testADiscardedArgumentIsNotCounted() {
        assertEquals("(greet #_0 name:1 greeting:2)", shown("(greet #_0 1 2)", "(defn greet [name greeting] 1)"))
    }

    fun testWhatHasNoPositionalParametersHasNoHints() {
        val calls = listOf(
            "(if 1 2 3)", "(-> 1 inc)", "(php/strlen \"a\")", "(no-such-function-anywhere 1)",
            "(let [greet identity] (greet 1 2))",
        )

        for (call in calls) assertEquals(call, shown(call, "(defn greet [name greeting] 1)"))
    }

    fun testALocalHidesAFunctionOnlyWhereItIsBound() {
        assertEquals(
            "[(greet name:1) (let [greet inc] (greet 1)) (greet name:1)]",
            shown("[(greet 1) (let [greet inc] (greet 1)) (greet 1)]", "(defn greet [name] 1)"),
        )
    }

    /** `(-> 5 (scale 2))` calls `(scale 5 2)`. */
    fun testAThreadingMacroFillsAParameterItself() {
        val definitions = "(defn scale [value factor & units] 1)"
        val shown = mapOf(
            "(-> 5 (scale 2))" to "(-> 5 (scale factor:2))",
            "(some-> 5 (scale 2 :cm))" to "(some-> 5 (scale factor:2 units::cm))",
            "(doto 5 (scale 2))" to "(doto 5 (scale factor:2))",
            "(cond-> 5 true (scale 2))" to "(cond-> 5 true (scale factor:2))",
            "(->> 5 (scale 2))" to "(->> 5 (scale value:2))",
            "(-> (scale 1 2) inc)" to "(-> (scale value:1 factor:2) inc)",
            "(-> 5 (inc (scale 1 2)))" to "(-> 5 (inc (scale value:1 factor:2)))",
            "(some->> 5 (scale 2))" to "(some->> 5 (scale value:2))",
            "(cond->> 5 true (scale 2))" to "(cond->> 5 true (scale value:2))",
            "(-> 5 (-> (scale 2)))" to "(-> 5 (-> (scale factor:2)))",
            "#(-> % (scale 2))" to "#(-> % (scale factor:2))",
            "(-> 5 #?(:phel (scale 2)))" to "(-> 5 #?(:phel (scale factor:2)))",
            "(-> 5 [(scale 1 2)])" to "(-> 5 [(scale value:1 factor:2)])",
            "(-> 5 (case 1 (scale 1 2) (scale 3 4)))" to "(-> 5 (case 1 (scale value:1 factor:2) (scale value:3 factor:4)))",
            // What runs is `(deref 5 (scale 1 2))`, and in a template the macro calls `scale` itself.
            "(-> 5 @(scale 1 2))" to "(-> 5 @(scale value:1 factor:2))",
            "(-> 5 @#?(:phel (scale 1 2)))" to "(-> 5 @#?(:phel (scale value:1 factor:2)))",
            "`(-> 5 ~(scale 1 2))" to "`(-> 5 ~(scale value:1 factor:2))",
        )

        for ((call, expected) in shown) assertEquals(expected, shown(call, definitions))
    }

    fun testWhatIsNoCallHasNoHints() {
        val definitions = "(defn greet [name] 1)"
        val lists = listOf(
            "(defprotocol Shape (area [this]))", "(definterface Shape (area [this]))", "(defprotocol Polite (greet [this]))",
            "'(greet 1)", "'(a (greet 1))", "(quote (greet 1))", "(case 1 (greet 1) 2)",
            "(-> 1 (case (greet 1) 2))",
        )

        for (list in lists) assertEquals(list, shown(list, definitions))
        assertEquals("(letfn bindings:[(greet [a] a)] body:1)", shown("(letfn [(greet [a] a)] 1)", definitions))
    }

    fun testADefinitionHasNoHints() {
        val definitions = listOf(
            "(defrecord Point [x y])", "(deftype Point [x y])", "(defprotocol Shape (area [this]))",
            "(defenum Suit :hearts)", "(defmulti area :kind)",
        )

        for (definition in definitions) assertEquals(definition, shown(definition))
    }

    fun testTheTemplateOfAMacroHasHints() {
        assertEquals("`(do (greet name:1))", shown("`(do (greet 1))", "(defn greet [name] 1)"))
        assertEquals("'(do ~(greet name:1))", shown("'(do ~(greet 1))", "(defn greet [name] 1)"))
    }

    fun testAnOwnFunctionHidesTheOneOfPhelOnlyFromItsDefinitionOn() {
        assertEquals(
            "[(count coll:1) (defn count [mine] (count mine:2)) (count mine:3)]",
            shown("[(count 1) (defn count [mine] (count 2)) (count 3)]"),
        )
    }

    private class RecordingSink : InlayTreeSink {
        val hints = mutableMapOf<Int, String>()

        override fun addPresentation(
            position: InlayPosition,
            payloads: List<InlayPayload>?,
            tooltip: String?,
            hintFormat: HintFormat,
            builder: PresentationTreeBuilder.() -> Unit,
        ) {
            val text = StringBuilder()
            RecordingBuilder(text).builder()
            hints[(position as InlineInlayPosition).offset] = text.toString()
        }

        override fun whenOptionEnabled(optionId: String, block: () -> Unit) = block()
    }

    private class RecordingBuilder(private val written: StringBuilder) : PresentationTreeBuilder {
        override fun list(builder: PresentationTreeBuilder.() -> Unit) = builder()

        override fun collapsibleList(
            state: CollapseState,
            expandedState: CollapsiblePresentationTreeBuilder.() -> Unit,
            collapsedState: CollapsiblePresentationTreeBuilder.() -> Unit,
        ): Unit = error("a parameter hint is plain text")

        override fun text(text: String, actionData: InlayActionData?) {
            written.append(text)
        }

        override fun clickHandlerScope(actionData: InlayActionData, builder: PresentationTreeBuilder.() -> Unit) = builder()
    }
}
