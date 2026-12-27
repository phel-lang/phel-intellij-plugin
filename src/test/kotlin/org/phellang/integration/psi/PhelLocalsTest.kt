package org.phellang.integration.psi

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelLocal
import org.phellang.language.psi.analysis.PhelLocal.Kind
import org.phellang.language.psi.analysis.PhelLocals

/** In the sources, `<caret>` marks the name to look up, and `<at>` the place that has to introduce it. */
class PhelLocalsTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun load(source: String): PsiFile = myFixture.configureByText("locals${fileIndex++}.phel", source)

    private fun localAt(file: PsiFile, offset: Int): PhelLocal? =
        PhelLocals.of(PsiTreeUtil.findElementOfClassAtOffset(file, offset, PhelSymbol::class.java, false)!!)

    private fun assertMeans(kind: Kind, marked: String) {
        val file = load(marked.replace(AT, ""))
        val local = localAt(file, myFixture.caretOffset)

        assertNotNull("`<caret>` means no local in $marked", local)
        assertEquals(marked, marked.replace("<caret>", "").indexOf(AT), local!!.binder.textRange.startOffset)
        assertEquals(marked, kind, local.kind)
    }

    private fun assertMeansNoLocal(marked: String) {
        val file = load(marked)

        assertNull(marked, localAt(file, myFixture.caretOffset)?.binder?.textRange)
    }

    fun testANameOfALet() {
        assertMeans(Kind.LET_BINDING, "(let [<at><caret>x 1] x)")
        assertMeans(Kind.LET_BINDING, "(let [<at>x 1] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [x 1 <at>x 2] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [<at>x 1 x (inc <caret>x)] x)")
        assertMeans(Kind.LET_BINDING, "(when-let [<at>x 1] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(loop [<at>x 1] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [[<at>x y] z] #{<caret>x})")
        assertMeans(Kind.LET_BINDING, "(def f #(let [<at>x 1] (g <caret>x)))")
        assertMeansNoLocal("(let [x (inc <caret>x)] x)")
        assertMeansNoLocal("(do (let [x 1] x) <caret>x)")
    }

    fun testANameOfAPattern() {
        assertMeans(Kind.LET_BINDING, "(let [[y <at>x & z] xs] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [[y & <at>x] xs] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [[y <at><caret>x] xs] y)")
        assertMeans(Kind.LET_BINDING, "(let [{<at>x :x} m] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [{y :y :as <at>x} m] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [{:keys [<at>x] :or {x 80}} m] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [{{:keys [<at>x]} :y} m] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [{[y <at>x] :z} m] <caret>x)")
        assertMeans(Kind.PARAMETER, "(fn [{<at>x :x}] <caret>x)")
        assertMeans(Kind.PARAMETER, "(defn f [{:strs [<at>x]}] <caret>x)")
    }

    /** Phel still takes the key in front of the name, and reads `{y x}`, where each side could be the name, that way. */
    fun testANameBehindItsKey() {
        assertMeans(Kind.LET_BINDING, "(let [{:y <at>x} m] <caret>x)")
        assertMeans(Kind.LET_BINDING, "(let [{y <at>x} m] <caret>x)")
    }

    fun testAValueThatIsAKeyword() {
        assertMeans(Kind.LET_BINDING, "(let [<at>mode :keys label (name <caret>mode)] label)")
        assertMeans(Kind.LET_BINDING, "(for [x :in xs :let [<at>m :in n <caret>m]] n)")
    }

    fun testTheElseOfAnIfLetDoesNotKnowTheName() {
        for (form in listOf("if-let", "if-some")) {
            assertMeans(Kind.LET_BINDING, "($form [<at>x 1] <caret>x x)")
            assertMeansNoLocal("($form [x 1] x <caret>x)")
            assertMeansNoLocal("($form [x 1] x #_y <caret>x)")
            assertMeans(Kind.PARAMETER, "(fn [<at>x] ($form [x 1] x <caret>x))")
        }
    }

    fun testANameOfALoop() {
        assertMeans(Kind.LET_BINDING, "(for [<at>x :in xs :let [y <caret>x]] y)")
        assertMeans(Kind.LET_BINDING, "(for [x :in xs :let [<at>y 1] :when <caret>y] x)")
        assertMeans(Kind.LET_BINDING, "(for [<at>x :in xs y :in <caret>x] y)")
        assertMeans(Kind.LET_BINDING, "(foreach [<at>k v xs] <caret>k)")
        assertMeans(Kind.LET_BINDING, "(for [x :in xs :reduce [<at>acc 0]] <caret>acc)")
        assertMeansNoLocal("(for [x :in <caret>x] x)")
        assertMeansNoLocal("(foreach [k v <caret>k] v)")
        assertMeansNoLocal("(for [x :in xs :reduce [acc <caret>x]] acc)")
        assertMeans(Kind.PARAMETER, "(fn [<at>x xs] (for [x :in xs :reduce [acc <caret>x]] acc))")
    }

    fun testANameThatABindingFormOnlyRebindsIsNoLocal() {
        assertMeansNoLocal("(binding [<caret>*out* 1] *out*)")
        assertMeansNoLocal("(with-redefs [f 1] <caret>f)")
    }

    fun testAParameter() {
        assertMeans(Kind.PARAMETER, "(defn f \"doc\" {:a 1} [<at>x & more] <caret>x)")
        assertMeans(Kind.PARAMETER, "(defn f \"doc\" {:see-also [\"a\"]} [<at>x] <caret>x)")
        assertMeans(Kind.PARAMETER, "(defn f #_[y] [<at>x] <caret>x)")
        assertMeans(Kind.PARAMETER, "(defn f [x & <at>more] <caret>more)")
        assertMeans(Kind.PARAMETER, "(defmacro- m [<at>x] <caret>x)")
        assertMeans(Kind.PARAMETER, "(reify Countable (count [<at>this] (size <caret>this)))")
        assertMeans(Kind.PARAMETER, "(defn f [<at>x {:keys [y] :or {y <caret>x}}] y)")
        assertMeans(Kind.PARAMETER, "(defmethod area :square [<at>s] <caret>s)")
        assertMeans(Kind.PARAMETER, "(are [<at>x y] (= <caret>x y) 1 1)")
        assertMeans(Kind.PARAMETER, "#?(:phel (defn f [<at>x] <caret>x))")
        assertMeansNoLocal("(defn f [x] x)\n(defn g [] <caret>x)")
        assertMeansNoLocal("(defn <caret>f [f] f)")
        assertMeansNoLocal("(defn f [] (g [<caret>x]))")
        assertMeansNoLocal("(defn f [y] [<caret>x])")
    }

    fun testAParameterIsKnownToItsOwnArityOnly() {
        assertMeans(Kind.PARAMETER, "(defn f ([<at>x] <caret>x) ([x y] y))")
        assertMeans(Kind.PARAMETER, "(defn f ([x] x) ([<at>x y] <caret>x))")
        assertMeansNoLocal("(defn f ([x] x) ([y] <caret>x))")
    }

    fun testALocalFunction() {
        assertMeans(Kind.FUNCTION, "(fn <at>self [x] (<caret>self x))")
        assertMeans(Kind.FUNCTION, "(letfn [(even [n] (<caret>odd n)) (<at>odd [n] (even n))] (even 1))")
        assertMeans(Kind.FUNCTION, "(letfn [(<at>even [n] n)] (<caret>even 1))")
        assertMeans(Kind.PARAMETER, "(letfn [(even [n] n) (odd [<at>m] (even <caret>m))] (odd 1))")
        assertMeans(Kind.PARAMETER, "(fn x [<at>x] <caret>x)")
    }

    fun testAFunctionThatIsTheBodyOfAShortOne() {
        assertMeans(Kind.PARAMETER, "#(fn [<at>x] (+ <caret>x %))")
        assertMeans(Kind.FUNCTION, "#(fn <at>self [x] (<caret>self x))")
    }

    fun testANameWithoutAVector() {
        assertMeans(Kind.NAME, "(as-> 1 <at>x (inc <caret>x))")
        assertMeans(Kind.NAME, "(-> 1 (as-> <at>x (inc <caret>x)))")
        assertMeans(Kind.NAME, "(->> (dec 5) (as-> 1 <at>x (inc <caret>x)))")
        assertMeans(Kind.NAME, "(try 1 (catch Exception <at>e (throw <caret>e)))")
        assertMeans(Kind.NAME, "(do (try 1 (catch Exception e e)) (try 2 (catch Exception <at>e <caret>e)))")
        assertMeansNoLocal("(as-> <caret>x x (inc x))")
    }

    fun testAFieldIsKnownToTheMethodsOfItsType() {
        for (form in listOf("defstruct", "defrecord", "deftype")) {
            assertMeans(Kind.FIELD, "($form square [<at>side] Shape (area [this] (* side <caret>side)))")
            assertMeans(Kind.FIELD, "($form square [<at><caret>side] Shape (area [this] side))")
            assertMeans(Kind.PARAMETER, "($form square [side] Shape (area [this <at>side] <caret>side))")
            assertMeansNoLocal("($form square [side])\n(defn area [this] <caret>side)")
        }
    }

    fun testTheNameOfAMethodReadsNothing() {
        assertMeansNoLocal("(fn [area] (reify Shape (<caret>area [this] 1)))")
        assertMeans(Kind.PARAMETER, "(fn [<at>area] (reify Shape (area [this] <caret>area)))")
    }

    fun testANameBoundByAKeyword() {
        assertMeans(Kind.LET_BINDING, "(let [id 1 {:keys [<at>:id]} m] <caret>id)")
        assertMeans(Kind.LET_BINDING, "(let [{:keys [<at>:user/id]} m] <caret>id)")
        assertMeans(Kind.LET_BINDING, "(let [{:keys [<at>user/id]} m] <caret>id)")
        assertMeansNoLocal("(let [{:keys [:user/id/x]} m] <caret>x)")
    }

    fun testANameThatIsDefinedReadsNothing() {
        assertMeansNoLocal("(let [x 1] (def <caret>x 2))")
        assertMeans(Kind.LET_BINDING, "(let [<at>x 1] (def x <caret>x))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>x] `(def ~<caret>x 1))")
    }

    /** In a template, the `~x` in the place of a new name is the value of `x`. */
    fun testAnUnquotedNameIsRead() {
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>x] `(fn [~<caret>x] ~x))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>x] `(fn [~x] ~<caret>x))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>x] `(let [[~x] 1] ~<caret>x))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>x] `(let [{:keys [~x] :as ~x} 1] ~<caret>x))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>xs] `(fn [~@<caret>xs] (g ~@xs)))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>f] `(fn ~<caret>f [x] x))")
        assertMeans(Kind.PARAMETER, "(defmacro m [f] `(fn ~f [<at>x] <caret>x))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>f] `(letfn [(~<caret>f [x] x)] (~f 1)))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>f] `(letfn [~(<caret>f 1)] (g)))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>f] `(reify P ~(<caret>f 1)))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>f] `(defrecord R [x] P ~(<caret>f 1)))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>x] `(as-> 1 ~x (inc ~<caret>x)))")
        assertMeans(Kind.PARAMETER, "(defmacro m [<at>e] `(try 1 (catch Exception ~e (throw ~<caret>e))))")
    }

    fun testDataReadsNothing() {
        assertMeansNoLocal("(fn [x] '<caret>x)")
        assertMeansNoLocal("(fn [x] '(a (b <caret>x)))")
        assertMeansNoLocal("(fn [x] (quote (a <caret>x)))")
        assertMeansNoLocal("(fn [x y] (case y (a <caret>x) 1 :default))")
        assertMeansNoLocal("'(let [x 1] <caret>x)")
        assertMeans(Kind.PARAMETER, "(fn [<at>x y] (case y (a x) <caret>x :default))")

        // `->` and `->>` add the value that the `case` compares, or its default.
        assertMeansNoLocal("(fn [x y] (-> y (case <caret>x 1 0)))")
        assertMeans(Kind.PARAMETER, "(fn [<at>x y] (-> y (case 1 <caret>x 0)))")
        assertMeans(Kind.PARAMETER, "(fn [<at>x y] (-> y #?(:phel (case 1 <caret>x 0))))")
        assertMeans(Kind.PARAMETER, "(fn [<at>x y] (-> y (case 1 0 <caret>x)))")
        assertMeansNoLocal("(fn [x y] (->> 0 (case y 1 2 <caret>x 3)))")
        assertMeans(Kind.PARAMETER, "(fn [<at>x y] (->> 0 (case y 1 <caret>x 2 3)))")
        assertMeans(Kind.PARAMETER, "(fn [<at>x] '(a ~<caret>x))")
        assertMeans(Kind.PARAMETER, "(fn [<at>x] `(a <caret>x))")
    }

    fun testATypeTagReadsNothing() {
        assertMeansNoLocal("(fn [map] (let [^<caret>map x 1] x))")
        assertMeansNoLocal("(fn [map] (let [^{:tag <caret>map} x 1] x))")
    }

    private fun assertBinderAfter(source: String, old: String, new: String, expected: String?) {
        val file = load(source)
        val document = myFixture.getDocument(file)
        assertNotNull(source, localAt(file, source.lastIndexOf("x")))

        val at = source.indexOf(old)
        WriteCommandAction.runWriteCommandAction(project) { document.replaceString(at, at + old.length, new) }
        PsiDocumentManager.getInstance(project).commitAllDocuments()

        val text = document.text
        val binder = localAt(file, text.lastIndexOf("x"))?.binder
        assertEquals("$source with $new for $old", expected, binder?.let { text.substring(it.textRange.startOffset) })
    }

    fun testAnEditIsSeen() {
        assertBinderAfter("(defn f [x] (g x))", "[x]", "[y]", expected = null)
        assertBinderAfter("(defn f [x] (g x))", "(g", "(let [x 1]", expected = "x 1] x))")
        assertBinderAfter("(defn f [x] (let [x 1] x))", "[x 1]", "[z 1]", expected = "x] (let [z 1] x))")
        assertBinderAfter("(defn f [x] (g x))", "(g x)", "'(g x)", expected = null)
        assertBinderAfter("(defn f [x] (g x))", "[x]", "[x])(h", expected = null)
        assertBinderAfter("#?(:phel (defn f [x] x))", "[x]", "[y]", expected = null)
    }

    fun testAnEditKeepsTheLocalsOfTheOtherFunctions() {
        val file = load("(defn f [x] x)\n(defn g [y] y)\n")
        val before = localAt(file, file.text.lastIndexOf("y"))

        WriteCommandAction.runWriteCommandAction(project) { myFixture.getDocument(file).insertString(0, "(def z 1)\n") }
        PsiDocumentManager.getInstance(project).commitAllDocuments()

        assertSame(before, localAt(file, file.text.lastIndexOf("y")))
    }

    private companion object {
        const val AT = "<at>"
    }
}
