package org.phellang.integration.inspection

import com.intellij.codeInsight.intention.IntentionAction
import org.phellang.inspection.deprecated.PhelSupersededFormInspection
import org.phellang.integration.PhelIntegrationTestCase

/**
 * The replacement offered on `php/->`, `php/::` and `php/new`, which Phel 0.52 removed as source, and on
 * `php/Foo::BAR`, which Phel 1.0 stopped reading.
 *
 * Most reorder the call, so what matters as much as the rewrites is where none is offered: a fix that
 * mangles a working call is worse than none.
 */
class PhelSupersededFormQuickFixTest : PhelIntegrationTestCase() {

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
        assertRewritten("(cond-> 1 (php/-> o (valid)) inc)", "(cond-> 1 (.valid o) inc)")
        assertRewritten("(cond->> 1 true inc (php/:: Foo BAR) dec)", "(cond->> 1 true inc Foo/BAR dec)")
    }

    fun testNoReplacementWhereItCouldBeWrong() {
        assertNotOffered("(php/-> o)")
        assertNotOffered("(-> d (php/-> (setTime 1 2) (format \"Y\")))")
        assertNotOffered("(->> d (php/-> o (format)))")
        assertNotOffered("(cond-> d true (php/-> (format \"Y\")))")
        assertNotOffered("(cond-> d a (f) b (php/-> (setTime 1 2) (format \"Y\")))")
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

    fun testANewObject() {
        assertRewritten("(php/new \\DateTime \"now\")", "(new \\DateTime \"now\")")
        assertRewritten("(php/new cls)", "(new cls)")
        assertRewritten("(->> \"boom\" (php/new \\Exception))", "(->> \"boom\" (new \\Exception))")
        assertRewritten("(defmacro make [c & r] `(php/new ~c ~@r))", "(defmacro make [c & r] `(new ~c ~@r))")
        assertNotOffered("'(php/new Foo)")
        assertNotOffered("(apply php/new xs)")
    }

    fun testAStaticMethod() {
        assertRewritten("(php/:: \\DateTime (createFromFormat \"Y\" y))", "(\\DateTime/createFromFormat \"Y\" y)")
        assertRewritten("(php/:: Foo (make))", "(Foo/make)")
        assertRewritten("(php/:: \\App\\Foo\n  (make 1\n        2))", "(\\App\\Foo/make 1\n        2)")
        assertRewritten("(php/:: Foo ; the class\n  (make 1))", "(Foo/make ; the class\n  1)")
        assertRewritten("(map #(php/:: Foo (make %)) xs)", "(map #(Foo/make %) xs)")
    }

    fun testAConstantOrStaticProperty() {
        assertRewritten("(php/:: \\DateTimeInterface ATOM)", "\\DateTimeInterface/ATOM")
        assertRewritten("(f [(php/:: Foo BAR)] 1)", "(f [Foo/BAR] 1)")
        assertRewritten("(php/:: Foo ${'$'}slot)", "Foo/${'$'}slot")
        assertRewritten("(set! (php/:: Foo slot) 1)", "(set! Foo/slot 1)")
        assertRewritten("(defmacro bar [] `(php/:: Foo BAR))", "(defmacro bar [] `Foo/BAR)")
        assertRewritten("(-> (php/:: Foo BAR) (count))", "(-> Foo/BAR (count))")
    }

    fun testAChainFromAStaticMember() {
        assertRewritten("(php/:: Foo (make 1) (bar 2) name)", "(.-name (.bar (Foo/make 1) 2))")
        assertRewritten("(php/:: Foo BAR (count))", "(.count Foo/BAR)")
        assertRewritten("(php/:: Foo ${'$'}slot name)", "(.-name Foo/${'$'}slot)")
    }

    fun testNoStaticReplacementWhereItCouldBeWrong() {
        assertNotOffered("(php/:: Foo)")
        assertNotOffered("(php/:: cls (make))")
        assertNotOffered("(php/:: stdClass class)")
        assertNotOffered("(php/:: (f) (make))")
        assertNotOffered("(php/:: Foo/BAR (make))")
        assertNotOffered("(php/:: Foo (~m 1))")
        assertNotOffered("(php/:: Foo (${'$'}slot))")
        assertNotOffered("(php/:: Foo BAR ${'$'}slot)")
        assertNotOffered("(-> Foo (php/:: (make 1)))")
        assertNotOffered("(-> x (php/:: Foo (make 1)))")
        assertNotOffered("(php/:: Foo (make 1)")
        assertNotOffered("'(php/:: Foo BAR)")
    }

    /** `((php/:: Foo BAR) 1)` calls what the constant holds, `(Foo/BAR 1)` a static method. */
    fun testAConstantIsNotOfferedWhereASymbolWouldReadDifferently() {
        assertNotOffered("((php/:: Foo BAR) 1)")
        assertNotOffered("(map #(php/:: Foo BAR) xs)")
        assertNotOffered("(f(php/:: Foo BAR))")
        assertNotOffered("(php/:: Foo ; the class\n  BAR)")
        assertNotOffered("(#?(:phel (php/:: Foo BAR)) 1)")
        assertRewritten("((php/:: Foo (make)) 1)", "((Foo/make) 1)")
        assertRewritten("(#_ (php/:: Foo BAR))", "(#_ Foo/BAR)")
    }

    fun testFixAllRewritesEveryForm() {
        configure("(php/-> (php/new \\DateTime) (format (php/:: \\DateTimeInterface ATOM)))\n(set-var x 1)")
        val fixAll = myFixture.availableIntentions.single { it.text.startsWith("Fix all") }

        myFixture.launchAction(fixAll)

        assertEquals("(ns app.main)\n(.format (new \\DateTime) \\DateTimeInterface/ATOM)\n(set-var x 1)", myFixture.file.text)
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

    /** `php/Foo::BAR` is one name, so only that name changes, to the spelling the compiler's own message gives. */
    fun testAClassMember() {
        assertRewritten("(f php/PDO::ATTR_ERRMODE)", "(f PDO/ATTR_ERRMODE)")
        assertRewritten("(php/DateTime::createFromFormat \"U\" \"0\")", "(DateTime/createFromFormat \"U\" \"0\")")
        assertRewritten("(f php/\\DateTime::ATOM)", "(f DateTime/ATOM)")
        assertRewritten("(f php/Vendor\\Foo::\$bar)", "(f Vendor.Foo/\$bar)")
        assertRewritten("(f php/pdo::ATTR_ERRMODE)", "(f \\pdo/ATTR_ERRMODE)")
        assertRewritten("(f php/vendor\\Foo::BAR)", "(f \\vendor\\Foo/BAR)")
    }

    /** `DateTime/ATOM` would be the imported class here, and `php/DateTime::ATOM` never was. */
    fun testAClassMemberWhoseNameIsTakenByAUse() {
        myFixture.configureByText("used.phel", "(ns app.main (:use App.DateTime))\n(f php/Date<caret>Time::ATOM)")
        myFixture.launchAction(replacement()!!)

        assertEquals("(ns app.main (:use App.DateTime))\n(f \\DateTime/ATOM)", myFixture.file.text)
    }

    fun testAClassMemberWithoutASpellingOrInQuotedData() {
        assertNotOffered("(f php/self::BAR)")
        assertNotOffered("(f 'php/PDO::ATTR_ERRMODE)")
        assertEmpty(myFixture.doHighlighting().mapNotNull { it.description })
    }

    private fun configure(source: String) {
        myFixture.configureByText("superseded.phel", "(ns app.main)\n$source")
        myFixture.editor.caretModel.moveToOffset(REMOVED_FORM.find(myFixture.file.text)!!.range.first + 1)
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

    private companion object {
        val REMOVED_FORM = Regex("php/(->|::|new|[\\\\\\w]+::)")
    }
}
