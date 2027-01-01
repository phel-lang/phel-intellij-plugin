package org.phellang.integration.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.infrastructure.PhelLanguage

class PhelAcceptedLanguageTest : PhelIntegrationTestCase() {

    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(*registeredInspections.map { it.instantiateTool() as LocalInspectionTool }.toTypedArray())
    }

    private fun assertClean(vararg bodies: String, ns: String = "(ns app.main)") {
        for (body in bodies) {
            val source = "$ns\n$body\n"
            myFixture.configureByText("accepted.phel", source)
            val syntaxErrors = PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java).map { it.errorDescription }
            assertEquals(source, emptyList<String>(), syntaxErrors)

            val reports = myFixture.doHighlighting(HighlightSeverity.WEAK_WARNING).map { "${it.text}: ${it.description}" }
            assertEquals(source, emptyList<String>(), reports)
        }
    }

    fun testLiterals() {
        assertClean(
            "(println 1_000 0xFF 0b1010 0777 1/2 1N 2.5M .5 #_#_ 1 2 ##Inf \\a \\u0041 #\"a.b\" #{1} ^:x [1])",
            "(println #:foo{:a 1} ::b :a/b '#:foo{x 1})",
        )
        assertClean("(println 1)", ns = "#!/usr/bin/env phel\n(ns app.main)")
    }

    fun testDestructuring() {
        assertClean(
            "(let [{:keys [:a :my/b]} {:a 1 :my/b 2}] (println a b))",
            "(let [{:keys [foo/a] :as m} #:foo{:a 1} #:foo{:keys [b]} {:foo/b 2}] (println a b m))",
            "(let [{::keys [z]} {::z 1}] (println z))",
            "(defn f [{:keys [:a] :strs [s] :syms [y]}] (println a s y))",
        )
    }

    fun testBindingForms() {
        assertClean(
            "(println (for [x :range [0 3] :let [y (* x 2)] :when (even? y)] y))",
            "(println (for [x :in [1 2 3] :reduce [acc 0]] (+ acc x)))",
            "(dofor [[k v] :pairs {:a 1}] (println k v))",
            "(foreach [k v {:a 1}] (println k v))",
            "(dotimes [i 3] (println i))",
            "(with-open [f (php/fopen \"php://memory\" \"r\")] (println f))",
            "(def g 1)\n(with-redefs [g 2] (println g))",
            "(def ^:dynamic *z* 1)\n(binding [*z* 2] (println *z*))",
            "(println (for [{:keys [a]} :in [{:a 1}] :let [b (inc a)]] [a b]))",
            "(println (loop [[x & xs] [1 2] n 0] (if x (recur xs (inc n)) n)))",
            "(println (if-let [{:keys [a]} {:a 1}] a 0) (when-first [x [1]] x) (when-some [x 1] x))",
            "(def xs (map #(let [y (inc %)] y) [1 2]))",
        )
    }

    fun testLocalsNamedWithoutAVector() {
        assertClean(
            "(let [f (fn self [n] (if (zero? n) :done (self (dec n))))] (println (f 3)))",
            "(println (letfn [(ev? [n] (if (= n 0) true (od? (dec n)))) (od? [n] (if (= n 0) false (ev? (dec n))))] (ev? 4)))",
            "(println (letfn [(tw [x] (* 2 x)) (th ([x] (th x 3)) ([x k] (* k (tw x))))] (th 1)))",
            "(println (as-> 1 x (+ x 1) (* x 2)) (-> 1 (as-> y (+ y 1))))",
            "(println (try (/ 1 0) (catch DivisionByZeroError e (let [m (.getMessage e)] m)) (finally (print \"\"))))",
        )
    }

    fun testFunctionsWithoutADefn() {
        assertClean(
            "(defmulti area :kind)\n(defmethod area :sq [s] (* (:w s) (:w s)))\n(defmethod area :default [_] 0)",
            "(defmulti ar :k)\n(defmethod ar :x ([m] (ar m 1)) ([_ n] n))",
            "(defprotocol Q (q [this k]))\n(extend-type :string Q (q [this k] (str this k)))\n" +
                    "(extend-protocol Q :int (q [this k] (+ this k)) :keyword (q [this k] (str this k)))",
            "(def r (reify Countable (count [_] (let [n 3] n))))",
            "(definterface Described (describe [this]))\n" +
                    "(defenum Suit :hearts :spades Described (describe [this] (let [n (.-name this)] n)) :php (label [this] (.-name this)))\n" +
                    "(println (describe Suit/hearts))",
        )
        assertClean("(deftrace f [x y] (+ x y))\n(println (f 1 2))", ns = "(ns app.main\n  (:require phel.trace :refer [deftrace]))")
        assertClean("(println (match [1 2] [a b] (+ a b) [_ _] 0))", ns = "(ns app.main\n  (:require phel.match :refer [match]))")
    }

    /** `is` picks the assertion by the first name in its form, so a file does not refer that name. */
    fun testAssertions() {
        val custom = "(defmethod phel.test/assert-expr 'close? [message form] `(println ~message ~(second form)))"
        myFixture.addFileToProject("src/app/assertions.phel", "(ns app.assertions)\n$custom\n")

        assertClean(
            "(deftest adds (are [x y] (= x y) 1 1 2 2))",
            "(deftest fails (is (thrown? RuntimeException (throw (RuntimeException. \"a\"))) \"why\"))",
            "(deftest fails (is (thrown-with-msg? RuntimeException #\"a\" (throw (RuntimeException. \"a\")))))",
            "(deftest prints (is (output? \"hi\" (print \"hi\"))))",
            "(deftest fails (are [e] (thrown? e (throw (RuntimeException. \"a\"))) RuntimeException Exception))",
            "(deftest fails (let [f #(is (thrown? RuntimeException (throw (RuntimeException. (str %)))))] (f 1)))",
            "(deftest nears (is (close? 1)))",
            ns = "(ns app.main\n  (:require phel.test :refer [are deftest is]))",
        )
    }

    fun testWhatIsNotRun() {
        assertClean(
            "(println #?(:clj (java.util/foo bar) :phel 1) [#?@(:clj [baz] :phel [1 2])])",
            "(println (quote (a b)) '(c d) `(e ~(+ 1 2) f#))",
            "(comment (foo bar))\n#_(undefined x)",
            "(println __DIR__ __FILE__ *ns* *file*)",
        )

        for (form in listOf(
            "(inc 1 2)", "(let [y 1] 2)", "(let [x 1] (let [x 2] x))", "(defn g [x] 1)", "(php/-> d (format \"Y\"))", "(map |(inc \$) [1])",
            "(defn f [{:name n}] n)", "(to-php-array [1])", "(println app\\other)", "(recur 1)", "(nope/f)",
        )) {
            assertClean("#_$form", "(println #?(:clj $form :phel 1))", "(println '$form)")
        }

        assertClean("(println (s/blank? \"\"))", ns = "(ns app.main\n  (:require #?(:clj [no.such :as s]) [phel.string :as s]))")
    }

    fun testConditionsAndTags() {
        assertClean(
            "(defn f [x] {:pre [(pos? x)] :post [(> % 0)]} x)",
            "(defn ^int f [^int x ^{:tag int} y ^?string z ^int|null w & ys] [x y z w ys])",
            "(defn f [^{:tag (int float string)} x ^{:tag (int [Countable Stringable])} y] [x y])",
            "(defn f [^{:tag (long int)} x ^{:tag [long Countable]} y] [x y])",
            "(defn f ^{:tag (int string)} [x] x)",
            "(defstruct boxed [^{:tag (int string)} value])",
            "(println (condp some [1 2] #{3} :>> inc #{2} :>> dec :none) (case 3 (1 2) :low 3 :mid :hi))",
        )
    }

    fun testWhatATypeDefines() {
        assertClean(
            "(defrecord P [x y])\n(println (:x (->P 1 2)) (:y (map->P {:x 1 :y 2})) (P? (->P 1 2)))",
            "(defstruct point [x y])\n(println (point? (point 1 2)))",
            "(defstruct bag [size] Countable (count [_] size))\n(println (count (bag 2)))",
            "(defstruct* pair [x y])\n(defstruct* sack [size] Countable (count [_] size))",
            "(defprotocol Q (area [this]) (scale [this k]))\n(deftype S [w] Q (area [_] w) (scale [this k] (* k (area this))))\n" +
                    "(println (scale (->S 2) 3) (S? (->S 1)))",
            "(println (reify Countable (count [_] 3)))",
            "(println (reify \\IteratorAggregate (getIterator [_] (new \\ArrayIterator (php/array 1 2)))))",
            "(defprotocol Shape (area [this]))\n(extend-type :string Shape (area [_] 1))\n(println (area \"a\"))",
            "(definterface Limits (^int within? [this ^string n ^{:tag (int nil)} m] \"doc\") :php/const (^{:tag int} MAX 100) (DEFAULT nil))",
            "(definterface* Raw (raw [this ^int n]) (^{:tag (int string)} label [this]))",
            "(defprotocol Speaks \"doc\" (say [this] [this loudly] \"doc\") (tell [this {:keys [who]}]))",
        )
    }

    fun testNamesThatNeedNoRequire() {
        assertClean("(println (phel.string/join \",\" [1]) (clojure.set/union #{1} #{2}) (clojure.core/inc 1))")
        assertClean("(defn g [] 1)\n(println (app.main/g) (quote nope/x) '[a.b/c])")
        assertClean("(println clojure.lang.Keyword)")
    }

    fun testNamespaceClauses() {
        assertClean("(println ::s/a)", ns = "(ns app.main\n  (:require [phel.string :as s]))")
        assertClean("(t/deftest adds (t/is (= 1 1)) (t/are [x y] (= x y) 1 1 2 2))", ns = "(ns app.main\n  (:require [phel.test :as t]))")
        assertClean("(println (join \",\" [1]))", ns = "(ns app.main\n  \"What it is for.\"\n  {:author \"x\"}\n  (:require phel.string :refer [join]))")
        assertClean("(println (K/create \"a\") (date. \"now\"))", ns = "(ns app.main\n  (:use Phel.Lang.Keyword :as K DateTime :as date))")
        assertClean("(defn map [x] x)\n(println (map 1))", ns = "(ns app.main\n  (:refer-clojure :exclude [map]))")
    }

    fun testAMacroOfAnotherFile() {
        myFixture.addFileToProject("src/app/db.phel", "(ns app.db)\n(defmacro with-conn [binding & body] `(let ~binding ~@body))\n")

        assertClean("(println (db/with-conn [conn 1] (inc conn)))", ns = "(ns app.main\n  (:require app.db :as db))")
    }

    fun testMacros() {
        assertClean(
            "(defmacro m [x] (if (get &env 'y) x (count &form)))",
            "(defmacro unless [test & body] `(if ~test nil (do ~@body)))",
            "(defmacro with-one [name & body] `(let [~name 1] ~@body))",
        )
    }

    fun testDefinitionsWithEverythingTheyTake() {
        assertClean(
            "(defn f \"doc\" {:a 1} [x] {:pre [(pos? x)]} x)\n(println (f 1))",
            "(defn f ([x] x) ([_ y] y) {:added \"1.0\"})\n(println (f 1) (f 1 2))",
            "(defmulti m \"doc\" {:a 1} :k :default :none :hierarchy (atom (make-hierarchy)))\n(defmethod m :none [_] 0)",
            "(defprotocol P \"doc\" :extend-via-metadata true (m [this] \"doc m\"))\n(defprotocol Marker)",
        )
    }

    fun testNamespacedKeys() {
        assertClean(
            "(println (let [{:foo/keys [a]} {:foo/a 1}] a) (let [{:keys [foo/b :c]} {:foo/b 1 :c 2}] [b c]))",
            "(println (let [#:foo{:keys [a]} {:foo/a 1}] a) #:app.user{:a 1 :_/b 2 :other/c 3})",
            "(println (let [{:syms [a] :strs [b]} {'a 1 \"b\" 2}] [a b]) (let [{:foo/syms [a]} {'foo/a 1}] a))",
        )
    }

    /** **Settings > Editor > Code Style > Phel**. */
    fun testThePreviewOfTheCodeStyle() {
        val page = LanguageCodeStyleSettingsProvider.forLanguage(PhelLanguage)!!

        assertClean(page.getCodeSample(LanguageCodeStyleSettingsProvider.SettingsType.BLANK_LINES_SETTINGS)!!, ns = "")
    }

    fun testCommentsRightAfterAForm() {
        assertClean("(def a;comment\n  1)\n(println a;x\n)")
    }

    fun testWhatPhel11Added() {
        assertClean(
            "(println (for [x [1 2] [k v] {:a x} :when v] [x k]))",
            "(dofor [x [1 2]] (println x))",
            "(println (map meta [[1]]))\n(println (filter (partial instance? \\DateTime) [1]))",
            "(println (reduce php/* [1 2 3]))\n(println (map php/! [true]))\n(println (apply php/* [2 3]))",
            "(println (doall 1 [1 2]))\n(dorun 10 [1 2])",
            "(defrecord Point [x y] \\Stringable (__toString [this] (str x \",\" y)))\n(println (->Point 1 2))",
        )
    }
}
