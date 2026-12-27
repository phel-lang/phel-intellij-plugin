package org.phellang.integration.inspection

import org.phellang.inspection.analysis.PhelUnknownPhpImportFinder
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.files.PhelFile

/**
 * The tests with the PHP plugin are in `PhpUnknownImportTest`. Here nobody answers, as when a new version of that
 * plugin works in another way.
 */
class PhelUnknownPhpImportInspectionTest : PhelIntegrationTestCase() {

    fun testNothingIsReportedWithoutAnAnswerOfPhp() {
        val file = myFixture.configureByText("main.phel", "(ns a.b (:use App.Nope))") as PhelFile
        val declaration = PhelNamespaceForm.findNamespaceDeclaration(file)!!

        assertEmpty(PhelUnknownPhpImportFinder.unknownClassesIn(declaration))
    }
}
