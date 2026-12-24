package org.phellang.completion.engine

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.completion.engine.context.PhelBindingPositions
import org.phellang.completion.engine.context.PhelNamePositions
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelReferUtils

/** What the surroundings of the caret say about which completions make sense. */
class PhelCompletionContext(parameters: CompletionParameters) {

    val element: PsiElement = parameters.position

    /** At the top level of the file, outside of every list. */
    fun shouldSuggestNewForm(): Boolean = PsiTreeUtil.getParentOfType(element, PhelList::class.java) == null

    /** True where a new name is written, or where only a `[` can follow. */
    fun shouldSuppressCompletions(): Boolean =
        PhelNamePositions.isDefinitionName(element) ||
                PhelBindingPositions.isParameterVector(element) ||
                PhelBindingPositions.isBindingName(element) ||
                PhelBindingPositions.isAwaitingVector(element)

    fun isInsideReferVector(): Boolean = PhelReferUtils.isInsideReferVector(element)

    fun getReferNamespace(): String? = PhelReferUtils.getReferNamespace(element)

    fun getAlreadyReferredSymbols(): Set<String> = PhelReferUtils.getAlreadyReferredSymbols(element)
}
