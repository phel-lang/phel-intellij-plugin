package org.phellang.language.psi.elements

import com.intellij.psi.tree.TokenSet
import org.phellang.language.psi.PhelTypes

object PhelTokenSets {
    /** The parser skips them. Of `#_ form` that is the marker only: the form stays in the tree. */
    val COMMENTS: TokenSet = TokenSet.create(PhelTypes.LINE_COMMENT, PhelTypes.FORM_COMMENT)
    val SYM: TokenSet = TokenSet.create(PhelTypes.SYM)

    /** Of a list, a vector and a map. */
    val OPENING_BRACKETS: TokenSet = TokenSet.create(PhelTypes.PAREN1, PhelTypes.BRACKET1, PhelTypes.BRACE1)

    /** Of those, and of a set, a `#(...)` and a reader conditional. */
    val CLOSING_BRACKETS: TokenSet = TokenSet.create(PhelTypes.PAREN2, PhelTypes.BRACKET2, PhelTypes.BRACE2)
}
