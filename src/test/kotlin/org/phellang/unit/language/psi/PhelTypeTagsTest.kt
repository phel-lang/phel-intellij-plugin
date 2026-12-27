package org.phellang.unit.language.psi

import com.intellij.openapi.util.TextRange
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.PhelTypeTags.Member

class PhelTypeTagsTest {

    @Test
    fun `a plain tag is one member`() {
        assertEquals(listOf(Member("map", nullable = false, TextRange(0, 3))), PhelTypeTags.members("map"))
    }

    @Test
    fun `a leading question mark makes the member nullable`() {
        assertEquals(listOf(Member("map", nullable = true, TextRange(1, 4))), PhelTypeTags.members("?map"))
    }

    @Test
    fun `a union lists each member in order`() {
        assertEquals(
            listOf(
                Member("map", nullable = false, TextRange(0, 3)),
                Member("null", nullable = false, TextRange(4, 8)),
            ),
            PhelTypeTags.members("map|null"),
        )
    }

    @Test
    fun `an intersection lists each member in order`() {
        assertEquals(
            listOf(
                Member("Foo", nullable = false, TextRange(0, 3)),
                Member("Bar", nullable = true, TextRange(5, 8)),
            ),
            PhelTypeTags.members("Foo&?Bar"),
        )
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "?", "|", "?|&"])
    fun `a tag with no name in it has no members`(tag: String) {
        assertEquals(emptyList<Member>(), PhelTypeTags.members(tag))
    }
}
