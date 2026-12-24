package org.phellang.inlay

import com.intellij.codeInsight.hints.declarative.HintFormat
import com.intellij.codeInsight.hints.declarative.InlayHintsCollector
import com.intellij.codeInsight.hints.declarative.InlayHintsProvider
import com.intellij.codeInsight.hints.declarative.InlayTreeSink
import com.intellij.codeInsight.hints.declarative.InlineInlayPosition
import com.intellij.codeInsight.hints.declarative.SharedBypassCollector
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.phellang.registry.PhelArity
import org.phellang.indexing.PhelArityResolver
import org.phellang.registry.selectFor
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelPipeShortFn
import org.phellang.language.psi.analysis.PhelThreadedSteps
import org.phellang.language.psi.references.PhelDefinitionSearcher

class PhelParameterHintsProvider : InlayHintsProvider {

    override fun createCollector(file: PsiFile, editor: Editor): InlayHintsCollector = Collector()

    private class Collector : SharedBypassCollector {

        /** By the head of the call, null for one without hints. The IDE makes a collector for each pass over a file. */
        private val aritiesOf = HashMap<String, List<PhelArity>?>()

        override fun collectFromElement(element: PsiElement, sink: InlayTreeSink) {
            if (element !is PhelList) return

            val forms = PhelPsiUtils.activeForms(element)
            if (forms.size < 2) return

            val head = PhelPsiUtils.asSymbol(forms[0]) ?: return
            val arities = aritiesFor(head) ?: return
            if (!PhelParameterAnalyzer.isCall(element)) return

            val args = PhelPipeShortFn.withoutMarkers(forms).drop(1)
            // `(-> x (f 1))` passes two arguments to `f`, and `1` is the second one.
            val passed = if (PhelThreadedSteps.isCompleted(element)) args.size + 1 else args.size
            val first = if (PhelThreadedSteps.isCompletedInFront(element)) 1 else 0

            emitHints(args, first, arities.selectFor(passed) ?: return, sink)
        }

        private fun aritiesFor(head: PhelSymbol): List<PhelArity>? {
            val name = head.text
            // `(defrecord name:Point fields:[x y])` would say nothing.
            if (name in PhelSpecialForms.NAME_DECLARING || PhelLocals.of(head) != null) return null
            if (PhelDefinitionSearcher.dependsOnPosition(head)) return PhelArityResolver.positionalArities(head)

            // Not getOrPut: it would look up a name without hints each time.
            if (name !in aritiesOf) aritiesOf[name] = PhelArityResolver.positionalArities(head)
            return aritiesOf[name]
        }

        /** [first] is the position of the first of [args] among the arguments that the function gets. */
        private fun emitHints(args: List<PhelForm>, first: Int, arity: PhelArity, sink: InlayTreeSink) {
            for ((i, arg) in args.withIndex()) {
                val paramName = paramNameAt(arity, first + i) ?: continue
                if (paramName == "_") continue
                // `(greet name)` needs no `name:` in front of the argument.
                if (arg.textLength == paramName.length && arg.textMatches(paramName)) continue

                sink.addPresentation(
                    InlineInlayPosition(arg.textRange.startOffset, false),
                    hintFormat = HintFormat.default,
                ) {
                    text("$paramName:")
                }
            }
        }

        private fun paramNameAt(arity: PhelArity, argIndex: Int): String? {
            return if (arity.variadic && argIndex >= arity.fixedCount) {
                // All arguments past the fixed ones go to the rest parameter.
                arity.params.lastOrNull()
            } else {
                arity.params.getOrNull(argIndex)
            }
        }
    }
}
