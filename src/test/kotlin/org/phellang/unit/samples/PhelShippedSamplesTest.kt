package org.phellang.unit.samples

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.editor.colorsettings.PhelDemoTextProvider
import java.io.File

/** The Phel snippets the plugin shows are plain strings and HTML files, so nothing else parses them. */
class PhelShippedSamplesTest {

    private val deprecatedSeparator =
        Regex("""(\(ns|:require|:use)\s+\\?[A-Za-z][\w-]*\\""")

    private fun assertNoBackslashNamespace(label: String, sample: String) {
        val offenders = deprecatedSeparator.findAll(sample).map { it.value }.toList()

        assertTrue(
            offenders.isEmpty(),
        ) { "$label uses the backslash namespace separator, deprecated since Phel 0.35: $offenders" }
    }

    @Test
    fun `the code style preview uses current Phel`() {
        val sample = codeStyleSample()

        assertNoBackslashNamespace("The Code Style preview", sample)
        assertTrue(sample.contains("(:require phel.string)")) { "should require phel.string, got:\n$sample" }
        assertTrue(sample.contains("string/trim")) { "should call string/trim, got:\n$sample" }
    }

    @Test
    fun `the code style preview does not use the non-existent str namespace`() {
        assertFalse(codeStyleSample().contains("str/")) {
            "`str/` is not a Phel namespace — the registry declares `string`"
        }
    }

    @Test
    fun `the colour scheme demo text uses current Phel`() {
        assertNoBackslashNamespace("The Color Scheme demo text", PhelDemoTextProvider().getDemoText())
    }

    /** `PhelBackslashNamespace.html` shows the deprecated form on purpose, as its "before" example. */
    @Test
    fun `inspection descriptions use current Phel`() {
        val descriptions = File("src/main/resources/inspectionDescriptions")
            .listFiles { file -> file.extension == "html" && file.nameWithoutExtension != "PhelBackslashNamespace" }
            .orEmpty()

        assertTrue(descriptions.isNotEmpty()) { "expected the inspection descriptions to be found" }

        descriptions.forEach { assertNoBackslashNamespace(it.name, it.readText()) }
    }

    @Test
    fun `the backslash inspection still documents the deprecated form it reports`() {
        val description = File("src/main/resources/inspectionDescriptions/PhelBackslashNamespace.html").readText()

        assertTrue(deprecatedSeparator.containsMatchIn(description)) {
            "this description must keep showing the deprecated spelling as its example"
        }
    }

    private fun codeStyleSample(): String =
        org.phellang.editor.format.PhelLanguageCodeStyleSettingsProvider()
            .getCodeSample(com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider.SettingsType.BLANK_LINES_SETTINGS)
}
