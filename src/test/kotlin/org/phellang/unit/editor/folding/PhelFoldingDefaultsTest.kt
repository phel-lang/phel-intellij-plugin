package org.phellang.unit.editor.folding

import com.intellij.lang.ASTNode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.phellang.editor.folding.PhelFoldingDefaults
import org.phellang.language.psi.*

class PhelFoldingDefaultsTest {

    @Test
    fun `each element type has its placeholder text`() {
        val placeholders = mapOf(
            PhelList::class.java to "(...)",
            PhelVec::class.java to "[...]",
            PhelMap::class.java to "{...}",
            PhelFormCommentMacro::class.java to "#_...",
            PhelSymbol::class.java to "...",
            PhelForm::class.java to "..."
        )

        placeholders.forEach { (elementType, expected) ->
            val element = mock(elementType)
            val node = mock(ASTNode::class.java)
            `when`(node.psi).thenReturn(element)

            assertEquals(expected, PhelFoldingDefaults.getDefaultPlaceholderText(node), elementType.simpleName)
        }
    }
}
