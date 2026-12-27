package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.phellang.language.psi.PhelRegexSyntax

/** Each case was checked with `preg_match` of PHP 8.6. */
class PhelRegexSyntaxTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '~',
        quoteCharacter = '`',
        value = [
            "(a ~ a ) is missing",
            "a) ~ a ) closes nothing",
            "[a ~ a ] is missing",
            "[] ~ a ] is missing",
            "*a ~ * has nothing to repeat",
            "a|+ ~ + has nothing to repeat",
            "^* ~ * has nothing to repeat",
            "a{2}{3} ~ {3} has nothing to repeat",
            "a+++ ~ + has nothing to repeat",
            "a{2,1} ~ the numbers in {2,1} are in the wrong order",
            "a{65536} ~ {65536} is more than 65535",
            "[z-a] ~ the range z-a is in the wrong order",
            "[\\w-.] ~ \\w-. is no range; write the - last",
            "[a-\\d] ~ a-\\d is no range; write the - last",
            "[:alpha:] ~ [:alpha:] only works inside another [...]",
            "\\y ~ \\y has no meaning",
            "[\\y] ~ \\y has no meaning",
            "\\p ~ \\p needs a property, as in \\p{L}",
            "[\\p] ~ \\p needs a property, as in \\p{L}",
            "\\k ~ \\k needs a group, as in \\k<name>",
            "(a)\\2 ~ \\2 refers to a group that is not there",
            "(?<n>a)(?<n>b) ~ two groups are named n",
        ],
    )
    fun `what PHP rejects has a problem`(pattern: String, problem: String) {
        assertEquals(problem, PhelRegexSyntax.problemIn("#\"$pattern\""))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "", "a*?b++c{2,3}+", "(?:a|b)*(?=c)*(?<!d)", "[]a]", "[^]a]", "[a-]", "[-a]", "[\\w-]", "[a-z-9]", "[[:alpha:]_]", "[\\]-a]", "a{", "a{,b}", "}",
            "]", "(a)\\1*", "\\10", "(?<year>\\d{4})-(?P<month>\\d\\d)", "(?i)a(?-i:b)", "a(?#note)*", "\\/\\.\\-", "\\p{Lu}\\pL", "[\\b-a]",
            "\\Q(\\E", "(?x) ( # note (", "(*UTF8)(", "a{ 1 , 2 }", "[é-ü]", "/", "\\x{41}\\x41",
        ],
    )
    fun `what PHP accepts, or the plugin does not follow, has none`(pattern: String) {
        assertNull(PhelRegexSyntax.problemIn("#\"$pattern\""))
    }

    /** Random patterns `preg_match` compiled, each as the text of a literal. */
    @Test
    fun `no random pattern PHP accepts has a problem`() {
        val literals = javaClass.getResource("/regex/accepted.txt")!!.readText().lines().filter(String::isNotEmpty)

        assertEquals(emptyMap<String, String?>(), literals.associateWith(PhelRegexSyntax::problemIn).filterValues { it != null })
    }

    @Test
    fun `an escaped quote is a quote`() {
        assertNull(PhelRegexSyntax.problemIn("#\"[\\\"]\""))
    }
}
