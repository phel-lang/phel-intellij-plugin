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
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.analysis.PhelPipeShortFn

class PhelParameterHintsProvider : InlayHintsProvider {

    override fun createCollector(file: PsiFile, editor: Editor): InlayHintsCollector = Collector()

    private class Collector : SharedBypassCollector {

        override fun collectFromElement(element: PsiElement, sink: InlayTreeSink) {
            if (element !is PhelList) return

            val forms = PhelPsiUtils.activeForms(element)
            if (forms.size < 2) return

            val head = PhelPsiUtils.asSymbol(forms[0]) ?: return
            val args = PhelPipeShortFn.withoutMarkers(forms).drop(1)
            val arity = PhelArityResolver.positionalArities(head)?.selectFor(args.size) ?: return

            emitHints(args, arity, sink)
        }

        private fun emitHints(args: List<PhelForm>, arity: PhelArity, sink: InlayTreeSink) {
            for ((i, arg) in args.withIndex()) {
                val paramName = paramNameAt(arity, i) ?: continue
                if (paramName == "_") continue
                // An argument already spelled like the parameter makes the hint pure noise.
                if (arg.text?.trim() == paramName) continue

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
                // Once we're past the fixed arity, all remaining args fold into the rest param.
                // Drop the `& ` prefix to keep the inlay tight.
                arity.params.lastOrNull()
            } else {
                arity.params.getOrNull(argIndex)
            }
        }
    }
}
