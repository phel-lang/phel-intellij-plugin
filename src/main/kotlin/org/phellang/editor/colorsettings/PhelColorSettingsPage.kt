package org.phellang.editor.colorsettings

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import org.phellang.language.infrastructure.PhelIcons
import org.phellang.syntax.PhelSyntaxHighlighter
import javax.swing.Icon

class PhelColorSettingsPage : ColorSettingsPage {
    private val attributesProvider = PhelColorSettingsProvider()
    private val demoTextProvider = PhelDemoTextProvider()

    override fun getIcon(): Icon = PhelIcons.FILE

    override fun getHighlighter(): SyntaxHighlighter = PhelSyntaxHighlighter()

    override fun getDemoText(): String = demoTextProvider.getDemoText()

    override fun getAdditionalHighlightingTagToDescriptorMap(): Map<String, TextAttributesKey>? = null

    override fun getAttributeDescriptors(): Array<AttributesDescriptor> = attributesProvider.getAttributeDescriptors()

    override fun getColorDescriptors(): Array<ColorDescriptor> = ColorDescriptor.EMPTY_ARRAY

    override fun getDisplayName(): String = "Phel Lang"
}
