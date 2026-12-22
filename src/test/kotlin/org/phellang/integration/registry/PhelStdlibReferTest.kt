package org.phellang.integration.registry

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

        assertEquals("phel.debug left Phel in 0.52.0 and is still accepted", listOf("phel.debug"), empty)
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

    fun testCompletionOffersTheNamesOfItsNamespace() {
        myFixture.configureByText("refer.phel", "(ns app.main\n  (:require phel.walk :refer [<caret>]))\n")
        myFixture.completeBasic()

        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "postwalk", "prewalk")
    }

    private fun unresolvedIn(require: String): List<String> {
        val file = myFixture.configureByText("refer.phel", "(ns app.main\n  (:require $require))\n") as PhelFile
        PhelProjectSymbolIndex.getInstance(project).refreshFileFromPsi(file)
        return myFixture.doHighlighting()
            .filter { it.severity >= HighlightSeverity.WARNING }
            .mapNotNull { it.description }
            .filter { it.startsWith("Cannot resolve") }
    }
}
