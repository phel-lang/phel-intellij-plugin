package org.phellang.completion.engine.locals

import com.intellij.icons.AllIcons
import com.intellij.psi.PsiElement
import org.phellang.completion.infrastructure.PhelLocalSymbolKind
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelNamedLocals
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Offers the names bound by every enclosing binding form, and those a form such as `letfn` or `as->` introduces.
 * Innermost first, so that the sink keeps the binding that hides the others.
 */
internal object PhelBindingCollector {

    val ICON = AllIcons.Nodes.Variable

    private val NAMED_KINDS = mapOf(
        "let" to PhelLocalSymbolKind.LET_BINDING,
        "loop" to PhelLocalSymbolKind.LOOP_BINDING,
    )

    fun collect(position: PsiElement, sink: PhelLocalSymbolSink) {
        for (call in PhelFormWalker.enclosingCalls(position)) {
            for (local in PhelNamedLocals.of(call)) {
                sink.addScopedSymbol(local.text, PhelLocalSymbolKind.LOCAL_VARIABLE, ICON)
            }

            val kind = PhelFormWalker.headText(call)?.let(::kindFor) ?: continue
            val vector = PhelPsiUtils.activeForms(call).getOrNull(1) as? PhelVec ?: continue

            collectNames(vector, kind, sink)
        }
    }

    private fun kindFor(head: String): PhelLocalSymbolKind? {
        if (head !in PhelSpecialForms.LET_LIKE) return null

        return NAMED_KINDS[head] ?: PhelLocalSymbolKind.LOCAL_VARIABLE
    }

    /** A pattern may destructure: `[{n :name} m]` offers `n`. */
    private fun collectNames(vector: PhelVec, kind: PhelLocalSymbolKind, sink: PhelLocalSymbolSink) {
        for (name in PhelDestructuringAnalyzer.letBoundNames(vector)) {
            sink.addScopedSymbol(name, kind, ICON)
        }
    }
}
