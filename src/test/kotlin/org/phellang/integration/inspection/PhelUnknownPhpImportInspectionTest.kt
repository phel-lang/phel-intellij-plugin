package org.phellang.integration.inspection

import org.phellang.inspection.PhelUnknownPhpImportInspection
import org.phellang.integration.PhelIntegrationTestCase

/** The tests with the PHP plugin are in `PhpUnknownImportTest`. */
class PhelUnknownPhpImportInspectionTest : PhelIntegrationTestCase() {

    fun testNothingIsReportedWithoutAnAnswerOfPhp() {
        val file = myFixture.configureByText("main.phel", "(ns a.b (:use App.Nope))")

        assertEmpty(problemsIn(file, PhelUnknownPhpImportInspection()))
    }
}
