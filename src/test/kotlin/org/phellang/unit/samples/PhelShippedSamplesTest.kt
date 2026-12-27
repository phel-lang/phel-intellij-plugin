package org.phellang.unit.samples

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** The samples in the descriptions of the inspections are HTML, so nothing else parses them. */
class PhelShippedSamplesTest {

    private val deprecatedSeparator =
        Regex("""(\(ns|:require|:use)\s+\\?[A-Za-z][\w-]*\\""")

    private fun assertNoBackslashNamespace(label: String, sample: String) {
        val offenders = deprecatedSeparator.findAll(sample).map { it.value }.toList()

        assertTrue(
            offenders.isEmpty(),
        ) { "$label uses the backslash namespace separator, deprecated since Phel 0.35: $offenders" }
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
}
