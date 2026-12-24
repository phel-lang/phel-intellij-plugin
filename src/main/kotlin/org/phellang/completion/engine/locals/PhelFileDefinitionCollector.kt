package org.phellang.completion.engine.locals

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelCompletionPriority

/** How highly a definition of [kind] ranks, or null when code does not call it by its name. */
private fun priorityOf(kind: PhelDefinitionKind): PhelCompletionPriority? = when (kind) {
    PhelDefinitionKind.FUNCTION, PhelDefinitionKind.MACRO, PhelDefinitionKind.MULTIMETHOD ->
        PhelCompletionPriority.RECENT_DEFINITIONS

    PhelDefinitionKind.VARIABLE, PhelDefinitionKind.STRUCT, PhelDefinitionKind.INTERFACE,
    PhelDefinitionKind.EXCEPTION, PhelDefinitionKind.ENUM, PhelDefinitionKind.PROTOCOL,
    PhelDefinitionKind.RECORD, PhelDefinitionKind.TYPE -> PhelCompletionPriority.PROJECT_SYMBOLS

    PhelDefinitionKind.TEST, PhelDefinitionKind.BENCHMARK, PhelDefinitionKind.DECLARATION -> null
}

/**
 * Offers the edited file's own top-level definitions, which are legal to type unqualified.
 *
 * Definitions in *other* files deliberately do not come from here: `PhelProjectCompletionHelper`
 * serves those from the symbol index, namespace-qualified and with auto-import, which is the only
 * spelling that compiles.
 */
internal object PhelFileDefinitionCollector {

    fun collect(position: PsiElement, sink: PhelLocalSymbolSink) {
        val file = position.containingFile as? PhelFile ?: return

        for (list in PhelPsiUtils.activeForms(file).filterIsInstance<PhelList>()) {
            if (!PhelFormWalker.isInQuoteContext(list)) offer(list, sink)
        }
    }

    private fun offer(list: PhelList, sink: PhelLocalSymbolSink) {
        // activeForms, not children: `#_` leaves the discarded form in the tree, so reading raw
        // children would offer the discarded name of `(defn #_old new [x] x)` instead of `new`.
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return

        val kind = PhelDefinitionKind.fromKeyword(PhelPsiUtils.asSymbol(forms[0])?.text) ?: return
        val priority = priorityOf(kind) ?: return
        val name = PhelPsiUtils.asSymbol(forms[1])?.text ?: return

        sink.addFileDefinition(name, "Local ${kind.title}", priority)
    }
}
