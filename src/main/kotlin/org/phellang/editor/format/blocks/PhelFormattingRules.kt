package org.phellang.editor.format.blocks

import com.intellij.psi.codeStyle.CodeStyleSettings
import org.phellang.language.infrastructure.PhelLanguage

/** The Code Style settings that the built-in formatter reads. */
data class PhelFormattingRules(
    /** How many blank lines in a row are kept. */
    val keepBlankLines: Int,
    /** Blank lines forced between two top-level forms. Zero leaves the author's spacing alone. */
    val blankLinesBetweenTopLevelForms: Int,
) {
    companion object {
        fun from(settings: CodeStyleSettings): PhelFormattingRules {
            val common = settings.getCommonSettings(PhelLanguage)

            return PhelFormattingRules(
                keepBlankLines = common.KEEP_BLANK_LINES_IN_CODE,
                blankLinesBetweenTopLevelForms = common.BLANK_LINES_AROUND_METHOD,
            )
        }
    }
}
