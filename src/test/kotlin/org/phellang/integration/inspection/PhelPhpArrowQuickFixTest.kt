package org.phellang.integration.inspection

import com.intellij.codeInsight.intention.IntentionAction
import org.phellang.inspection.deprecated.PhelSupersededFormInspection
import org.phellang.integration.PhelIntegrationTestCase

/**
 * The replacement offered on `php/->`, which Phel 0.52 removed as source.
 *
 * It reorders the call, so what matters as much as the rewrites is where none is offered: a fix that
 * mangles a working call is worse than none.
 */
class PhelPhpArrowQuickFixTest : PhelIntegrationTestCase() {

    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(PhelSupersededFormInspection())
    }

    fun testAMethodCall() {
        assertRewritten("(php/-> d (format \"Y\"))", "(.format d \"Y\")")
        assertRewritten("(php/-> d (setTime 1 (inc 2)))", "(.setTime d 1 (inc 2))")
        assertRewritten("(php/-> d (getTimestamp))", "(.getTimestamp d)")
        assertRewritten("(php/-> (new \\DateTime) (format \"Y\"))", "(.format (new \\DateTime) \"Y\")")
    }

    fun testAField() {
        assertRewritten("(php/-> o name)", "(.-name o)")
        assertRewritten("(set! (php/-> o name) 1)", "(set! (.-name o) 1)")
    }

    fun testAChainNestsFromTheInside() {
        assertRewritten("(php/-> d (setTime 1 2) (modify \"+1 day\") (format \"Y\"))", "(.format (.modify (.setTime d 1 2) \"+1 day\") \"Y\")")
        assertRewritten("(php/-> o child (count))", "(.count (.-child o))")
        assertRewritten("(php/-> o (child) name)", "(.-name (.child o))")
        assertRewritten("(php/-> o a b)", "(.-b (.-a o))")
    }

    fun testLinesAndCommentsAreKept() {
        assertRewritten("(php/-> d\n  (format \"Y\"))", "(.format d \"Y\")")
        assertRewritten("(php/-> d ; the date\n  (format \"Y\"))", "(.format d ; the date\n  \"Y\")")
        assertRewritten("(php/-> d ; the date\n  (getTimestamp))", "(.getTimestamp d ; the date\n  )")
        assertRewritten("(php/-> d (format ; the year\n  \"Y\"))", "(.format d ; the year\n  \"Y\")")
        assertRewritten("(php/-> d (format \"Y\" ; the year\n  ))", "(.format d \"Y\" ; the year\n  )")
        assertRewritten("(php/-> d #_(old) (format #_\"X\" \"Y\"))", "(.format d #_(old) #_\"X\" \"Y\")")
    }

    fun testInsideAShortFunctionAndAMacroTemplate() {
        assertRewritten("(map #(php/-> % (format \"Y\")) ds)", "(map #(.format % \"Y\") ds)")
        assertRewritten("(defmacro year [x & r] `(php/-> ~x (format ~@r)))", "(defmacro year [x & r] `(.format ~x ~@r))")
    }

    fun testAThreadedStepHasNoObjectOfItsOwn() {
        assertRewritten("(-> d (php/-> (format \"Y\")))", "(-> d (.format \"Y\"))")
        assertRewritten("(some-> o (php/-> name))", "(some-> o (.-name))")
        assertRewritten("(doto a (php/-> (append 1)))", "(doto a (.append 1))")
        assertRewritten("(-> (php/-> o (child)) (f))", "(-> (.child o) (f))")
        assertRewritten("(-> x (f (php/-> o (child))))", "(-> x (f (.child o)))")
        assertRewritten("(as-> d x (php/-> x (format \"Y\")))", "(as-> d x (.format x \"Y\"))")
    }

    fun testNoReplacementWhereItCouldBeWrong() {
        assertNotOffered("(php/-> o)")
        assertNotOffered("(-> d (php/-> (setTime 1 2) (format \"Y\")))")
        assertNotOffered("(->> d (php/-> o (format)))")
        assertNotOffered("(cond-> d true (php/-> (format \"Y\")))")
        assertNotOffered("(defmacro call [x m] `(php/-> ~x (~m 1)))")
        assertNotOffered("(php/-> o \"name\")")
        assertNotOffered("(php/-> o ())")
        assertNotOffered("(php/-> o ^:x (m 1))")
        assertNotOffered("(defmacro call [x] `(php/-> ~x ~(m 1)))")
        assertNotOffered("(quote (php/-> o name))")
        assertNotOffered("'(php/-> o name)")
        assertNotOffered("(map php/-> xs)")
        assertNotOffered("(php/-> o (#_old format \"Y\"))")
    }

    fun testNoReplacementWhereTheObjectMayBeSeveralForms() {
        assertNotOffered("(defmacro call [& args] `(php/-> ~@args (count)))")
        assertNotOffered("(php/-> #?@(:phel [o child]) (count))")
        assertNotOffered("(php/-> #?(:clj o) child (count))")
    }

    fun testNoReplacementWhereAValueIsThreadedInFromFurtherOut() {
        assertNotOffered("(-> o #?(:phel (php/-> child (count))))")
        assertNotOffered("(-> o (-> (php/-> child (count))))")
        assertRewritten("(-> (-> (php/-> o (child))) (f))", "(-> (-> (.child o)) (f))")
        assertRewritten("(f #?(:phel (php/-> o (child))))", "(f #?(:phel (.child o)))")
    }

    fun testNoReplacementWhileTheCallIsUnfinished() {
        assertNotOffered("(php/-> o (m 12")
        assertNotOffered("(php/-> o (m x")
        assertNotOffered("(php/-> o (m x)")
        assertNotOffered("(php/-> o name")
    }

    fun testUnusualSpacing() {
        assertRewritten("(php/-> o, (m 1, 2))", "(.m o 1, 2)")
        assertRewritten("(php/-> o(m 1)(n))", "(.n (.m o 1))")
        assertRewritten("(php/-> o (m(f)))", "(.m o (f))")
        assertRewritten("(php/->(f) (m 1))", "(.m (f) 1)")
        assertRewritten("(-> d (php/->(format \"Y\")))", "(-> d (.format \"Y\"))")
        assertRewritten("(-> d (php/->(getTimestamp)))", "(-> d (.getTimestamp))")
        assertRewritten("(php/-> (f #?(:phel 1)) (m))", "(.m (f #?(:phel 1)))")
    }

    fun testAnAssignedField() {
        assertRewritten("(php/oset (php/-> o child name) 1)", "(php/oset (.-name (.-child o)) 1)")
    }

    fun testFixAllRewritesNestedCalls() {
        configure("(php/-> (php/-> d (setTime 1 (php/-> o hour))) (format \"Y\"))\n(php/-> o name)")
        val fixAll = myFixture.availableIntentions.single { it.text.startsWith("Fix all") }

        myFixture.launchAction(fixAll)

        assertEquals("(ns app.main)\n(.format (.setTime d 1 (.-hour o)) \"Y\")\n(.-name o)", myFixture.file.text)
    }

    fun testTheBulbShowsTheReplacementAndItsPreview() {
        configure("(php/-> d (format \"Y\"))")
        val fix = replacement()!!

        assertEquals("Replace with '(.format d \"Y\")'", fix.text)
        assertEquals("(ns app.main)\n(.format d \"Y\")", myFixture.getIntentionPreviewText(fix))
        myFixture.checkPreviewAndLaunchAction(fix)
    }

    fun testTheMessageLeavesTheReplacementToTheBulb() {
        configure("(php/-> d (format \"Y\"))")
        assertEquals(listOf("[PHEL012] 'php/->' was removed as source in Phel 0.52"), errors())

        configure("(php/-> o)")
        assertEquals(
            listOf("[PHEL012] 'php/->' was removed as source in Phel 0.52; write (.method obj arg) or (.-field obj) instead"),
            errors(),
        )
    }

    private fun configure(source: String) {
        myFixture.configureByText("arrow.phel", "(ns app.main)\n$source")
        myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf("php/->") + 1)
    }

    private fun replacement(): IntentionAction? =
        myFixture.availableIntentions.singleOrNull { it.text.startsWith("Replace with '") }

    private fun assertRewritten(source: String, expected: String) {
        configure(source)
        val fix = replacement() ?: error("no replacement offered for $source")
        myFixture.launchAction(fix)
        assertEquals("(ns app.main)\n$expected", myFixture.file.text)
    }

    private fun assertNotOffered(source: String) {
        configure(source)
        assertNull("offered for $source: ${replacement()?.text}", replacement())
    }

    private fun errors(): List<String> =
        myFixture.doHighlighting().mapNotNull { it.description }.filter { it.startsWith("[PHEL012]") }
}
