package org.phellang.integration.inspection

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementVisitor
import org.phellang.core.highlighting.PhelAnnotationConstants.DEPRECATED_SYMBOL
import org.phellang.fixtures.PhelDeprecatedFunctionFixtures
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.inspection.deprecated.PhelDeprecatedFunctionInspection
import org.phellang.language.psi.files.PhelFile
import org.phellang.registry.PhelFunctionRegistry

/**
 * Confirms the deprecated-function inspection actually fires against parsed PSI (it visits
 * symbols, so PhelAccess wrapping doesn't hide them) and skips local bindings that shadow a
 * deprecated core name.
 */
class PhelDeprecatedFunctionInspectionFiringTest : PhelIntegrationTestCase() {

    // 'put' and 'str-contains?' are supplied as fixtures; the inspection under test reaches them
    // through the ordinary registry lookup.
    override fun setUp() {
        super.setUp()
        PhelFunctionRegistry.installTestFunctions(PhelDeprecatedFunctionFixtures.ALL)
    }

    override fun tearDown() {
        try {
            PhelFunctionRegistry.clearTestFunctions()
        } finally {
            super.tearDown()
        }
    }

    fun testDeprecatedCallIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(put {} :a 1)\n")
        assertTrue("deprecated 'put' should be flagged, got $warnings", warnings.any { it.contains("put") })
    }

    /**
     * The one deprecation the 0.52.0 registry carries for real: Phel 0.51.0 deprecated
     * `to-php-array` in favour of `to-array` (phel-lang #3076). It comes from the generated data,
     * not from the fixtures, so this pins that the regenerated registry still feeds the inspection.
     */
    fun testToPhpArrayIsReportedDeprecatedWithItsReplacement() {
        val warnings = inspect("(ns app\\m)\n(to-php-array [1 2 3])\n")
        assertEquals(listOf("'to-php-array' is deprecated since 0.51.0. Use 'to-array' instead"), warnings)
    }

    fun testDeprecatedPhpFunctionIsFlaggedWhenCalledAndWhenPassed() {
        val expected = "'php/spl_object_hash' is deprecated since PHP 8.6, consider using spl_object_id() instead"
        assertEquals(listOf(expected), inspect("(ns app\\m)\n(php/spl_object_hash x)\n"))
        assertEquals(listOf(expected), inspect("(ns app\\m)\n(map php/spl_object_hash xs)\n"))
    }

    fun testDeprecatedPhpAliasIsReplacedByItsFunctionWithoutARequire() {
        myFixture.enableInspections(PhelDeprecatedFunctionInspection())
        myFixture.configureByText("alias.phel", "(ns app\\m)\n(php/is_<caret>long 1)\n")
        assertTrue(myFixture.doHighlighting().any { it.description == "'php/is_long' is deprecated since PHP 8.6. Use 'php/is_int' instead" })

        myFixture.launchAction(myFixture.findSingleIntention("Replace with 'php/is_int'"))

        myFixture.checkResult("(ns app\\m)\n(php/is_int 1)\n")
    }

    fun testOwnFunctionNamedLikeADeprecatedPhpFunctionIsNotFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn metaphone [s] s)\n(metaphone \"a\")\n(text/metaphone \"a\")\n")
        assertTrue("only php/metaphone is deprecated, got $warnings", warnings.isEmpty())
    }

    fun testAProjectFunctionNamedLikeADeprecatedOneIsNotFlaggedThroughItsAlias() {
        assertEmpty(inspect("(ns app.m\n  (:require app.util :as u))\n(u/put {} :a 1)\n"))
    }

    fun testAProjectFunctionNamedLikeADeprecatedOneIsNotStruckThrough() {
        assertFalse("u/put" in struckThrough("(ns app.m\n  (:require app.util :as u))\n(u/put {} :a 1)\n"))
        assertTrue("c/put" in struckThrough("(ns app.m\n  (:require phel.core :as c))\n(c/put {} :a 1)\n"))
    }

    fun testAReferredProjectFunctionNamedLikeADeprecatedOneIsNotFlagged() {
        val ofTheProject = "(ns app.m\n  (:require app.util :refer [put]))\n(put {} :a 1)\n"
        val ofCore = "(ns app.m\n  (:require phel.core :refer [put]))\n(put {} :a 1)\n"

        assertEmpty(inspect(ofTheProject))
        assertEmpty(struckThrough(ofTheProject))
        assertContainsElements(inspect(ofCore), "'put' is deprecated since 0.25.0. Use 'assoc' instead")
        assertContainsElements(struckThrough(ofCore), "put")
    }

    fun testAQualifiedCoreFunctionIsReportedWithItsVersionAndReplacement() {
        assertEquals(
            listOf("'core/put' is deprecated since 0.25.0. Use 'assoc' instead"),
            inspect("(ns app.m)\n(core/put {} :a 1)\n"),
        )
        assertEquals(
            listOf("'c/put' is deprecated since 0.25.0. Use 'assoc' instead"),
            inspect("(ns app.m\n  (:require phel.core :as c))\n(c/put {} :a 1)\n"),
        )
        assertEmpty(inspect("(ns app.m)\n(core/map inc [1])\n"))
    }

    fun testAReplacementInAnotherNamespaceIsRequired() {
        myFixture.enableInspections(PhelDeprecatedFunctionInspection())
        myFixture.configureByText("namespaced.phel", "(ns app.m)\n(str-con<caret>tains? \"ab\" \"a\")\n")
        myFixture.doHighlighting()

        myFixture.launchAction(myFixture.findSingleIntention("Replace with 'string/contains?'"))

        myFixture.checkResult("(ns app.m\n  (:require phel.string))\n(string/contains? \"ab\" \"a\")\n")
    }

    fun testLocallyBoundNameShadowingDeprecatedIsNotFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f [put]\n  (put 1))\n")
        assertTrue("local param shadowing 'put' should not be flagged: $warnings", warnings.isEmpty())
    }

    /** The symbols painted as deprecated. */
    private fun struckThrough(text: String): List<String> {
        myFixture.configureByText("struck.phel", text)
        return myFixture.doHighlighting().filter { it.forcedTextAttributesKey == DEPRECATED_SYMBOL }.map { it.text }
    }

    private fun inspect(text: String): List<String> {
        val file = myFixture.configureByText("a.phel", text) as PhelFile
        val holder = ProblemsHolder(InspectionManager.getInstance(project), file, true)
        val visitor = PhelDeprecatedFunctionInspection().buildVisitor(holder, true)
        file.accept(object : PsiRecursiveElementVisitor() {
            override fun visitElement(element: PsiElement) {
                element.accept(visitor)
                super.visitElement(element)
            }
        })
        return holder.results.map { it.descriptionTemplate }
    }
}
