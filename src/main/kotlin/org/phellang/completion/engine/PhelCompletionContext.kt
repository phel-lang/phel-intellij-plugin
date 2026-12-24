package org.phellang.completion.engine

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.completion.engine.context.PhelBindingPositions
import org.phellang.completion.engine.context.PhelNamePositions
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelReferUtils

/**
 * What the caret's surroundings say about which completions make sense.
 *
 * The predicates that decide whether the caret is *declaring* a name rather than referring to one
 * live in `context/`; they are pure position tests over PSI and are the bulk of the logic.
 */
class PhelCompletionContext(parameters: CompletionParameters) {

    val element: PsiElement = parameters.position

    /** At the top level of the file, outside of every list. */
    fun shouldSuggestNewForm(): Boolean = PsiTreeUtil.getParentOfType(element, PhelList::class.java) == null

    /**
     * A position that introduces a name, or that can only be followed by `[`, has nothing to
     * complete against.
     */
    fun shouldSuppressCompletions(): Boolean =
        PhelNamePositions.isDefinitionName(element) ||
                PhelBindingPositions.isParameterVector(element) ||
                PhelBindingPositions.isBindingName(element) ||
                PhelBindingPositions.isAwaitingVector(element)

    fun isInsideReferVector(): Boolean = PhelReferUtils.isInsideReferVector(element)

    fun getReferNamespace(): String? = PhelReferUtils.getReferNamespace(element)

    fun getAlreadyReferredSymbols(): Set<String> = PhelReferUtils.getAlreadyReferredSymbols(element)
}
