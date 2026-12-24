package org.phellang.completion.engine.locals

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelCompletionPriority

/** Null for a kind that code does not call by its name. */
private fun priorityOf(kind: PhelDefinitionKind): PhelCompletionPriority? = when (kind) {
    PhelDefinitionKind.FUNCTION, PhelDefinitionKind.MACRO, PhelDefinitionKind.MULTIMETHOD ->
        PhelCompletionPriority.RECENT_DEFINITIONS

    PhelDefinitionKind.VARIABLE, PhelDefinitionKind.STRUCT, PhelDefinitionKind.INTERFACE,
    PhelDefinitionKind.EXCEPTION, PhelDefinitionKind.ENUM, PhelDefinitionKind.PROTOCOL,
    PhelDefinitionKind.RECORD, PhelDefinitionKind.TYPE -> PhelCompletionPriority.PROJECT_SYMBOLS

    PhelDefinitionKind.TEST, PhelDefinitionKind.BENCHMARK, PhelDefinitionKind.DECLARATION -> null
}

/** Offers the top-level definitions of the edited file. */
internal object PhelFileDefinitionCollector {

    fun collect(position: PsiElement, sink: PhelLocalSymbolSink) {
        val file = position.containingFile as? PhelFile ?: return

        for (list in PhelPsiUtils.activeForms(file).filterIsInstance<PhelList>()) {
            if (!PhelFormWalker.isInQuoteContext(list)) offer(list, sink)
        }
    }

    private fun offer(list: PhelList, sink: PhelLocalSymbolSink) {
        // Active forms only: `(defn #_old new [x] x)` defines `new`.
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return

        val kind = PhelDefinitionKind.fromKeyword(PhelPsiUtils.asSymbol(forms[0])?.text) ?: return
        val priority = priorityOf(kind) ?: return
        val name = PhelPsiUtils.asSymbol(forms[1])?.text ?: return

        sink.addFileDefinition(name, "Local ${kind.title}", priority)
    }
}
