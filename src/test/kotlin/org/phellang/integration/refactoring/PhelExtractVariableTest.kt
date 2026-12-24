package org.phellang.integration.refactoring

import com.intellij.refactoring.util.CommonRefactoringUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.refactoring.extract.PhelIntroduceVariableHandler

/**
 * Extract Variable, driven through the handler so selection handling is exercised too.
 *
 * The interesting part is *where the binding goes*, and there are three answers: append to an
 * enclosing `let`, wrap a function body, or wrap the expression where it stands. Each is a separate
 * case below.
 */
class PhelExtractVariableTest : PhelIntegrationTestCase() {

    private val handler = PhelIntroduceVariableHandler()
    private var fileIndex = 0

    /** `<selection>`/`</selection>` marks the expression; a bare `<caret>` uses the form at the caret. */
    private fun extracted(source: String): String {
        myFixture.configureByText("ev${fileIndex++}.phel", source)
        handler.invoke(project, myFixture.editor, myFixture.file, null)

        return myFixture.editor.document.text
    }

    // ---- 1. append to an enclosing let ----

    /** Nesting a second `let` inside the first would say the same thing with more brackets. */
    fun testAppendsToAnEnclosingLet() {
        val extracted = extracted("(ns app\\m)\n(defn f [] (let [a 1] (+ a <selection>(* 2 3)</selection>)))\n")

        assertEquals("(ns app\\m)\n(defn f [] (let [a 1 x (* 2 3)] (+ a x)))\n", extracted)
    }

    fun testAppendsAfterSeveralExistingBindings() {
        val extracted = extracted("(ns app\\m)\n(defn f [] (let [a 1 b 2] <selection>(+ a b)</selection>))\n")

        assertEquals("(ns app\\m)\n(defn f [] (let [a 1 b 2 x (+ a b)] x))\n", extracted)
    }

    /** An expression in the *bindings* is not in the body, so that `let` is not the target. */
    fun testDoesNotAppendToALetWhoseBindingsHoldTheExpression() {
        val extracted = extracted("(ns app\\m)\n(defn f [] (let [a <selection>(* 2 3)</selection>] a))\n")

        assertEquals("(ns app\\m)\n(defn f [] (let [x (* 2 3)] (let [a x] a)))\n", extracted)
    }

    // ---- 2. wrap a function body ----

    /** Wrapping only the expression would give `(let [x expr] x)`, a binding nothing can reach. */
    fun testWrapsAFunctionBody() {
        val extracted = extracted("(ns app\\m)\n(defn f [] (+ 1 <selection>(* 2 3)</selection>))\n")

        assertEquals("(ns app\\m)\n(defn f [] (let [x (* 2 3)] (+ 1 x)))\n", extracted)
    }

    fun testWrapsEveryBodyFormNotJustTheOneHoldingTheExpression() {
        val extracted = extracted("(ns app\\m)\n(defn f [] (println 1) (+ 1 <selection>(* 2 3)</selection>))\n")

        assertEquals("(ns app\\m)\n(defn f [] (let [x (* 2 3)] (println 1) (+ 1 x)))\n", extracted)
    }

    /** A parameter vector is not a body, so the expression must be past it. */
    fun testWrapsTheBodyOfAFunctionWithParameters() {
        val extracted = extracted("(ns app\\m)\n(defn f [n] (+ n <selection>(* 2 3)</selection>))\n")

        assertEquals("(ns app\\m)\n(defn f [n] (let [x (* 2 3)] (+ n x)))\n", extracted)
    }

    // ---- 3. wrap where it stands ----

    /** A `def` value is not a body; wrapping in place is all it allows. */
    fun testWrapsADefValueWhereItStands() {
        val extracted = extracted("(ns app\\m)\n(def answer <selection>(+ 1 2)</selection>)\n")

        assertEquals("(ns app\\m)\n(def answer (let [x (+ 1 2)] x))\n", extracted)
    }

    // ---- the nearest form that binds names decides ----

    /** A binding added to a `for` head is not a binding there, and one added to a `loop` changes what `recur` takes. */
    fun testWrapsTheBodyOfALoop() {
        assertExtracted(
            "(defn f [xs] (for [a :in xs] (+ a <selection>(* a 3)</selection>)))",
            "(defn f [xs] (for [a :in xs] (let [x (* a 3)] (+ a x))))",
        )
        assertExtracted(
            "(defn f [] (loop [i 0] (println i) (recur (+ i <selection>(* i 3)</selection>))))",
            "(defn f [] (loop [i 0] (let [x (* i 3)] (println i) (recur (+ i x)))))",
        )
    }

    /** Phel accepts exactly one binding here. */
    fun testWrapsTheBodyOfAFormThatTakesOneBinding() {
        assertExtracted(
            "(defn f [m] (when-let [a (:a m)] (+ a <selection>(* a 3)</selection>)))",
            "(defn f [m] (when-let [a (:a m)] (let [x (* a 3)] (+ a x))))",
        )
    }

    /** Only the branch that runs may see the binding: the other one has no `a`. */
    fun testWrapsOnlyTheBranchOfAnIfLet() {
        assertExtracted(
            "(defn f [m] (if-let [a (:a m)] (+ a <selection>(* a 3)</selection>) 0))",
            "(defn f [m] (if-let [a (:a m)] (let [x (* a 3)] (+ a x)) 0))",
        )
        assertExtracted(
            "(defn f [m] (if-let [a (:a m)] a (+ 1 <selection>(count m)</selection>)))",
            "(defn f [m] (if-let [a (:a m)] a (let [x (count m)] (+ 1 x))))",
        )
    }

    /** `b` does not exist in the outer `let`. */
    fun testStaysInsideAFunctionInTheBodyOfALet() {
        assertExtracted(
            "(defn f [xs] (let [a 1] (map (fn [b] (+ a <selection>(* b 2)</selection>)) xs)))",
            "(defn f [xs] (let [a 1] (map (fn [b] (let [x (* b 2)] (+ a x))) xs)))",
        )
        assertExtracted(
            "(defn f [xs] (let [a 1] (map #(+ a <selection>(* % 2)</selection>) xs)))",
            "(defn f [xs] (let [a 1] (map #(+ a (let [x (* % 2)] x)) xs)))",
        )
    }

    fun testWrapsTheArityThatHoldsTheExpression() {
        assertExtracted(
            "(defn f ([a] (+ a <selection>(* a 3)</selection>)) ([a b] b))",
            "(defn f ([a] (let [x (* a 3)] (+ a x))) ([a b] b))",
        )
    }

    fun testStaysInABindingThatUsesAnEarlierOne() {
        assertExtracted(
            "(defn f [] (let [a 1 b (+ a <selection>(* a 3)</selection>)] b))",
            "(defn f [] (let [a 1 b (+ a (let [x (* a 3)] x))] b))",
        )
    }

    fun testStaysInACatchThatNamesTheException() {
        assertExtracted(
            "(defn f [] (try (g) (catch Exception e (str 1 <selection>(h e)</selection>))))",
            "(defn f [] (try (g) (catch Exception e (str 1 (let [x (h e)] x)))))",
        )
    }

    /** What stands before the parameters is not in the body, so none of the function's names are there. */
    fun testWrapsAnExpressionBeforeTheParametersWhereItStands() {
        assertExtracted(
            "(defn f {:since <selection>(g)</selection>} [a] a)",
            "(defn f {:since (let [x (g)] x)} [a] a)",
        )
        assertExtracted(
            "(defn f {:since <selection>(g)</selection>} [a])",
            "(defn f {:since (let [x (g)] x)} [a])",
        )
    }

    // ---- the nearest form that decides whether the expression runs ----

    /** In front of the `if`, `fact` would call itself for ever. */
    fun testStaysInTheBranchOfACondition() {
        assertExtracted(
            "(defn fact [n] (if (= n 0) 1 (* n <selection>(fact (dec n))</selection>)))",
            "(defn fact [n] (if (= n 0) 1 (let [x (fact (dec n))] (* n x))))",
        )
        assertExtracted(
            "(defn f [n] (cond (zero? n) 0 :else (g <selection>(h n)</selection>)))",
            "(defn f [n] (cond (zero? n) 0 :else (let [x (h n)] (g x))))",
        )
        assertExtracted(
            "(defn f [n] (and n (g <selection>(h n)</selection>)))",
            "(defn f [n] (and n (let [x (h n)] (g x))))",
        )
        assertExtracted(
            "(defn f [n] (condp = n 1 (g <selection>(h n)</selection>)))",
            "(defn f [n] (condp = n 1 (let [x (h n)] (g x))))",
        )
    }

    fun testLeavesAConditionThatAlwaysRuns() {
        assertExtracted(
            "(defn f [n] (if (< <selection>(g n)</selection> 0) 1 2))",
            "(defn f [n] (let [x (g n)] (if (< x 0) 1 2)))",
        )
        assertExtracted(
            "(defn f [n] (->> n (if <selection>(g)</selection> 1)))",
            "(defn f [n] (let [x (g)] (->> n (if x 1))))",
        )
    }

    /** `(-> n (or (g)))` runs `(or n (g))`: the argument that always runs is not a written one. */
    fun testStaysInAConditionThatIsAThreadedStep() {
        assertExtracted(
            "(defn f [n] (-> n (or <selection>(g)</selection>)))",
            "(defn f [n] (-> n (or (let [x (g)] x))))",
        )
        assertExtracted(
            "(defn f [n] (cond-> n true (if (g <selection>(h)</selection>) 1)))",
            "(defn f [n] (cond-> n true (if (let [x (h)] (g x)) 1)))",
        )
    }

    /** A step runs only when its test holds, and gets the value from the macro: the binding goes inside it. */
    fun testStaysInAStepOfAConditionalThread() {
        assertExtracted(
            "(defn f [m] (cond-> m (flag? m) (assoc :a (g <selection>(h)</selection>))))",
            "(defn f [m] (cond-> m (flag? m) (assoc :a (g (let [x (h)] x)))))",
        )
        assertExtracted(
            "(defn f [m] (some-> m (g <selection>(h)</selection>)))",
            "(defn f [m] (some-> m (g (let [x (h)] x))))",
        )
        assertExtracted(
            "(defn f [m] (cond-> m (flag? <selection>(h)</selection>) (assoc :a 1)))",
            "(defn f [m] (cond-> m (let [x (h)] (flag? x)) (assoc :a 1)))",
        )
    }

    /** In front of the `comment` it would start to run. */
    fun testStaysInAComment() {
        assertExtracted(
            "(defn f [] (comment (g <selection>(h)</selection>)))",
            "(defn f [] (comment (let [x (h)] (g x))))",
        )
    }

    /** It runs once for each call of the function. */
    fun testStaysInTheDefaultOfAParameter() {
        assertExtracted(
            "(defn f [xs] (map (fn [{:keys [n] :or {n <selection>(rand-int 10)</selection>}}] n) xs))",
            "(defn f [xs] (map (fn [{:keys [n] :or {n (let [x (rand-int 10)] x)}}] n) xs))",
        )
    }

    /** What `(h)` throws is still caught. */
    fun testStaysInATry() {
        assertExtracted(
            "(defn f [] (try (g <selection>(h)</selection>) (catch Exception _ 0)))",
            "(defn f [] (try (let [x (h)] (g x)) (catch Exception _ 0)))",
        )
        assertExtracted(
            "(defn f [] (try (g) (finally (g <selection>(h)</selection>))))",
            "(defn f [] (try (g) (finally (let [x (h)] (g x)))))",
        )
    }

    /** Only the first collection of a loop is evaluated once. */
    fun testStaysInAPartOfALoopHeadThatRunsForEachElement() {
        assertExtracted(
            "(defn f [xs] (for [a :in xs :let [b <selection>(rand-int 10)</selection>]] b))",
            "(defn f [xs] (for [a :in xs :let [b (let [x (rand-int 10)] x)]] b))",
        )
        assertExtracted(
            "(defn f [xs] (doseq [a xs b (g <selection>(h)</selection>)] b))",
            "(defn f [xs] (doseq [a xs b (g (let [x (h)] x))] b))",
        )
        assertExtracted(
            "(defn f [] (for [a :in <selection>(g)</selection>] a))",
            "(defn f [] (let [x (g)] (for [a :in x] a)))",
        )
    }

    /** They are checked only as the first form of the body. */
    fun testStartsBehindTheConditionsOfAFunction() {
        assertExtracted(
            "(defn f [n] {:pre [(pos? n)]} (g <selection>(inc n)</selection>))",
            "(defn f [n] {:pre [(pos? n)]} (let [x (inc n)] (g x)))",
        )
        assertExtracted(
            "(defn f [n] {:pre [(pos? <selection>(inc n)</selection>)]} n)",
            "(defn f [n] {:pre [(pos? (let [x (inc n)] x))]} n)",
        )
        assertExtracted(
            "(defn f [n] {:n <selection>(inc n)</selection>})",
            "(defn f [n] (let [x (inc n)] {:n x}))",
        )
    }

    private fun assertExtracted(source: String, expected: String) =
        assertEquals("(ns app\\m)\n$expected\n", extracted("(ns app\\m)\n$source\n"))

    // ---- naming ----

    /** The placeholder must not shadow something the expression itself depends on. */
    fun testAvoidsANameAlreadyInUse() {
        val extracted = extracted("(ns app\\m)\n(defn f [x] (+ x <selection>(* 2 3)</selection>))\n")

        assertEquals("(ns app\\m)\n(defn f [x] (let [x2 (* 2 3)] (+ x x2)))\n", extracted)
    }

    // ---- declining ----

    /**
     * A bare name is already a name; binding it to another buys nothing. The user is told rather
     * than left wondering why nothing happened.
     */
    fun testDeclinesASymbolAndSaysWhy() =
        assertDeclined("(defn f [n] (+ n <selection>n</selection>))", "Select an expression to extract.")

    /** A template is evaluated where the macro is used, and a list in a quote is never evaluated. */
    fun testDeclinesAPartOfAQuoteOrATemplate() {
        val reason = "Code in a quote or a template cannot be extracted."

        assertDeclined("(defmacro m [a] `(+ ~a <selection>(* 2 3)</selection>))", reason)
        assertDeclined("(defmacro m [a] `(+ 1 <selection>~(inc a)</selection>))", reason)
        assertDeclined("(def forms '[<selection>(a b)</selection>])", reason)
    }

    fun testExtractsAWholeQuotedList() {
        assertExtracted(
            "(defn f [] (g <selection>'(1 2)</selection>))",
            "(defn f [] (let [x '(1 2)] (g x)))",
        )
    }

    /** `(-> x (foo y))` calls `(foo x y)`, so `(foo y)` on its own is another call. */
    fun testDeclinesAStepOfAThreadingMacro() {
        val reason = "The threading macro around this call adds an argument to it."

        assertDeclined("(defn f [x y] (-> x <selection>(foo y)</selection>))", reason)
        assertDeclined("(defn f [x y] (cond-> x (bar? y) <selection>(foo y)</selection>))", reason)
    }

    fun testExtractsWhatAThreadingMacroDoesNotComplete() {
        assertExtracted(
            "(defn f [x y] (-> <selection>(foo y)</selection> (bar x)))",
            "(defn f [x y] (let [x2 (foo y)] (-> x2 (bar x))))",
        )
        assertExtracted(
            "(defn f [x y] (-> x (foo <selection>(bar y)</selection>)))",
            "(defn f [x y] (let [x2 (bar y)] (-> x (foo x2))))",
        )
    }

    /** `(->> x (-> (foo y) (bar)))` runs `(-> (foo y) (bar) x)`: what comes last moves nothing. */
    fun testExtractsTheStartOfAThreadInAThreadLast() {
        assertExtracted(
            "(defn f [y] (->> inc (-> <selection>(foo y)</selection> (bar))))",
            "(defn f [y] (let [x (foo y)] (->> inc (-> x (bar)))))",
        )
        assertDeclined(
            "(defn f [x y] (-> x (-> <selection>(foo y)</selection>)))",
            "The threading macro around this call adds an argument to it.",
        )
    }

    /** Each looks like a call and is read by the form around it. */
    fun testDeclinesAListThatIsNoCall() {
        val reason = "This is a part of the form around it, not an expression."

        assertDeclined("(defn f [] (try (g) <selection>(catch Exception e 0)</selection>))", reason)
        assertDeclined("(defn f [] (try (g) <selection>(finally (h))</selection>))", reason)
        assertDeclined("(defn f <selection>([a] a)</selection> ([a b] b))", reason)
        assertDeclined("(defn f [] (letfn [<selection>(g [a] a)</selection>] (g 1)))", reason)
        assertDeclined("(defrecord Circle [r] Shape <selection>(area [this] 1)</selection>)", reason)
        assertDeclinedInNs("(ns app.m <selection>(:require phel.string)</selection>)", reason)
    }

    /** As the value of a binding the `recur` would no longer be the last thing its loop does. */
    fun testDeclinesAnExpressionThatJumpsOutOfItself() {
        val reason = "The 'recur' in this expression belongs to a loop or a function around it."

        assertDeclined("(defn f [] (loop [i 0] <selection>(if (< i 3) (recur (inc i)) i)</selection>))", reason)
        assertDeclined("(defn f [i] <selection>(recur (inc i))</selection>)", reason)
    }

    fun testExtractsAWholeLoop() {
        assertExtracted(
            "(defn f [] (g <selection>(loop [i 0] (recur (inc i)))</selection>))",
            "(defn f [] (let [x (loop [i 0] (recur (inc i)))] (g x)))",
        )
    }

    private fun assertDeclined(source: String, reason: String) = assertDeclinedInNs("(ns app.m)\n$source\n", reason)

    private fun assertDeclinedInNs(source: String, reason: String) {
        try {
            val extracted = extracted(source)
            fail("expected the refactoring to decline, got: $extracted")
        } catch (expected: CommonRefactoringUtil.RefactoringErrorHintException) {
            assertEquals(reason, expected.message)
        }
    }

    fun testUsesTheFormAtTheCaretWhenNothingIsSelected() {
        val extracted = extracted("(ns app\\m)\n(defn f [] (+ 1 (* 2<caret> 3)))\n")

        assertEquals("(ns app\\m)\n(defn f [] (let [x (* 2 3)] (+ 1 x)))\n", extracted)
    }
}
