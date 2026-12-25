package org.phellang.language.parser

import com.intellij.lang.PsiBuilder
import com.intellij.lang.parser.GeneratedParserUtilBase
import com.intellij.openapi.util.Key
import com.intellij.psi.tree.IElementType

/** What the grammar calls with `<<...>>`. */
object PhelParserUtil : GeneratedParserUtilBase() {

    /** What closes the lists around the current token, the outermost first. */
    private val EXPECTED_BRACKETS: Key<MutableList<IElementType>> = Key.create("phel.parser.expectedBrackets")

    /**
     * Each [item] up to the [closing] bracket. The top level has none, and ends with the file. The bracket of a list
     * further out ends this one too, which has lost its own. Any other bracket is one too many.
     *
     * The grammar could say `(!')' form) *`, but then the parser sets a mark in front of each item and goes back to it,
     * which is slow.
     */
    @JvmStatic
    fun items(builder: PsiBuilder, level: Int, closing: IElementType?, item: Parser): Boolean {
        if (!recursion_guard_(builder, level, "items")) return false

        val expected = builder.getUserData(EXPECTED_BRACKETS)
            ?: ArrayList<IElementType>().also { builder.putUserData(EXPECTED_BRACKETS, it) }
        if (closing != null) expected.add(closing)

        // The token that the last message names. For an item that breaks off, such as `#"a`, that is the token behind it.
        var reportedAt = -1
        do {
            val start = current_position_(builder)
            val marker = enter_section_(builder, level, _NONE_)
            val frame = ErrorState.get(builder).currentFrame
            frame.errorReportedAt = reportedAt
            // Behind a prefix an item that breaks off still counts as parsed.
            while (isInside(builder, expected) && frame.errorReportedAt <= current_position_(builder)) {
                if (!item.parse(builder, level + 1)) break
            }

            // One token that is no item, such as a wrong bracket, is a mistake. What is behind it is parsed.
            val mistakeAt = current_position_(builder)
            if (reportedAt != mistakeAt) reportedAt = frame.lastVariantAt
            exit_section_(builder, level, marker, true, false) { _, _ ->
                isInside(builder, expected) && current_position_(builder) == mistakeAt
            }
        } while (isInside(builder, expected) && empty_element_parsed_guard_(builder, "items", start))

        if (closing != null) {
            expected.removeAt(expected.lastIndex)

            // The platform reports a missing bracket only in a list without a mistake. At the end of the file that is enough.
            val list = ErrorState.get(builder).currentFrame
            val endsWithAnotherOne = !builder.eof() && builder.tokenType != closing
            if (endsWithAnotherOne && list.errorReportedAt < current_position_(builder)) list.errorReportedAt = -1
        }
        return true
    }

    private fun isInside(builder: PsiBuilder, expected: List<IElementType>): Boolean =
        builder.tokenType.let { it != null && it !in expected }
}
