package org.phellang.unit.editor

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.phellang.editor.commenting.PhelCommenter

class PhelCommenterTest {

    private lateinit var commenter: PhelCommenter

    @BeforeEach
    fun setUp() {
        commenter = PhelCommenter()
    }

    @Test
    fun `a line comment starts with a semicolon`() {
        Assertions.assertEquals(";", commenter.lineCommentPrefix)
    }

    @Test
    fun `there are no block comments`() {
        Assertions.assertNull(commenter.blockCommentPrefix)
        Assertions.assertNull(commenter.blockCommentSuffix)
        Assertions.assertNull(commenter.commentedBlockCommentPrefix)
        Assertions.assertNull(commenter.commentedBlockCommentSuffix)
    }
}
