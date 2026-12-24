package org.phellang.language.parser

import com.intellij.lang.PsiBuilder
import com.intellij.lang.parser.GeneratedParserUtilBase
import com.intellij.psi.tree.IElementType

/** What the grammar calls with `<<...>>`. */
object PhelParserUtil : GeneratedParserUtilBase() {

    /**
     * Each [item] up to the [closing] bracket or the end of the file. The grammar could say `(!')' form) *`, but then the
     * parser sets a mark in front of each item and goes back to it, which is slow.
     */
    @JvmStatic
    fun items(builder: PsiBuilder, level: Int, closing: IElementType, item: Parser): Boolean {
        if (!recursion_guard_(builder, level, "items")) return false

        val isInside = Parser { _, _ -> builder.tokenType.let { it != null && it != closing } }

        val marker = enter_section_(builder, level, _NONE_)
        while (isInside.parse(builder, level) && item.parse(builder, level + 1)) Unit
        // Skips what is no item, so that the list ends at its own bracket.
        exit_section_(builder, level, marker, true, false, isInside)
        return true
    }
}
