package org.phellang.unit.tools.transformer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.tools.transformer.TailTextGenerator

class TailTextGeneratorTest {

    private fun assertTailText(vararg expected: Pair<String, String>) {
        for ((description, tailText) in expected) assertEquals(tailText, TailTextGenerator.generate(description), description)
    }

    @Test
    fun `the first sentence without its end`() = assertTailText(
        "Returns the sum. This is extra text." to "Returns the sum",
        "Warning! This is important." to "Warning",
        "Is this valid? Yes it is." to "Is this valid",
        "No sentence ending here" to "No sentence ending here",
        "" to "",
    )

    @Test
    fun `a sentence does not end inside a name, a range or an abbreviation`() = assertTailText(
        "Returns a `phel.test.gen` generator. More." to "Returns a phel.test.gen generator",
        "In the range -128..127. More." to "In the range -128..127",
        "A subset, i.e. every element of it. More." to "A subset, i.e. every element of it",
        "Pairs like [k1 v1 ...] in order. More." to "Pairs like [k1 v1 ...] in order",
        "Alias for `bigdec?`. More." to "Alias for bigdec?",
        "Updated with `set!` and `swap!`. More." to "Updated with set! and swap!",
        "Same as `arr[index] ?? null`. More." to "Same as arr[index] ?? null",
    )

    @Test
    fun `one line of plain text`() = assertTailText(
        "Description.\n```phel\n(code)\n```\nMore text." to "Description",
        "```phel\n(code)\n```" to "",
        "Use the `map` function to transform." to "Use the map function to transform",
        "Text   with   multiple   spaces." to "Text with multiple spaces",
        "First line\nSecond line." to "First line Second line",
    )

    @Test
    fun `a long text is cut to 100 characters`() = assertTailText(
        "A".repeat(100) to "A".repeat(100),
        "A".repeat(101) to "A".repeat(97) + "...",
    )
}
