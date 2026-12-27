package org.phellang.integration.syntax

import com.intellij.psi.tree.IElementType
import com.intellij.testFramework.EditorTestUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.lexer.PhelLexerAdapter
import org.phellang.language.psi.elements.PhelTokenType

/** The colors that a file has before its names are looked up. */
class PhelTokenColorsTest : PhelIntegrationTestCase() {

    override fun getTestDataPath(): String = "src/test/testData/colors"

    fun testEveryTokenHasItsColor() {
        val file = myFixture.configureByFile("tokens.phel")

        assertSameElements("the sample lacks a token", tokensOf(file.text), allTokens())
        EditorTestUtil.testFileSyntaxHighlighting(file, "$testDataPath/tokens.txt", false)
    }

    private fun allTokens(): Set<IElementType> = IElementType.enumerate { it is PhelTokenType }.toSet()

    private fun tokensOf(code: String): Set<IElementType> {
        val lexer = PhelLexerAdapter()
        lexer.start(code)

        return generateSequence { lexer.tokenType?.also { lexer.advance() } }.filterTo(HashSet()) { it is PhelTokenType }
    }
}
