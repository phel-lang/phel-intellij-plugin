package org.phellang.integration.refactoring

import com.intellij.refactoring.util.CommonRefactoringUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.refactoring.extract.PhelExtractFunctionHandler

class PhelExtractFunctionTest : PhelIntegrationTestCase() {

    private val handler = PhelExtractFunctionHandler()
    private var fileIndex = 0

    private fun extracted(source: String): String {
        myFixture.configureByText("ef${fileIndex++}.phel", source)
        handler.invoke(project, myFixture.editor, myFixture.file, null)

        return myFixture.editor.document.text
    }

    fun testTakesNoParametersWhenTheExpressionIsSelfContained() {
        val extracted = extracted("(ns app\\m)\n(defn f [] <selection>(* 2 3)</selection>)\n")

        assertEquals("(ns app\\m)\n(defn extracted []\n  (* 2 3))\n\n(defn f [] (extracted))\n", extracted)
    }

    fun testTakesAnEnclosingParameterAsAParameter() {
        val extracted = extracted("(ns app\\m)\n(defn f [n] <selection>(* n 2)</selection>)\n")

        assertEquals("(ns app\\m)\n(defn extracted [n]\n  (* n 2))\n\n(defn f [n] (extracted n))\n", extracted)
    }

    fun testTakesALetBindingFromOutsideTheSelection() {
        val extracted = extracted("(ns app\\m)\n(defn f [] (let [a 1] <selection>(+ a 2)</selection>))\n")

        assertEquals("(ns app\\m)\n(defn extracted [a]\n  (+ a 2))\n\n(defn f [] (let [a 1] (extracted a)))\n", extracted)
    }

    fun testTakesSeveralLocalsInTheOrderTheyAppear() {
        val extracted = extracted("(ns app\\m)\n(defn f [a b] <selection>(+ b a)</selection>)\n")

        assertEquals("(ns app\\m)\n(defn extracted [b a]\n  (+ b a))\n\n(defn f [a b] (extracted b a))\n", extracted)
    }

    fun testDoesNotTakeALetBoundInsideTheSelection() {
        val extracted = extracted("(ns app\\m)\n(defn f [] <selection>(let [a 1] (+ a 2))</selection>)\n")

        assertEquals(
            "(ns app\\m)\n(defn extracted []\n  (let [a 1] (+ a 2)))\n\n(defn f [] (extracted))\n",
            extracted,
        )
    }

    fun testDoesNotTakeTheParametersOfAnyArityInsideTheSelection() {
        val extracted = extracted("(ns app.m)\n(defn f [] <selection>(fn ([x] x) ([x y] (+ x y)))</selection>)\n")

        assertEquals("(ns app.m)\n(defn extracted []\n  (fn ([x] x) ([x y] (+ x y))))\n\n(defn f [] (extracted))\n", extracted)
    }

    /** The first `x` is the outer one, whatever the inner function calls its own parameter. */
    fun testTakesALocalWhoseNameIsBoundElsewhereInTheSelection() {
        val extracted = extracted("(ns app.m)\n(defn f [x] <selection>(+ x ((fn [x] x) 1))</selection>)\n")

        assertEquals("(ns app.m)\n(defn extracted [x]\n  (+ x ((fn [x] x) 1)))\n\n(defn f [x] (extracted x))\n", extracted)
    }

    fun testTakesALocalThatTheSelectionBindsAgainFromItsOwnValue() {
        val extracted = extracted("(ns app.m)\n(defn f [x] <selection>(let [x (+ x 1)] x)</selection>)\n")

        assertEquals("(ns app.m)\n(defn extracted [x]\n  (let [x (+ x 1)] x))\n\n(defn f [x] (extracted x))\n", extracted)
    }

    /** `(class. 1)` makes an object of the class that the local holds. */
    fun testTakesALocalThatHoldsAClass() {
        val extracted = extracted("(ns app.m)\n(defn f [class] <selection>(class. 1)</selection>)\n")

        assertEquals("(ns app.m)\n(defn extracted [class]\n  (class. 1))\n\n(defn f [class] (extracted class))\n", extracted)
    }

    fun testTakesALocalThatAKeywordBinds() {
        val extracted = extracted("(ns app.m)\n(defn f [m] (let [{:keys [:id]} m] <selection>(inc id)</selection>))\n")

        assertEquals("(ns app.m)\n(defn extracted [id]\n  (inc id))\n\n(defn f [m] (let [{:keys [:id]} m] (extracted id)))\n", extracted)
    }

    fun testTakesALocalThatOnlyAnotherArityBinds() {
        val extracted = extracted("(ns app.m)\n(defn f [x] <selection>(fn ([x] 1) ([y z] x))</selection>)\n")

        assertEquals("(ns app.m)\n(defn extracted [x]\n  (fn ([x] 1) ([y z] x)))\n\n(defn f [x] (extracted x))\n", extracted)
    }

    fun testReadsTheParametersAfterADiscardedVector() {
        val extracted = extracted("(ns app.m)\n(defn f [x] <selection>(fn #_[y] [x] x)</selection>)\n")

        assertEquals("(ns app.m)\n(defn extracted []\n  (fn #_[y] [x] x))\n\n(defn f [x] (extracted))\n", extracted)
    }

    /** But a free name used in that inner `let`'s initialiser still is: it comes from outside. */
    fun testStillTakesALocalUsedInsideAnInnerLetInitialiser() {
        val extracted = extracted("(ns app\\m)\n(defn f [n] <selection>(let [a (* n 2)] a)</selection>)\n")

        assertEquals(
            "(ns app\\m)\n(defn extracted [n]\n  (let [a (* n 2)] a))\n\n(defn f [n] (extracted n))\n",
            extracted,
        )
    }

    fun testDoesNotTakeStdlibNamesAsParameters() {
        val extracted = extracted("(ns app\\m)\n(defn f [xs] <selection>(map inc xs)</selection>)\n")

        assertEquals("(ns app\\m)\n(defn extracted [xs]\n  (map inc xs))\n\n(defn f [xs] (extracted xs))\n", extracted)
    }

    fun testDoesNotTakeATopLevelDefinitionAsAParameter() {
        val extracted = extracted("(ns app\\m)\n(defn helper [] 1)\n(defn f [] <selection>(+ (helper) 2)</selection>)\n")

        assertTrue("helper must not become a parameter: $extracted", extracted.contains("(defn extracted []"))
    }

    /** `^atom` names a type, not the `atom` binding outside the selection. */
    fun testDoesNotTakeATypeTagAsAParameter() {
        val extracted = extracted("(ns app\\m)\n(defn f [] (let [atom 1] <selection>(fn [^atom x] x)</selection>))\n")

        assertEquals(
            "(ns app\\m)\n(defn extracted []\n  (fn [^atom x] x))\n\n(defn f [] (let [atom 1] (extracted)))\n",
            extracted,
        )
    }

    fun testTakesAParameterOfAFunctionWithATaggedArgumentVector() {
        val extracted = extracted("(ns app\\m)\n(defn f ^vector [x] <selection>(conj [] x)</selection>)\n")

        assertEquals(
            "(ns app\\m)\n(defn extracted [x]\n  (conj [] x))\n\n(defn f ^vector [x] (extracted x))\n",
            extracted,
        )
    }

    fun testPlacesTheNewFunctionAboveItsOrigin() {
        val extracted = extracted("(ns app\\m)\n(defn first-fn [] 1)\n(defn f [n] <selection>(* n 2)</selection>)\n")

        val definitionAt = extracted.indexOf("(defn extracted")
        val originAt = extracted.indexOf("(defn f [n]")
        assertTrue("expected the new defn above f: $extracted", definitionAt in 1..<originAt)
        assertTrue("and below first-fn: $extracted", extracted.indexOf("(defn first-fn") < definitionAt)
    }

    fun testAvoidsANameTheFileAlreadyUses() {
        val extracted = extracted("(ns app\\m)\n(defn extracted [] 0)\n(defn f [n] <selection>(* n 2)</selection>)\n")

        assertTrue("expected a fresh name: $extracted", extracted.contains("(defn extracted2 [n]"))
    }

    fun testDeclinesABareSymbol() =
        assertDeclined("(defn f [n] (+ n <selection>n</selection>))", "Select an expression to extract into a function.")

    fun testDeclinesAWholeTopLevelForm() =
        assertDeclined("<selection>(defn f [] 1)</selection>", "This expression is already a top-level form.")

    fun testDeclinesAnExpressionThatUsesAnArgumentOfAShortFunction() =
        assertDeclined(
            "(defn f [xs] (map #(+ 1 <selection>(* % 2)</selection>) xs))",
            "This expression uses an argument of the #(...) around it.",
        )

    fun testExtractsACallOfTheRemainderFunction() {
        val extracted = extracted("(ns app.m)\n(defn f [n] (if (= 0 <selection>(% n 2)</selection>) 1 2))\n")

        assertEquals("(ns app.m)\n(defn extracted [n]\n  (% n 2))\n\n(defn f [n] (if (= 0 (extracted n)) 1 2))\n", extracted)
    }

    fun testDeclinesAStepOfAThreadingMacro() =
        assertDeclined(
            "(defn f [x y] (-> x <selection>(foo y)</selection>))",
            "The threading macro around this call adds an argument to it.",
        )

    fun testDeclinesAListThatIsNoCall() =
        assertDeclined(
            "(defn f [] (try (g) <selection>(catch Exception e 0)</selection>))",
            "This is a part of the form around it, not an expression.",
        )

    fun testExtractsAWholeShortFunction() {
        val extracted = extracted("(ns app.m)\n(defn f [xs] <selection>(map #(* % 2) xs)</selection>)\n")

        assertEquals("(ns app.m)\n(defn extracted [xs]\n  (map #(* % 2) xs))\n\n(defn f [xs] (extracted xs))\n", extracted)
    }

    fun testDeclinesAnExpressionThatJumpsOutOfItself() =
        assertDeclined(
            "(defn f [i] (if (< i 3) <selection>(recur (inc i))</selection> i))",
            "The 'recur' in this expression belongs to a loop or a function around it.",
        )

    fun testDeclinesAPartOfATemplate() =
        assertDeclined("(defmacro m [a] `(+ ~a <selection>(* 2 3)</selection>))", "Code in a quote or a template cannot be extracted.")

    private fun assertDeclined(source: String, reason: String) {
        try {
            val extracted = extracted("(ns app.m)\n$source\n")
            fail("expected the refactoring to decline, got: $extracted")
        } catch (expected: CommonRefactoringUtil.RefactoringErrorHintException) {
            assertEquals(reason, expected.message)
        }
    }
}
