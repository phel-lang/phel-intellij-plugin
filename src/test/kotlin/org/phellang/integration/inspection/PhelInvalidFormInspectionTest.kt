package org.phellang.integration.inspection

import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.inspection.PhelInvalidFormInspection
import org.phellang.integration.PhelIntegrationTestCase

class PhelInvalidFormInspectionTest : PhelIntegrationTestCase() {

    private fun errors(source: String): List<String> {
        myFixture.enableInspections(PhelInvalidFormInspection::class.java)
        myFixture.configureByText("forms.phel", "(ns app.m)\n$source\n")

        return myFixture.doHighlighting(HighlightSeverity.ERROR).map { "${it.text}: ${it.description}" }
    }

    private fun assertAccepted(vararg sources: String) {
        for (source in sources) assertEquals(source, emptyList<String>(), errors(source))
    }

    private fun assertReported(expected: String, vararg sources: String) {
        for (source in sources) assertEquals(source, listOf(expected), errors(source))
    }

    fun testARecurInALoopOfItsOwnIsReported() {
        for (loop in listOf("doseq [x xs]", "dotimes [x 3]", "dofor [x :in xs]", "for [x :in xs]", "foreach [x xs]")) {
            val head = loop.substringBefore(" ")
            assertReported(
                "recur: [PHEL010] Cannot use 'recur' here: '$head' runs its body in a block of its own",
                "(defn f [xs] ($loop (when x (recur nil))))",
                "(defn f [xs] (loop [i 0] ($loop (recur 1))))",
            )
        }
        assertReported(
            "recur: [PHEL010] Cannot use 'recur' here: 'try' runs its body in a block of its own",
            "(defn f [x] (try (recur 1) (catch \\Exception e nil)))",
        )
        assertReported(
            "recur: [PHEL010] Cannot use 'recur' here: 'catch' runs its body in a block of its own",
            "(defn f [x] (try 1 (catch \\Exception e (recur 1))))",
        )
    }

    fun testARecurThatIsNotTheLastThingIsReported() {
        assertReported(
            "recur: [PHEL010] Cannot use 'recur' here: it is not the last thing its loop or function does",
            "(defn f [x] (recur x) 1)",
            "(defn f [x] (do (recur x) 1))",
            "(defn f [x] (when x (recur x) 1))",
            "(defn f [x] (if (recur x) 1 2))",
            "(defn f [x] (or (recur x) 1))",
            "(defn f [x] (let [y (recur 1)] y))",
            "(defn f [x] (case (recur x) 1 2))",
            "(defn f [x] [(recur x)])",
            "(defn f [x] {:a (recur x)})",
            "(defn f [x] #{(recur x)})",
            "(defn f [x] #?(:phel (recur x)) 1)",
        )
        assertReported("recur: [PHEL010] Cannot use 'recur' here: no loop or function is around it", "(recur 1)")
    }

    fun testARecurInTailPositionIsNotReported() {
        assertAccepted(
            "(defn f [x] (and x (recur 1)))",
            "(defn f [x] (cond x (recur 1) :else (case x 1 (recur 2) (recur 3))))",
            "(defn f [x] (condp = x 1 (recur 2) 3))",
            "(defn f [x] (when-let [y x] (recur y)))",
            "(defn f [x] (if-some [y x] 1 (recur 1)))",
            "(defn f [xs] (foreach [x xs] (loop [i 0] (when (< i 2) (recur (inc i))))))",
            "(defn f [x] (letfn [(g [y] y)] (recur (g x))))",
            "(def f #(if %1 1 (recur 2)))",
            "(defn f [x] (-> x (recur)))",
            "(defn f [x] (some-macro (recur x)))",
            "(def a '(recur 1))",
            "(defn f [x] #?(:phel (if x (recur 1) 2) :clj 1))",
            "(defn f [x] (do #?@(:phel [1 (recur 1)])))",
        )
    }

    fun testTheNumberOfRecurArgumentsIsChecked() {
        assertReported(
            "recur: [PHEL010] Wrong number of args (1) passed to 'recur'. Expected: 2.",
            "(defn f [x y] (if x (recur 1) 2))",
            "(loop [x 1 y 2] (if x 1 (recur 1)))",
            "(defn f ([x] (recur x)) ([x y] (recur x)))",
            "(defn f [x] (letfn [(g [y z] (if y 1 (recur 1)))] (g 1 2)))",
            "(extend-type :string P (m [this n] (if (zero? n) :ok (recur (dec n)))))",
        )
        assertAccepted(
            "(defn f [x & ys] (if x 1 (recur 1 [2])))",
            "(fn self [x] (recur x))",
            "(defn f [x #?@(:phel [y z])] (recur 1 2 3))",
        )
    }

    fun testAMethodPassesThisOnByItself() {
        val body = "(m [this n] (if (zero? n) :ok (recur (dec n))))"
        assertAccepted("(deftype T [] P $body)", "(def r (reify P $body))", "(defstruct T [a] I $body)")

        val withThis = "(m [this n] (if (zero? n) :ok (recur this (dec n))))"
        assertReported(
            "recur: [PHEL010] Wrong number of args (2) passed to 'recur'. Expected: 1.",
            "(deftype T [] P $withThis)",
            "(def r (reify P $withThis))",
            "(defstruct T [a] I $withThis)",
        )
        assertAccepted("(extend-type :string P $withThis)")
    }

    fun testAnIncompleteBindingVectorIsReported() {
        assertReported("[x]: [PHEL008] Wrong bindings for 'let'. Expected: a value for every name.", "(let [x] 1)")
        assertReported("[x 1 y]: [PHEL008] Wrong bindings for 'loop'. Expected: a value for every name.", "(loop [x 1 y] 1)")
        assertReported("[*a*]: [PHEL005] Wrong bindings for 'binding'. Expected: a value for every name.", "(binding [*a*] 1)")
        assertReported(
            "[x 1 y 2]: [PHEL005] Wrong bindings for 'if-let'. Expected: exactly one name and its value.",
            "(if-let [x 1 y 2] x)",
        )
        assertReported(
            "[x y z w]: [PHEL007] Wrong bindings for 'foreach'. Expected: [value coll] or [key value coll].",
            "(foreach [x y z w] 1)",
        )
        assertAccepted(
            "(let [] 1)",
            "(let [x 1 #_ y] x)",
            "(foreach [k v {}] k)",
            "(dotimes [i 3] i)",
            "(defmacro m [bs] `(let [~@bs] 1))",
        )
    }

    /** The forms behind the mistake may be no part of the list or the vector. */
    fun testAFormWithABracketMistakeIsNotChecked() {
        for (form in listOf(
            "(let [x 1) x)\n(def y 2)\n(def z 3)", "(let [x 1 ) y] x)", "(for [x :in [1]) x)\n(def y 2)",
            "(defn f [x] (recur 1 ] 2))", "(cond-> 1 true ] inc false)", "(declare a b]\n(def y 2)",
        )) {
            assertEquals(form, emptyList<String>(), errors(form).filter { "[PHEL" in it })
        }
    }

    fun testARecurThatABracketMistakeSeparatesFromItsLoopIsNotChecked() {
        for (code in listOf(
            "(defn f [n] (loop [i n acc [)] (recur i acc)))", "(defn f [n] (loop [i n acc []) (recur i acc)))",
            "(defn f [n] (loop [i n acc [] (recur i acc)))", "(defn f [n] (loop [i (inc n acc []] (recur i acc)))",
            "(defn f [x)] (recur x))", "(defn f [x] (println x)) (recur x))", "(loop [i 0] (recur 1)\n(def x 1)",
        )) {
            assertEquals(code, emptyList<String>(), errors(code).filter { "[PHEL" in it })
        }
    }

    fun testAMistakeElsewhereHidesNoWrongRecur() {
        for (code in listOf(
            "(defn f [n] (recur 1 2))\n(inc 1 ] )", "(defn f [n] (str n\n(defn g [n] (recur 1 2))",
            "(defn f [n] (loop [i n] (recur 1 2)) (inc 1 ] 2))",
        )) {
            assertEquals(
                code,
                listOf("recur: [PHEL010] Wrong number of args (2) passed to 'recur'. Expected: 1."),
                errors(code).filter { "[PHEL" in it },
            )
        }
    }

    fun testARepeatedCaseConstantOrFieldIsReported() {
        assertReported("1: [PHEL005] Duplicate case constant: 1", "(case 1 1 :a 1 :b)")
        assertReported("2: [PHEL005] Duplicate case constant: 2", "(case 1 (1 2) :a 2 :b :c)")
        assertReported("a: [PHEL005] Duplicate case constant: a", "(case 'a a 1 b 2 a 3)")
        assertAccepted("(case :a :a 1 :b 2 :a)", "(case 1 1 :a \"1\" :b)")

        assertReported("a: [PHEL007] Field a is declared more than once", "(defstruct s [a a])", "(defrecord R [a b a])")
        assertAccepted("(defstruct s [a b])")
    }

    fun testDeclareTakesNamesOnly() {
        assertReported("[x]: [PHEL005] 'declare' takes names only", "(declare f [x])")
        assertReported("\"a\": [PHEL005] 'declare' takes names only", "(declare f \"a\")")
        assertAccepted("(declare ^:private f g)", "(declare)")
    }

    fun testAMethodDeclaredTwiceIsReported() {
        assertReported(
            "m: [PHEL005] Method m is declared more than once. Give all its arities in one form.",
            "(defprotocol P (m [this]) (m [this x]))",
        )
        assertReported(
            "m: [PHEL009] Method m is declared more than once. Give each arity a name of its own.",
            "(definterface I (m [this]) (m [this x]))",
        )
        assertAccepted("(defprotocol P \"doc\" (a [this] [this x]) (b [this]))")
    }

    private fun assertNsReported(expected: String, clause: String) {
        myFixture.enableInspections(PhelInvalidFormInspection::class.java)
        myFixture.configureByText("ns.phel", "(ns app.m\n  $clause)\n")

        assertEquals(clause, listOf(expected), myFixture.doHighlighting(HighlightSeverity.ERROR).map { "${it.text}: ${it.description}" })
    }

    fun testAnUnknownNsClauseOrOptionIsReported() {
        assertNsReported(":import: [PHEL007] Unexpected :import in 'ns'. Expected :require, :use or :refer-clojure", "(:import DateTime)")
        assertNsReported("[phel.string]: [PHEL003] A clause of 'ns' is a list, such as (:require phel.string)", "[phel.string]")
        assertNsReported(":rename: [PHEL007] Unexpected :rename in :require. Expected :as or :refer", "(:require phel.string :rename {join j})")
        assertNsReported(":only: [PHEL007] Unexpected :only in :require. Expected :as or :refer", "(:require [phel.string :only [join]])")
        assertNsReported(":all: [PHEL007] :refer :all is not supported. List the names, or use :as", "(:require phel.string :refer :all)")
        assertNsReported(":refer: [PHEL007] Unexpected :refer in :use. Expected :as", "(:use DateTime :refer [x])")
        assertNsReported(":rename: [PHEL007] Unexpected :rename in :refer-clojure. Expected :exclude or :only", "(:refer-clojure :rename {map m})")
        assertNsReported(":only: [PHEL007] :only takes a vector of names, such as [map]", "(:refer-clojure :only println)")
    }

    fun testAnUnknownTypeTagIsReported() {
        assertReported(
            "long: [PHEL001] 'long' is no type",
            "(defn f [^long x] x)", "(defn ^long f [x] x)", "(defn f ^long [x] x)", "(def f (fn ^long [x] x))", "(defn f [& ^long xs] xs)",
            "(defn f [^{:tag long} x] x)", "(defstruct s [^long x])", "(defstruct* s [^long x])", "(deftype S [^long x])",
            "(defstruct s [^{:tag (long int)} x])", "(defstruct s [^{:tag [long Countable]} x])", "(definterface I (m ^long [this x]))",
            "(defprotocol P (m [this ^long x]))", "(defmethod m :a [^long x] x)", "(letfn [(g [^long x] x)] (g 1))",
        )
        assertReported("long: [PHEL001] 'long' is no type", "(defenum E :a I (m [this ^long n] 1))", "(def r (reify I (m [this ^long n] 1)))")
        assertReported("private: [PHEL001] 'private' is no type", "(defn ^private f [x] x)")
        assertReported("?string|long: [PHEL001] 'long' is no type", "(defn f [^?string|long x] x)")
    }

    fun testATagThatIsAcceptedOrIgnoredIsNotReported() {
        assertAccepted(
            "(defn f [^int a ^?map b ^int|null c ^Order d ^App.Order e ^:long g ^iterable h] a)",
            "(defn f [^stdClass a ^closure b] a)", "(let [^long x 1] x)", "(def ^long x 1)", "(loop [^long x 1] x)", "(defn f [[^long a]] a)",
            "(def r (reify Countable (count ^long [^long this] 1)))", "'(defn f [^long x] x)",
            "(defstruct point [x])\n(defn f [^point p] p)", "(defenum E :a I (m [^long this] 1))",
        )
    }

    fun testATypeOfAnotherLanguageIsReplaced() {
        for ((tag, expected) in mapOf("?lo<caret>ng" to "?int", "dou<caret>ble|null" to "float|null", "bool<caret>ean" to "bool")) {
            errors("(defn f [^$tag x] x)")
            myFixture.launchAction(myFixture.findSingleIntention("Replace with '"))

            assertEquals("(ns app.m)\n(defn f [^$expected x] x)\n", myFixture.file.text)
        }
    }

    fun testAQualifiedNameCannotBeBound() {
        assertReported(
            "a/b: [PHEL008] Cannot bind the qualified name 'a/b'",
            "(let [a/b 1] 1)", "(fn [a/b] 1)", "(defn f [& a/b] 1)", "(let [[a/b] [1]] 1)", "(let [{a/b :k} {:k 1}] 1)",
            "(loop [a/b 1] 1)", "(for [a/b :in [1]] 1)", "(foreach [a/b [1]] 1)", "(letfn [(g [a/b] 1)] (g 1))", "(defmethod m :a [a/b] 1)",
        )
    }

    fun testAConstantCannotBeBound() {
        assertReported("1: [PHEL008] Cannot bind '1'. Expected: a name, a vector or a map", "(let [1 2] 1)", "(fn [1] 1)", "(let [[1] [2]] 1)")
        assertReported(":a: [PHEL008] Cannot bind ':a'. Expected: a name, a vector or a map", "(fn [:a] 1)")
        assertReported(":k: [PHEL008] Neither side of the pair ':k 1' binds a name", "(let [{:k 1} {:k 2}] 1)")
    }

    fun testOneNameFollowsTheRestMarker() {
        assertReported("b: [PHEL008] Only one name can follow '&'", "(fn [& a b] 1)", "(defn f [& a b] 1)", "(let [[x & a b] [1 2 3]] 1)")
    }

    fun testWhatCanBeBoundIsNotReported() {
        assertAccepted(
            "(fn [&] 1)", "(let [[a & b :as c] [1 2 3]] c)", "(let [{:keys [foo/a :b] :as m :or {a 1}} {}] m)", "(let [{:foo/keys [a]} {}] a)",
            "(let [{[a b] :pair {:keys [c]} :map} {}] a)", "(defn f [^int a _ & {:keys [b]}] a)", "(defn f ([a] a) ([a & more] more))",
            "(defmacro m [x] `(let [y# ~x ~x 1] y#))", "(defn f [] ([1 2] 0))", "(fn [x] ([1 :a] x))", "(deftype T [] P (m [this] ([1 2] 0)))",
            "(match [1] [1] 2)", "(binding [a/*b* 1] 1)", "(with-redefs [a/b 1] 1)",
        )
    }

    fun testADefinitionInAnotherNamespaceIsReported() {
        assertReported(
            "a/b: [PHEL007] Cannot define 'a/b' outside the current namespace",
            "(def a/b 1)", "(defn a/b [x] 1)", "(defmacro a/b [x] 1)", "(declare a/b)", "(declare c a/b)", "(defstruct a/b [x])",
        )
        assertReported("c//: [PHEL007] Cannot define 'c//' outside the current namespace", "(def c// 1)")
        assertAccepted("(def app.m/b 1)", "(defn app.m/b [] 1)", "(def app.m// 1)", "(def / 1)", "(defmethod other/area :sq [s] s)", "(def test-/ 1)")
    }

    fun testALoopWithoutACollectionIsReported() {
        for (loop in listOf("for", "dofor", "doseq")) {
            assertReported(
                "x: [PHEL005] Nothing to loop over for 'x', write [x coll]",
                "($loop [x] x)", "($loop [y :in [1] x] y)", "($loop [y [1] x] y)", "($loop [x :when true] 1)",
            )
            assertReported(
                "x: [PHEL005] '$loop' has no verb :foo. Write [x coll], or use one of: :in, :range, :keys, :pairs", "($loop [x :foo [1]] x)",
            )
            assertReported(":when: [PHEL005] Nothing follows :when", "($loop [x [1] :when] x)")
            assertReported("y: [PHEL005] Nothing follows :in", "($loop [x [1] y :in] x)")
            assertReported(
                ":foo: [PHEL005] '$loop' has no modifier :foo. Expected: :while, :let, :when, :reduce",
                "($loop [x :in [1] :foo 1] x)", "($loop [x [1] :foo 1] x)",
            )
        }
        assertReported("x: [PHEL005] Nothing follows :in", "(doseq [x :in] 1)")
    }

    fun testALoopPhelTakesIsNotReported() {
        assertAccepted(
            "(for [x :in [1 2] :when (odd? x) :let [y x] :while true] y)", "(for [x :in [1 2] :reduce [a 0]] (+ a x))",
            "(for [:let [y 1] x :range [1 2]] (+ y x))", "(for [k :keys {} [a b] :pairs {}] [k a b])", "(for [] 1)",
            "(doseq [x [1 2]] x)", "(doseq [[k v] {} :when k y :in v] y)", "(for [x [1 2]] x)", "(dofor [x [1 2]] x)",
            "(for [x [1 2] :when (odd? x) [k v] {} y :in [3] :let [z y]] [x k v z])", "(for [x :in] 1)", "(for [:when] 1)", "(defmacro m [b] `(for [~@b] 1))",
        )
    }

    fun testTheConstantsOfACaseAreData() {
        assertAccepted("(case 'a (recur throw) 1 (if when) 2 (cond-> a b) 3 (let [a]) 4 5)")
        assertReported("recur: [PHEL010] Cannot use 'recur' here: no loop or function is around it", "(case 'a (b) (recur 1) 2)")
    }

    fun testANameDefinedTwiceIsReported() {
        assertReported(
            "x: [PHEL004] 'x' is already defined on line 2",
            "(def x 1) (def x 2)", "(def x 1) (declare x)", "(defonce x 1) (def x 2)", "(def x 1) (def x)", "(defn- x [] 1) (defn x [] 2)",
            "(def x 1) (let [y 1] (def x y))", "(def x 1) (defn f [] (def x 2))", "(def ^:dynamic x 1) (def x \"doc\" 2)",
            "(defprotocol P (x [this])) (defn x [y] y)", "(defn x [y] y) (defprotocol P (x [this]))", "(definterface I (x [this])) (defn x [y] y)",
            "(defprotocol P (x [this])) (defprotocol Q (x [this]))", "(defmacro x [] 1) (defn x [] 1)", "(defmulti x identity) (defmulti x identity)",
        )
        assertReported("R?: [PHEL004] 'R?' is already defined on line 2", "(defrecord R [a]) (defn R? [x] x)", "(defenum R :a) (defn R? [x] x)")
        assertReported("map->R: [PHEL004] 'map->R' is already defined on line 2", "(defrecord R [a]) (def map->R 1)")
        assertReported("R: [PHEL004] 'R' is already defined on line 2", "(defstruct R [a]) (defstruct R [b])", "(defexception R) (def R 1)")
        assertReported("R: [PHEL004] 'R?' is already defined on line 2", "(defenum R :a) (defenum R :b)")
        assertReported("Point: [PHEL004] 'Point' and 'point' (line 2) become the same PHP class", "(defstruct point [a]) (defstruct Point [a])")
        assertReported("a_b: [PHEL004] 'a_b' and 'a-b' (line 2) become the same PHP class", "(defstruct a-b [x]) (defstruct a_b [x])")
    }

    fun testANameThatMayBeDefinedAgainIsNotReported() {
        assertAccepted(
            "(declare x) (def x 1)", "(def x) (def x 1)", "(def x nil) (def x 2)", "(def x (when false 1)) (def x 2)", "(def x 1) (defonce x 2)", "(defonce x 1) (defonce x 2)",
            "(if true (def x 1) (def x 2))", "(comment (def x 1)) (def x 2)", "(def x 1) (defmacro m [] `(def x 2))", "#_(def x 1) (def x 2)",
            "#?(:clj (def x 1)) (def x 2)", "(defenum E :a) (def E 1)", "(definterface E (m [this])) (def E 1)", "(def e 1) (defexception E)",
            "(defn a-b [] 1) (defn a_b [] 2)", "(def x 1) (some-macro (def x 2))", "(def x 1)\n(ns app.other)\n(def x 2)",
            "(defstruct* R [a]) (defn R? [x] x)", "(defexception* E) (defn E [] 1)", "(definterface* I (m [this])) (defn m [x] x)",
            "(definterface Limits (m [this]) :php/const (MAX 10)) (def MAX 10)",
            "(defmulti m identity) (defmethod m :a [_] 1) (defmethod m :b [_] 2)", "(defprotocol P (m [this] [this x]))",
        )
    }

    fun testAnAliasOfTwoThingsIsReported() {
        assertNsReported("s: [PHEL004] The alias 's' already names phel.string", "(:require phel.string :as s) (:require phel.html :as s)")
        assertNsReported("s: [PHEL004] The alias 's' already names phel.string", "(:require [phel.string :as s] [phel.html :as s])")
        assertNsReported("string: [PHEL004] The alias 'string' already names phel.string", "(:require phel.string phel.html :as string)")
        assertNsReported("app.core: [PHEL004] The alias 'core' already names clojure.set", "(:require clojure.set) (:require app.core)")
        assertNsReported("join: [PHEL004] 'join' is already referred from phel.string", "(:require phel.string :refer [join] phel.html :refer [join])")
        assertNsReported("D: [PHEL004] The alias 'D' already names DateTime", "(:use DateTime :as D DateTimeImmutable :as D)")
        assertNsReported("DateTime: [PHEL004] The alias 'DateTime' already names DateTime", "(:use DateTime App.DateTime :as DateTime)")
    }

    fun testAnAliasThatNamesOneThingIsNotReported() {
        for (clause in listOf(
            "(:require phel.string :as s) (:require phel.string :as s)", "(:require clojure.string :as s) (:require phel.string :as s)",
            "(:require phel.string :as S) (:use DateTime :as S)", "(:use DateTime \\DateTime datetime)", "(:use DateTime :as D DateTime :as E)",
            "(:require phel.string :as string phel.html)", "(:require phel.string :refer [join join])", "(:use DateTime :as d DateTimeZone :as D)",
            "(:require phel.html :as join) (:require phel.string :refer [join])", "(:require clojure.set) (:require app.set)",
        )) {
            myFixture.enableInspections(PhelInvalidFormInspection::class.java)
            myFixture.configureByText("ns.phel", "(ns app.m\n  $clause)\n")
            assertEquals(clause, emptyList<String>(), myFixture.doHighlighting(HighlightSeverity.ERROR).map { it.description })
        }
    }

    fun testAMisspelledTypeTagIsAWarningWithTheTypeItAlmostNames() {
        for ((tag, type) in listOf("strng" to "string", "itn" to "int", "vectr" to "vector", "keywrod" to "keyword")) {
            assertEquals(listOf("[PHEL001] '$tag' is no type, unless PHP has a class of that name"), tagWarnings("(defn f [^$tag x] x)"))
            assertAccepted("(defn f [^$tag x] x)")
            myFixture.configureByText("tag.phel", "(ns app.m)\n(defn f [^<caret>$tag x] x)\n")
            myFixture.launchAction(myFixture.findSingleIntention("Replace with '$type'"))
            myFixture.checkResult("(ns app.m)\n(defn f [^$type x] x)\n")
        }
        for (source in listOf("(defn f [^pool a ^stats b ^person c ^iterator d ^exception e ^mysqli g] a)", "(defstruct strng [a])\n(defn f [^strng x] x)")) {
            assertEquals(source, emptyList<String>(), tagWarnings(source))
        }
    }

    private fun tagWarnings(source: String): List<String> {
        myFixture.enableInspections(PhelInvalidFormInspection::class.java)
        myFixture.configureByText("tags.phel", "(ns app.m)\n$source\n")

        return myFixture.doHighlighting(HighlightSeverity.WARNING).mapNotNull { it.description }.filter { it.startsWith("[PHEL001]") }
    }

    fun testAMacroOfTheFileHasRulesOfItsOwn() {
        assertAccepted("(defmacro for [head & body] `(do ~@body))\n(for [x [1 2]] 1)", "(defmacro case [& xs] nil)\n(case 1 2 3 2 3)")
    }

    fun testAClauseWithoutItsFormIsReported() {
        assertReported(
            "cond->: [PHEL005] Wrong clauses for 'cond->'. Expected: a form for every test.",
            "(cond-> 1 true)", "(cond-> 1 true inc false)", "(-> 1 (cond-> true inc false))",
        )
        assertAccepted("(cond-> 1 true inc)", "(cond->> 1)", "(-> 1 (cond-> true inc))", "(cond-> 1 (cond-> true false nil) inc)")
    }

    fun testAFormCompletedByAThreadingMacroIsNotMiscounted() {
        assertAccepted("(-> 3 (case 1 :a 2 :a 3 :b))", "(cond-> 3 true (case 1 :a 2 :a 3 :b))", "(some-> 3 (case 1 :a 2 :a 3 :b))")
        assertReported(
            "1: [PHEL005] Duplicate case constant: 1",
            "(-> (case 5 1 :a 1 :b) inc)", "(-> 3 (case 1 :a 1 :b))", "(->> :d (case 3 1 :a 1))",
        )
    }

    fun testANameThatIsNoPhpNameIsReported() {
        assertReported("php/str-len: [PHEL007] 'str-len' is no PHP name. Expected: letters, digits and underscores", "(php/str-len 1)")
        assertReported("php/1a: [PHEL007] '1a' is no PHP name. Expected: letters, digits and underscores", "(println php/1a)")
        assertAccepted(
            "(println (php/strlen 1) php/PHP_VERSION php/\$_SERVER (php/\\Foo\\bar 1) (php/Foo.Bar/baz 1))", "(php/aget-in {} [:a])",
            "(println (php/+ 1 2) (php/<=> 1 2) (php/! 1) (php/. 1 2) (php// 4 2) (php/instanceof 1 DateTime))", "'php/str-len",
        )
    }
}
