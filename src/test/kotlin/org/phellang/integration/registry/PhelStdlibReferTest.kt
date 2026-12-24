package org.phellang.integration.registry

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.language.psi.files.PhelFile
import org.phellang.registry.PhelFunctionRegistry

/**
 * `:refer` from every stdlib namespace.
 *
 * Its lookup went through a hand-kept list of 15 namespaces, so `(:require phel.walk :refer [postwalk])`
 * was reported as "Cannot resolve 'postwalk'" and completion offered nothing there.
 */
class PhelStdlibReferTest : PhelIntegrationTestCase() {

    fun testEveryStdlibNamespaceHasItsFunctions() {
        val empty = PhelProjectNamespaceFinder.STANDARD_LIBRARY_NAMESPACES.filter {
            PhelFunctionRegistry.getFunctionsIn(PhelProjectNamespaceFinder.registryNamespaceOf(it)!!).isEmpty()
        }

        assertEmpty(empty)
    }

    fun testANameOfItsNamespaceIsAccepted() {
        assertEmpty(unresolvedIn("phel.walk :refer [postwalk]"))
        assertEmpty(unresolvedIn("phel.router :refer [flatten-routes]"))
        assertEmpty(unresolvedIn("phel.http-client :refer [get]"))
        assertEmpty(unresolvedIn("phel.schema.coercer :refer [coerce]"))
    }

    fun testAnUnknownNameIsReported() {
        assertEquals(listOf("Cannot resolve 'nope' in namespace 'phel.walk'"), unresolvedIn("phel.walk :refer [nope]"))
        assertEquals(
            listOf("Cannot resolve 'postwalk' in namespace 'phel.schema.coercer'"),
            unresolvedIn("phel.schema.coercer :refer [postwalk]"),
        )
    }

    fun testANameReferredTwiceIsReportedOnTheSecondOne() {
        val duplicates = warningsIn("phel.walk :refer [postwalk prewalk postwalk]")
            .filter { it.description.orEmpty().endsWith("is already referred") }

        assertEquals(listOf("'postwalk' is already referred"), duplicates.map { it.description })
        assertEquals(myFixture.file.text.lastIndexOf("postwalk"), duplicates.single().startOffset)
    }

    fun testANameTheListDiscardsIsNotReferredTwice() {
        for (list in listOf("[#_postwalk postwalk]", "[postwalk #_postwalk]")) {
            assertEmpty(warningsIn("phel.walk :refer $list").filter { it.description.orEmpty().endsWith("is already referred") })
        }
    }

    fun testCompletionOffersTheNamesOfItsNamespace() {
        myFixture.configureByText("refer.phel", "(ns app.main\n  (:require phel.walk :refer [<caret>]))\n")
        myFixture.completeBasic()

        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "postwalk", "prewalk")
    }

    fun testCompletionLeavesOutTheNamesAlreadyReferred() {
        myFixture.configureByText("refer.phel", "(ns app.main\n  (:require phel.walk :refer [postwalk <caret>]))\n")
        myFixture.completeBasic()

        val offered = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(offered, "prewalk")
        assertDoesntContain(offered, "postwalk")
    }

    private fun unresolvedIn(require: String): List<String> =
        warningsIn(require).mapNotNull { it.description }.filter { it.startsWith("Cannot resolve") }

    private fun warningsIn(require: String): List<HighlightInfo> {
        val file = myFixture.configureByText("refer.phel", "(ns app.main\n  (:require $require))\n") as PhelFile
        PhelProjectSymbolIndex.getInstance(project).refreshFileFromPsi(file)
        return myFixture.doHighlighting().filter { it.severity >= HighlightSeverity.WARNING }
    }
}
