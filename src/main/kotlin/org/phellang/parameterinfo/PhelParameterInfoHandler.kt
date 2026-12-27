package org.phellang.parameterinfo

import com.intellij.lang.parameterInfo.CreateParameterInfoContext
import com.intellij.lang.parameterInfo.ParameterInfoContext
import com.intellij.lang.parameterInfo.ParameterInfoHandler
import com.intellij.lang.parameterInfo.ParameterInfoUIContext
import com.intellij.lang.parameterInfo.UpdateParameterInfoContext
import org.phellang.indexing.PhelArityResolver
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelPipeShortFn
import org.phellang.language.psi.analysis.PhelThreadedSteps
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelArity

/** The Ctrl+P popup: every arity of the called function, with the current parameter in bold. */
class PhelParameterInfoHandler : ParameterInfoHandler<PhelList, PhelArity> {

    override fun findElementForParameterInfo(context: CreateParameterInfoContext): PhelList? {
        val call = callAt(context) ?: return null
        val arities = aritiesOf(call) ?: return null

        context.itemsToShow = arities.toTypedArray()

        return call
    }

    override fun showParameterInfo(element: PhelList, context: CreateParameterInfoContext) {
        context.showHint(element, element.textRange.startOffset, this)
    }

    /** Else the IDE gives the place in front of a space, though a space ends an argument here. */
    override fun isWhitespaceSensitive(): Boolean = true

    override fun findElementForUpdatingParameterInfo(context: UpdateParameterInfoContext): PhelList? = callAt(context)

    override fun updateParameterInfo(parameterOwner: PhelList, context: UpdateParameterInfoContext) {
        context.setCurrentParameter(parameterIndexAt(parameterOwner, context.offset))
    }

    /** One line per arity, greyed out when it has no parameter for the argument at the caret. */
    override fun updateUI(p: PhelArity?, context: ParameterInfoUIContext) {
        if (p == null) return

        val names = p.params.mapIndexed { index, name -> if (p.variadic && index == p.fixedCount) "& $name" else name }
        if (names.isEmpty()) {
            context.setupUIComponentPresentation("<no parameters>", -1, -1, true, false, false, context.defaultParameterColor)
            return
        }

        val current = context.currentParameterIndex
        val highlighted = highlightedIndex(p, current)
        val text = names.joinToString(", ")
        val start = if (highlighted < 0) -1 else names.take(highlighted).sumOf { it.length + 2 }
        val end = if (highlighted < 0) -1 else start + names[highlighted].length

        context.setupUIComponentPresentation(
            text,
            start,
            end,
            /* isDisabled = */ !accepts(p, current),
            false,
            false,
            context.defaultParameterColor,
        )
    }

    /** -1 for none. All arguments past the fixed ones belong to the rest parameter. */
    private fun highlightedIndex(arity: PhelArity, argumentIndex: Int): Int = when {
        argumentIndex < 0 -> -1
        argumentIndex < arity.params.size -> argumentIndex
        arity.variadic -> arity.params.size - 1
        else -> -1
    }

    private fun accepts(arity: PhelArity, argumentIndex: Int): Boolean {
        if (argumentIndex < 0) return true

        return if (arity.variadic) true else argumentIndex < arity.params.size
    }

    /** The call around the caret. One that starts at the caret is the next argument of the call around it. */
    private fun callAt(context: ParameterInfoContext): PhelList? {
        val at = context.file.findElementAt(context.offset) ?: return null

        return PhelFormWalker.enclosingLists(at).firstOrNull { it.textRange.startOffset < context.offset && aritiesOf(it) != null }
    }

    /** Null when [list] is no plain positional call, as in a special form. */
    private fun aritiesOf(list: PhelList): List<PhelArity>? {
        if (!PhelParameterAnalyzer.isCall(list)) return null

        return PhelFormWalker.headSymbol(list)?.let(PhelArityResolver::positionalArities)
    }

    /**
     * The parameter for the argument at [offset], or for the one that is typed there: 0 for the first one. -1 when the
     * caret is still on the head.
     */
    private fun parameterIndexAt(call: PhelList, offset: Int): Int {
        val forms = PhelPipeShortFn.withoutMarkers(PhelPsiUtils.activeForms(call))
        if (forms.isEmpty() || offset <= forms.first().textRange.endOffset) return -1

        val argumentsBefore = forms.drop(1).count { it.textRange.endOffset < offset }

        // `(-> x (f 1))` calls `(f x 1)`.
        return if (PhelThreadedSteps.isCompletedInFront(call)) argumentsBefore + 1 else argumentsBefore
    }
}
