package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The `|(...)` short function, which Phel 0.50 removed in favor of `#(...)` (phel-lang #2827).
 * Its placeholders are `$` (the first argument), `$1`, `$2` and so on, and `$&` (the rest).
 *
 * The grammar does not know it: `|` is a symbol, and the list right behind it, with no space between, a form of its
 * own.
 */
object PhelPipeShortFn {

    private const val MARKER = "|"
    private val PLACEHOLDER = Regex("""\$(&|[1-9]\d*)?""")

    /** The `(...)` of the `|(...)` that [marker] opens, or null when [marker] opens none. */
    fun bodyOf(marker: PhelSymbol): PhelList? {
        if (marker.text != MARKER) return null

        return marker.nextSibling as? PhelList
    }

    fun isMarker(symbol: PhelSymbol): Boolean = bodyOf(symbol) != null

    /** [forms] without the `|` of each `|(...)` among them: `(f a |(g $))` passes two arguments, not three. */
    fun withoutMarkers(forms: List<PhelForm>): List<PhelForm> =
        forms.filterNot { form -> PhelPsiUtils.asSymbol(form)?.let(::isMarker) == true }

    /** The `$`, `$1` and `$&` placeholders of [body]'s own short function, not of one nested in it. */
    fun placeholdersOf(body: PhelList): List<PhelSymbol> =
        PsiTreeUtil.findChildrenOfType(body, PhelSymbol::class.java)
            .filter { PLACEHOLDER.matches(it.text) && enclosingShortFnBody(it) === body }

    fun isPlaceholder(symbol: PhelSymbol): Boolean =
        PLACEHOLDER.matches(symbol.text) && enclosingShortFnBody(symbol) != null

    /** The body of the innermost `|(...)` around [element], or null when there is none or a `#(...)` is nearer. */
    private fun enclosingShortFnBody(element: PsiElement): PhelList? {
        var current = element.parent
        while (current != null && current !is PsiFile) {
            if (current is PhelHashFn) return null
            if (current is PhelList && isBody(current)) return current
            current = current.parent
        }
        return null
    }

    private fun isBody(list: PhelList): Boolean {
        val previous = list.prevSibling

        return previous is PhelSymbol && previous.text == MARKER
    }
}
