package org.phellang.unit.documentation.resolvers

import com.intellij.psi.PsiElement
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver
import org.phellang.language.psi.PhelSymbol

class PhelSymbolDocumentationResolverTest {

    private lateinit var resolver: PhelSymbolDocumentationResolver

    @BeforeEach
    fun setup() {
        resolver = PhelSymbolDocumentationResolver()
    }

    @Test
    fun `should return null when element is null`() {
        val result = resolver.resolveDocumentation(null, null)
        assertNull(result)
    }

    @Test
    fun `should return null when element is not a PhelSymbol and has no parent symbol`() {
        val element = mock(PsiElement::class.java)
        val result = resolver.resolveDocumentation(element, element)
        assertNull(result)
    }

    @Test
    fun `should return null when symbol has null text`() {
        val symbol = mock(PhelSymbol::class.java)
        `when`(symbol.text).thenReturn(null)

        val result = resolver.resolveDocumentation(symbol, symbol)
        assertNull(result)
    }

    @Test
    fun `should return null when symbol has empty text`() {
        val symbol = mock(PhelSymbol::class.java)
        `when`(symbol.text).thenReturn("")

        val result = resolver.resolveDocumentation(symbol, symbol)
        assertNull(result)
    }

    @Test
    fun `should return basic documentation for symbol not in API`() {
        val symbol = mock(PhelSymbol::class.java)
        `when`(symbol.text).thenReturn("my-custom-symbol")

        val result = resolver.resolveDocumentation(symbol, symbol)

        assertNotNull(result)
        assertTrue(result!!.contains("my-custom-symbol"))
        assertTrue(result.contains("h3"))
    }

    @Test
    fun `should return basic documentation for a qualified symbol outside a file`() {
        val symbol = mock(PhelSymbol::class.java)
        `when`(symbol.text).thenReturn("unknown/function")

        val result = resolver.resolveDocumentation(symbol, symbol)

        assertNotNull(result)
        assertTrue(result!!.contains("<h3>unknown/function</h3>"))
    }
}
