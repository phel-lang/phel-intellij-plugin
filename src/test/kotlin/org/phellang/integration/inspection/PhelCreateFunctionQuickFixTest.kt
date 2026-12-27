package org.phellang.integration.inspection

import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.inspection.PhelUnresolvedSymbolInspection

class PhelCreateFunctionQuickFixTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun applyFix(source: String): String? {
        myFixture.enableInspections(PhelUnresolvedSymbolInspection::class.java)
        myFixture.configureByText("q${fileIndex++}.phel", "(ns my\\app)\n$source")

        val fix = myFixture.getAllQuickFixes().firstOrNull { it.familyName == "Create function" } ?: return null
        myFixture.launchAction(fix)

        return myFixture.file.text
    }

    fun testFallsBackToPositionalNames() {
        val result = applyFix("(defn demoing [n] (compute (dec n) 42))")

        assertTrue("expected positional names, got:\n$result", result!!.contains("(defn compute [arg1 arg2]"))
    }

    fun testRepeatedArgumentDoesNotProduceDuplicateParameters() {
        val result = applyFix("(defn demoing [x] (pair x x))")

        assertTrue("parameters must be distinct, got:\n$result", result!!.contains("(defn pair [x arg2]"))
    }

    fun testCreatesANoArgumentFunction() {
        val result = applyFix("(defn demoing [] (setup))")

        assertTrue("expected an empty vector, got:\n$result", result!!.contains("(defn setup []"))
    }

    fun testNoFixIsOfferedOutsideCallPosition() {
        myFixture.enableInspections(PhelUnresolvedSymbolInspection::class.java)
        myFixture.configureByText("q${fileIndex++}.phel", "(ns my\\app)\n(defn demoing [] (println asdfasdfasdf))")

        val fixes = myFixture.getAllQuickFixes().map { it.familyName }

        assertFalse("no Create function outside a call: $fixes", fixes.contains("Create function"))
    }
}
