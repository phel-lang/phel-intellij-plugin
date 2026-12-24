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
 *
 * The walk does not stop at the first match: `(let [a 1] (let [b 2] ...))` has both `a` and `b` in scope, and
 * the innermost-first order lets the sink resolve shadowing.
 */
internal object PhelBindingCollector {

    val ICON = AllIcons.Nodes.Variable

    /** The two heads with a name of their own; every other binding form falls back below. */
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

    /**
     * Derived from [PhelSpecialForms.LET_LIKE] rather than listed here.
     *
     * This used to carry its own set — `let`, `for`, `loop`, `binding` — which silently omitted
     * `if-let`, `when-let`, `if-some`, `when-some`, `foreach` and `dofor`, so those bindings were
     * offered by nothing at all. Reading the canonical set is what keeps a form added there from
     * being missed here.
     */
    private fun kindFor(head: String): PhelLocalSymbolKind? {
        if (head !in PhelSpecialForms.LET_LIKE) return null

        return NAMED_KINDS[head] ?: PhelLocalSymbolKind.LOCAL_VARIABLE
    }

    /**
     * A pattern may destructure: `[{n :name} m]` offers `n`. Which entries are patterns depends on the
     * form, so [PhelDestructuringAnalyzer] reads them.
     */
    private fun collectNames(vector: PhelVec, kind: PhelLocalSymbolKind, sink: PhelLocalSymbolSink) {
        for (name in PhelDestructuringAnalyzer.letBoundNames(vector)) {
            sink.addScopedSymbol(name, kind, ICON)
        }
    }
}
