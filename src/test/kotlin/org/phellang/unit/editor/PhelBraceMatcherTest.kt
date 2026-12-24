package org.phellang.unit.editor

import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.phellang.editor.matching.PhelBraceMatcher
import org.phellang.language.psi.PhelTypes

@ExtendWith(MockitoExtension::class)
class PhelBraceMatcherTest {

    @Mock
    private lateinit var mockFile: PsiFile

    private lateinit var braceMatcher: PhelBraceMatcher

    @BeforeEach
    fun setUp() {
        braceMatcher = PhelBraceMatcher()
    }

    @Test
    fun `getPairs should return all supported brace pairs`() {
        val pairs = braceMatcher.pairs

        Assertions.assertEquals(7, pairs.size)

        val pairTypes = pairs.map { it.leftBraceType to it.rightBraceType }.toSet()

        Assertions.assertTrue(pairTypes.contains(PhelTypes.PAREN1 to PhelTypes.PAREN2))
        Assertions.assertTrue(pairTypes.contains(PhelTypes.HASH_PAREN to PhelTypes.PAREN2))
        Assertions.assertTrue(pairTypes.contains(PhelTypes.READER_COND to PhelTypes.PAREN2))
        Assertions.assertTrue(pairTypes.contains(PhelTypes.READER_COND_SPLICE to PhelTypes.PAREN2))
        Assertions.assertTrue(pairTypes.contains(PhelTypes.BRACKET1 to PhelTypes.BRACKET2))
        Assertions.assertTrue(pairTypes.contains(PhelTypes.BRACE1 to PhelTypes.BRACE2))
        Assertions.assertTrue(pairTypes.contains(PhelTypes.HASH_BRACE to PhelTypes.BRACE2))
    }

    @Test
    fun `a brace is paired unless a form follows`() {
        val openingBraces = listOf(PhelTypes.PAREN1, PhelTypes.BRACKET1, PhelTypes.BRACE1)
        val closingBraces = listOf(PhelTypes.PAREN2, PhelTypes.BRACKET2, PhelTypes.BRACE2)
        val noForm = closingBraces + listOf(TokenType.WHITE_SPACE, PhelTypes.LINE_COMMENT, null)
        val startOfAForm = openingBraces + listOf(PhelTypes.SYM, PhelTypes.STRING, PhelTypes.QUOTE, PhelTypes.FORM_COMMENT)

        for (brace in openingBraces) {
            for (next in noForm) {
                Assertions.assertTrue(braceMatcher.isPairedBracesAllowedBeforeType(brace, next), "$brace before $next")
            }
            for (next in startOfAForm) {
                Assertions.assertFalse(braceMatcher.isPairedBracesAllowedBeforeType(brace, next), "$brace before $next")
            }
        }
    }

    @Test
    fun `getCodeConstructStart should delegate to construct locator`() {
        val openingBraceOffset = 15

        val result = braceMatcher.getCodeConstructStart(mockFile, openingBraceOffset)

        Assertions.assertEquals(openingBraceOffset, result)
    }
}
