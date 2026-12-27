package org.phellang.integration.editor

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.options.colors.ColorSettingsPage
import org.phellang.core.highlighting.PhelAnnotationConstants
import org.phellang.core.highlighting.PhelTextAttributesRegistry
import org.phellang.integration.PhelIntegrationTestCase

/** Settings > Editor > Color Scheme > Phel Lang. */
class PhelColorSettingsPageTest : PhelIntegrationTestCase() {

    private fun keysOf(registry: Any): List<TextAttributesKey> =
        registry.javaClass.methods
            .filter { it.returnType == TextAttributesKey::class.java }
            .map { it.invoke(registry) as TextAttributesKey }

    private val page: ColorSettingsPage
        get() = ColorSettingsPage.EP_NAME.extensionList.single { it.displayName == "Phel Lang" }

    fun testEveryColorOfThePluginCanBeChanged() {
        val rows = page.attributeDescriptors

        assertSameElements(rows.map { it.key }, keysOf(PhelTextAttributesRegistry) + keysOf(PhelAnnotationConstants))
        assertEquals("two rows with the same name", rows.size, rows.map { it.displayName }.toSet().size)
    }

    /** Each row and the first text in the preview that it colors. The rows for names have none there. */
    fun testThePreviewHasASampleOfEveryToken() {
        val expected = """
            Comments: ; Boolean and nil literals
            Strings: "Phel-lo world!"
            Numbers: 42
            Booleans: true
            Nil: nil
            NAN: NAN
            Characters: \a
            Keywords: :require
            Parentheses: (
            Brackets: [
            Braces: {
            Quote: '
            Syntax quote: `
            Unquote: ~
            Unquote splicing: ~@
            Metadata: ^
            Symbols: ns
            Dot operator: .
            Tagged literal dispatch: #inst
            Bad characters: ##Infinity
        """.trimIndent()
        val nameColors = keysOf(PhelAnnotationConstants)
        val rows = page.attributeDescriptors.filterNot { it.key in nameColors }

        assertEquals(expected, rows.joinToString("\n") { "${it.displayName}: ${firstTextWith(it.key)}" })
    }

    private fun firstTextWith(color: TextAttributesKey): String? {
        val lexer = page.highlighter.highlightingLexer
        lexer.start(page.demoText)

        return generateSequence { lexer.tokenType?.let { it to lexer.tokenText.also { lexer.advance() } } }
            .firstOrNull { (token, _) -> color in page.highlighter.getTokenHighlights(token) }?.second
    }
}
