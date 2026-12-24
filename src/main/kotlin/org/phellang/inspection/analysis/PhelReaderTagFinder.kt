package org.phellang.inspection.analysis

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelReaderMacro
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.analysis.PhelRegisteredTags
import java.time.DateTimeException
import java.time.LocalDate

/** What is wrong with a tagged literal such as `#inst "2026-01-01"` (`PHEL210`). */
internal object PhelReaderTagFinder {

    /** [isCertain] is false when code the plugin does not see could still make it valid. */
    data class Problem(val message: String, val isCertain: Boolean)

    private const val PHP = "php"
    private const val INST = "inst"
    private const val UUID = "uuid"
    private const val REGEX = "regex"
    private val BUILT_IN = setOf(PHP, INST, UUID, REGEX)

    private val UUID_VALUE = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
    private val INST_VALUE = Regex(
        """(\d{4})(?:-(\d{2})(?:-(\d{2})(?:T(\d{2})(?::(\d{2})(?::(\d{2})(?:\.\d+)?)?)?)?)?)?(?:Z|[-+](\d{2}):?(\d{2}))?""",
    )

    fun problemWith(marker: PhelReaderMacro): Problem? {
        if (marker.firstChild?.node?.elementType != PhelTypes.TAG) return null
        val tag = marker.text.removePrefix("#")
        val problem = if (tag in BUILT_IN) valueProblem(tag, marker) else "No handler for #$tag is registered"
        if (problem == null || tag != PHP && PhelRegisteredTags.mayHave(marker.project, tag)) return null

        return Problem(problem, isCertain = tag in BUILT_IN)
    }

    private fun valueProblem(tag: String, marker: PhelReaderMacro): String? {
        val tagged = marker.parent as? PhelForm ?: return null
        // `#inst #?(...)`, or another prefix in between: what the tag gets is not in the text.
        if (tagged.readerMacros.last() !== marker || tagged.metas.isNotEmpty() || PhelReadForms.holdsReaderConditional(tagged)) return null
        val value = PhelFormWalker.unwrapped(tagged)
        if (tag == PHP) return "#php takes a vector or a map".takeUnless { value is PhelVec || value is PhelMap }

        val string = (value as? PhelLiteral)?.lastChild?.takeIf { it.node.elementType == PhelTypes.STRING }?.text?.removeSurrounding("\"")
        return when {
            string == null -> "#$tag takes a string"
            '\\' in string -> null
            tag == UUID && !UUID_VALUE.matches(string) -> "\"$string\" is no UUID"
            tag == INST && !isTimestamp(string) -> "\"$string\" is no date or time, such as \"2026-04-20T12:00:00Z\""
            else -> null
        }
    }

    private fun isTimestamp(text: String): Boolean {
        val fields = INST_VALUE.matchEntire(text)?.groupValues?.drop(1) ?: return false
        fun field(index: Int, default: Int = 0) = fields[index].toIntOrNull() ?: default
        val isTime = field(3) <= 23 && field(4) <= 59 && field(5) <= 59 && field(6) <= 23 && field(7) <= 59

        return isTime && field(0) > 0 && isDate(field(0), field(1, default = 1), field(2, default = 1))
    }

    private fun isDate(year: Int, month: Int, day: Int): Boolean = try {
        LocalDate.of(year, month, day)
        true
    } catch (_: DateTimeException) {
        false
    }
}
