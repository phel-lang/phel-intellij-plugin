package org.phellang.integration.inspection

import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.inspection.deprecated.PhelRemovedShortFnInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhelRemovedShortFnInspectionTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun configured(source: String): PhelFile =
        myFixture.configureByText("pipe${fileIndex++}.phel", "(ns app.m)\n$source\n") as PhelFile

    private fun removed(source: String) = problemsIn(configured(source), PhelRemovedShortFnInspection::class.java)

    fun testAPipeShortFunctionIsReported() {
        val problems = removed("(defn f [xs] (map |(inc $) xs))")

        assertEquals(1, problems.size)
        assertEquals("'|(...)' short functions were removed in Phel 0.50; write #(...) with % placeholders", problems.single().descriptionTemplate)
    }

    fun testWhatOnlyLooksLikeOneIsNotReported() {
        assertEmpty(removed("(defn f [xs] (map #(inc %) xs))"))
        assertEmpty(removed("(defn f [xs] (map | (inc 1) xs))"))
        assertEmpty(removed("(defn f [] (php/| 1 2))"))
    }

    private fun fixed(source: String): String {
        myFixture.enableInspections(PhelRemovedShortFnInspection::class.java)
        configured(source)
        myFixture.launchAction(quickFixes().single())

        return myFixture.file.text.substringAfter("(ns app.m)\n").trimEnd()
    }

    fun testTheQuickFixRespellsThePlaceholders() {
        assertEquals("(map #(inc %) xs)", fixed("(map |(inc $) xs)"))
        assertEquals("(map #(+ %1 %2) xs ys)", fixed("(map |(+ $1 $2) xs ys)"))
        assertEquals("(map #(apply str %&) xs)", fixed("(map |(apply str $&) xs)"))
    }

    fun testTheQuickFixLeavesStringsAndOtherNamesAlone() {
        assertEquals("(map #(str \"\$\" % \$x) xs)", fixed("(map |(str \"\$\" $ \$x) xs)"))
    }

    /** A `#(...)` in another one is no valid Phel. */
    fun testNoQuickFixWhenTheBodyHoldsAHashFn() {
        myFixture.enableInspections(PhelRemovedShortFnInspection::class.java)
        val file = configured("(map |(map #(inc %) $) xss)")

        assertSize(1, problemsIn(file, PhelRemovedShortFnInspection::class.java))
        assertEmpty(quickFixes())
    }

    fun testItsPartsAreNotReportedAsUnresolved() {
        val file = configured("(defn g [xs] (map |(+ $1 $2) xs xs))")

        assertEmpty(problemsIn(file, PhelUnresolvedSymbolInspection::class.java).map { it.descriptionTemplate })
    }
}
