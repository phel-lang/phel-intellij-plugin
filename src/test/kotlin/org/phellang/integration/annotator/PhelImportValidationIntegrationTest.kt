package org.phellang.integration.annotator

import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.inspection.PhelUnusedImportInspection
import org.phellang.integration.PhelIntegrationTestCase

class PhelImportValidationIntegrationTest : PhelIntegrationTestCase() {

    fun testUnusedImportIsReported() {
        val warnings = warningsFor(
            """
            (ns app\m
              (:require phel\str :as s))

            (defn f [] 1)
            """.trimIndent()
        )

        assertTrue("expected an unused-import warning, got: $warnings", warnings.any { it.contains("Unused import") })
    }

    fun testUsedImportIsNotReported() {
        val warnings = warningsFor(
            """
            (ns app\m
              (:require phel\str :as s))

            (defn f [t] (s/upper-case t))
            """.trimIndent()
        )

        assertTrue("a used import must not warn, got: $warnings", warnings.none { it.contains("Unused import") })
    }

    fun testDuplicateImportIsReportedOnce_andNotAlsoAsUnused() {
        val warnings = warningsFor(
            """
            (ns app\m
              (:require phel\str)
              (:require phel\str))

            (defn f [] 1)
            """.trimIndent()
        )

        assertTrue("expected a duplicate-import warning, got: $warnings", warnings.any { it.contains("Duplicate import") })

        // A duplicate is also unused, but saying both on one symbol is noise: only the duplicate is reported.
        val duplicates = warnings.filter { it.contains("Duplicate import") }
        assertEquals("duplicate should be reported once: $warnings", 1, duplicates.size)

        // The original, above the duplicate, is still reported as unused.
        val unused = warnings.filter { it.contains("Unused import") }
        assertEquals("the duplicate must not also be reported as unused: $warnings", 1, unused.size)
    }

    fun testUnknownNamespaceIsReported() {
        val warnings = warningsFor(
            """
            (ns app\m
              (:require totally\bogus))

            (defn f [] 1)
            """.trimIndent()
        )

        assertTrue("expected a missing-namespace warning, got: $warnings", warnings.any { it.contains("does not exist") })
    }

    fun testTheHyphenatedHttpClientNamespaceIsKnown() {
        val warnings = warningsFor("(ns app.m\n  (:require phel.http-client :as hc))\n\n(defn f [] (hc/get \"https://example.com\"))\n")

        assertFalse("phel.http-client is a stdlib namespace, got: $warnings", warnings.any { it.contains("does not exist") })
    }

    /** Phel declares `(ns phel.http-client)`; nothing declares the underscore spelling. */
    fun testTheUnderscoreSpellingOfHttpClientIsReportedAsUnknown() {
        val warnings = warningsFor("(ns app.m\n  (:require phel.http_client))\n\n(defn f [] 1)\n")

        assertTrue("expected a missing-namespace warning, got: $warnings", warnings.any { it.contains("does not exist") })
    }

    private fun warningsFor(text: String): List<String> {
        myFixture.enableInspections(PhelUnusedImportInspection::class.java)
        myFixture.configureByText("a.phel", text)
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WARNING || it.severity == HighlightSeverity.WEAK_WARNING }
            .mapNotNull { it.description }
    }
}
