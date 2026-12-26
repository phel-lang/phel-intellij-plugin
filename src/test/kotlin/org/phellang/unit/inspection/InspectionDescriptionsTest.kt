package org.phellang.unit.inspection

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class InspectionDescriptionsTest {

    private val descriptors = listOf("plugin.xml", "phel-php-integration.xml").map { File("src/main/resources/META-INF/$it") }
    private val descriptionsDir = File("src/main/resources/inspectionDescriptions")

    private val shortNamePattern =
        Regex("""<localInspection\b[^>]*?shortName="([^"]+)"""", RegexOption.DOT_MATCHES_ALL)

    @Test
    fun `every registered localInspection has a non-empty description file`() {
        val shortNames = descriptors.flatMap { descriptor ->
            val found = shortNamePattern.findAll(descriptor.readText()).map { it.groupValues[1] }.toList()
            assertTrue(found.isNotEmpty(), "expected localInspection registrations in ${descriptor.name}")
            found
        }

        val missing = shortNames.filter { shortName ->
            val file = File(descriptionsDir, "$shortName.html")
            !file.isFile || file.readText().isBlank()
        }

        assertTrue(
            missing.isEmpty(),
            "Inspections missing a description under inspectionDescriptions/: $missing. " +
                "Add <shortName>.html so the Settings panel and the plugin verifier are satisfied.",
        )
    }
}
