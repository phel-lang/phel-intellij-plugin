package org.phellang.parameterinfo

import com.intellij.lang.parameterInfo.CreateParameterInfoContext
import com.intellij.lang.parameterInfo.ParameterInfoHandler
import com.intellij.lang.parameterInfo.ParameterInfoUIContext
import com.intellij.lang.parameterInfo.UpdateParameterInfoContext
import org.phellang.indexing.PhelArityResolver
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelArity
import org.phellang.language.psi.analysis.PhelPipeShortFn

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

    override fun findElementForUpdatingParameterInfo(context: UpdateParameterInfoContext): PhelList? = callAt(context)

    override fun updateParameterInfo(parameterOwner: PhelList, context: UpdateParameterInfoContext) {
        context.setCurrentParameter(argumentIndexAt(parameterOwner, context.offset))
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

    private fun callAt(context: com.intellij.lang.parameterInfo.ParameterInfoContext): PhelList? {
        val at = context.file.findElementAt(context.offset) ?: return null

        return PhelFormWalker.enclosingLists(at).firstOrNull { aritiesOf(it) != null }
    }

    /** Null when the head is no plain positional call, as in a special form. */
    private fun aritiesOf(call: PhelList): List<PhelArity>? =
        PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(call).firstOrNull())?.let(PhelArityResolver::positionalArities)

    /** 0 for the first argument, -1 when the caret is still on the head. */
    private fun argumentIndexAt(call: PhelList, offset: Int): Int {
        val forms = PhelPipeShortFn.withoutMarkers(PhelPsiUtils.activeForms(call))

        return forms.drop(1).indexOfLast { it.textRange.startOffset <= offset }
    }
}
