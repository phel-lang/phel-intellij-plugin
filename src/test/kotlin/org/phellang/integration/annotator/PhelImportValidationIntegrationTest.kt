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

    /** Phel accepts both, and removing the second would leave `w2/` and `postwalk` without a namespace. */
    fun testALaterImportThatAddsAnAliasOrANameIsNoDuplicate() {
        assertEmpty(warningsFor("(ns app.a\n  (:require phel.walk :as w)\n  (:require phel.walk :as w2))\n(w/walk 1 1 1) (w2/walk 1 1 1)\n"))
        assertEmpty(warningsFor("(ns app.a\n  (:require phel.walk)\n  (:require phel.walk :refer [postwalk]))\n(walk/walk 1 1 1) (postwalk 1 1)\n"))
    }

    fun testALaterImportWithTheSameAliasAndNamesIsADuplicate() {
        val require = "(:require phel.walk :as w :refer [postwalk])"

        assertEquals(
            listOf("Duplicate import: 'phel.walk' is already imported"),
            warningsFor("(ns app.a\n  $require\n  $require)\n(postwalk 1 1)\n"),
        )
    }

    /** Its quick-fix would remove the only live one. */
    fun testAnImportBehindADiscardedOneIsNoDuplicate() {
        assertEmpty(warningsFor("(ns app.a\n  (:require #_phel.string phel.string))\n(string/join \"\" [])\n"))
    }

    /** The fix writes the name that is shown, and Phel warns about the backslash form. */
    fun testTheNamespaceThatWasMeantIsNamedWithDotsHoweverItsFileSpellsIt() {
        myFixture.addFileToProject("src/spelling.phel", "(ns tools\\spelling)\n(defn go [] 1)\n")

        assertEquals(
            listOf(
                "Namespace 'other.spelling' does not exist. Did you mean 'tools.spelling'?",
                "Imported namespace does not exist. Did you mean 'tools.spelling'?",
            ),
            warningsFor("(ns app.a\n  (:require other.spelling))\n(spelling/go)\n"),
        )
    }

    /** A Phel release can add a namespace before the plugin lists it, and most projects exclude `vendor/`. */
    fun testANamespaceOfAnExcludedVendorFolderIsKnown() =
        withExcludedPhelFile("newer.phel", "(ns phel.newer)\n") {
            assertEmpty(warningsFor("(ns app.a\n  (:require phel.newer))\n(newer/go)\n"))
            assertEquals(
                listOf("Namespace 'phel.missing' does not exist", "Imported namespace does not exist"),
                warningsFor("(ns app.a\n  (:require phel.missing))\n(missing/go)\n"),
            )
        }

    fun testAClojureNamespaceOfTheProjectIsKnown() {
        myFixture.addFileToProject("src/clojure/data/csv.phel", "(ns clojure.data.csv)\n(defn read-csv [s] s)\n")

        assertEmpty(warningsFor("(ns app.a\n  (:require clojure.data.csv :as csv))\n(csv/read-csv 1)\n"))
        assertEquals(
            listOf("Namespace 'clojure.data.xml' does not exist", "Imported namespace does not exist"),
            warningsFor("(ns app.a\n  (:require clojure.data.xml :as xml))\n(xml/parse 1)\n"),
        )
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
