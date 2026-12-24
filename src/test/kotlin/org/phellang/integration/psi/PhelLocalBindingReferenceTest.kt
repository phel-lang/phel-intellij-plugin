package org.phellang.integration.psi

import com.intellij.psi.PsiManager
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

/**
 * Ground-truth checks that go-to-declaration on a symbol bound by a let-like form
 * resolves to its binding. Covers `when-let`, whose bindings previously failed to
 * resolve because the resolver's binding-form list omitted it.
 */
class PhelLocalBindingReferenceTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    fun testWhenLetBindingResolves() {
        assertResolvesToBinding(
            body = "(when-let [foo 1]\n    (println foo))",
            usageMarker = "println foo",
            bindingMarker = "[foo",
        )
    }

    fun testIfLetBindingResolves() {
        assertResolvesToBinding(
            body = "(if-let [bar 1]\n    (println bar)\n    nil)",
            usageMarker = "println bar",
            bindingMarker = "[bar",
        )
    }

    fun testLetBindingResolves() {
        assertResolvesToBinding(
            body = "(let [baz 1]\n    (println baz))",
            usageMarker = "println baz",
            bindingMarker = "[baz",
        )
    }

    fun testLoopBindingResolves() {
        assertResolvesToBinding(
            body = "(loop [qux 1]\n    (println qux))",
            usageMarker = "println qux",
            bindingMarker = "[qux",
        )
    }

    private fun assertResolvesToBinding(body: String, usageMarker: String, bindingMarker: String, last: Boolean = false) {
        // Unique path per class: the shared test project does not reliably clean files
        // between classes, so a shared path (src/main.phel) lets stale content leak in.
        val file = myFixture.addFileToProject("src/local_binding_test${fileIndex++}.phel", "(ns app\\main)\n(defn f []\n  $body)\n")
        val phelFile = PsiManager.getInstance(project).findFile(file.virtualFile) as PhelFile
        val text = phelFile.text

        // Resolve at the symbol used in the body (the word after the last space in the marker,
        // e.g. the `foo` in `(println foo)`), or after a parenthesis when it is called.
        val resolveOffset = text.indexOf(usageMarker) + usageMarker.indexOfLast { it in " (" } + 1
        val resolved = phelFile.findReferenceAt(resolveOffset)?.resolve()

        assertTrue("usage should resolve to a symbol", resolved is PhelSymbol)
        val bindingOffset = (if (last) text.lastIndexOf(bindingMarker) else text.indexOf(bindingMarker)) + 1 // skip the character in front
        assertEquals(
            "usage should resolve to the binding occurrence, not itself",
            bindingOffset,
            (resolved as PhelSymbol).textOffset,
        )
    }

    fun testTheNameOfAnAnonymousFunctionResolves() {
        assertResolvesToBinding("(fn self [n] (self (dec n)))", usageMarker = "] (self", bindingMarker = " self")
    }

    fun testALetfnFunctionAndItsParameterResolve() {
        val body = "(letfn [(even [n] (odd (dec n))) (odd [m] (even m))]\n    (println odd))"

        assertResolvesToBinding(body, usageMarker = "println odd", bindingMarker = "(odd [")
        assertResolvesToBinding(body, usageMarker = "(even m", bindingMarker = "[m")
        assertResolvesToBinding(body, usageMarker = "] (odd", bindingMarker = "(odd [")
    }

    fun testANameWrittenWithoutAVectorResolves() {
        assertResolvesToBinding("(as-> 1 value\n    (inc value))", usageMarker = "inc value", bindingMarker = " value")
        assertResolvesToBinding("(-> 1 (as-> value\n    (inc value)))", usageMarker = "inc value", bindingMarker = " value")
        assertResolvesToBinding("(->> (dec 5) (as-> 1 value\n    (inc value)))", usageMarker = "inc value", bindingMarker = " value")
        assertResolvesToBinding(
            "(try (run) (catch Exception error\n    (println error)))",
            usageMarker = "println error",
            bindingMarker = " error",
        )
    }

    fun testAParameterOfAMethodResolves() {
        assertResolvesToBinding("(defmethod area :sq [shape] (:w shape))", usageMarker = ":w shape", bindingMarker = "[shape")
        assertResolvesToBinding(
            "(reify Countable (count [this] (size this)))",
            usageMarker = "size this",
            bindingMarker = "[this",
        )
    }

    /** The innermost one counts, whether a `let` or a function binds it. */
    fun testAnInnerBindingHidesAnOuterOne() {
        assertResolvesToBinding("(fn [x] (let [x 1] (println x)))", usageMarker = "println x", bindingMarker = "[x", last = true)
        assertResolvesToBinding("(let [y 1] (fn [y] (println y)))", usageMarker = "println y", bindingMarker = "[y", last = true)
        assertResolvesToBinding("(fn z [z] (println z))", usageMarker = "println z", bindingMarker = "[z")
    }
}
