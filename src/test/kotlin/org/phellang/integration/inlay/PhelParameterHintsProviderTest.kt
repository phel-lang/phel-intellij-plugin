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
