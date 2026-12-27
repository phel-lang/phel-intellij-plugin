package org.phellang.integration.inspection

import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.inspection.PhelReaderErrorInspection
import org.phellang.integration.PhelIntegrationTestCase

class PhelReaderErrorInspectionTest : PhelIntegrationTestCase() {

    private fun errors(source: String): List<String> {
        myFixture.enableInspections(PhelReaderErrorInspection::class.java)
        myFixture.configureByText("reader.phel", "(ns app.m)\n$source\n")

        return myFixture.doHighlighting(HighlightSeverity.ERROR).map { "${it.text}: ${it.description}" }
    }

    private fun assertAccepted(vararg sources: String) {
        for (source in sources) assertEquals(source, emptyList<String>(), errors(source))
    }

    fun testMalformedLiteralsAreReported() {
        assertEquals(listOf("08: [PHEL120] Invalid number: 08"), errors("(def a 08)"))
        assertEquals(listOf("1abc: [PHEL120] Invalid number: 1abc"), errors("(def a [1abc])"))
        assertEquals(listOf("0b12: [PHEL120] Invalid number: 0b12"), errors("(def a 0b12)"))
        assertEquals(listOf("1/0: [PHEL120] Invalid ratio 1/0: the denominator is zero"), errors("(def a 1/0)"))
        assertEquals(listOf(":a/: [PHEL120] Invalid keyword: :a/ has no name"), errors("(def a :a/)"))
        assertEquals(listOf("::: [PHEL120] Invalid keyword: :: has no name"), errors("(def a [::])"))
        assertEquals(
            listOf("\"\\400\": [PHEL120] Octal escape sequence out of range: \\400 is above \\377"),
            errors("(def a \"\\400\")"),
        )
        assertEquals(
            listOf("\\o400: [PHEL120] Octal escape sequence out of range: \\o400 is above \\o377"),
            errors("(def a \\o400)"),
        )
    }

    fun testTheLiteralsPhelReadsAreNotReported() {
        assertAccepted(
            "(def a [1_000 1_000N 1_0.5M 1_0/2 0XFF 0B11 -2r101 16RFF 017 .5 ##NaN ##-Inf ##Inf])",
            "(def a [:a/b/c :a' :1a :-1 :/ ::b])",
            "(def a [\"\\377\" \"\\u{41}\" \\o377 \\space \\) #\"a\n  b\"])",
        )
    }

    fun testDuplicateKeysAreReportedWhereTheyRepeat() {
        assertEquals(listOf(":a: [PHEL203] Duplicate key: :a"), errors("(def a {:a 1 :b 2 :a 3})"))
        assertEquals(listOf("0x1: [PHEL203] Duplicate key: 0x1"), errors("(def a {1 :a 0x1 :b})"))
        assertEquals(listOf("nil: [PHEL203] Duplicate key: nil"), errors("(def a #{nil nil})"))
        assertEquals(listOf("[1 2]: [PHEL203] Duplicate key: [1 2]"), errors("(def a {[1 2] 1 [1 2] 2})"))
        assertEquals(listOf("{:a 1}: [PHEL203] Duplicate key: {:a 1}"), errors("(def a {{:a 1} 1 {:a 1} 2})"))
        assertEquals(listOf("#{2 1}: [PHEL203] Duplicate key: #{2 1}"), errors("(def a {#{1 2} 1 #{2 1} 2})"))
        assertEquals(listOf("x: [PHEL203] Duplicate key: x"), errors("(defn f [x] #{x x})"))
        assertEquals(listOf("\"a\": [PHEL203] Duplicate key: \"a\""), errors("(def a {\\a 1 \"a\" 2})"))
        assertEquals(listOf(":a: [PHEL203] Duplicate key: :a"), errors("(def a '{:a 1 :a 2})"))
        assertEquals(listOf(":a: [PHEL203] Duplicate key: :a"), errors("(defmacro m [x] `{:a 1 :a ~x})"))
        assertEquals(listOf(":keys: [PHEL203] Duplicate key: :keys"), errors("(defn f [{:keys [a] :keys [b]}] a)"))
        assertEquals(listOf(":foo/a: [PHEL203] Duplicate key: :foo/a"), errors("(def a #:foo{:a 1 :foo/a 2})"))
    }

    fun testAMapWithAKeyAndNoValueIsReported() {
        for ((source, key) in listOf(
            "{:a}" to ":a", "{:a 1 :b}" to ":b", "#:app{:a}" to ":a", "`{~@xs}" to "~@xs", "{:a 1 #_2 :b}" to ":b",
        )) {
            assertEquals(source, listOf("$key: [PHEL210] A map needs a value for every key"), errors(source))
        }
    }

    fun testAMapThatIsEvenOnceReadIsNotReported() {
        assertAccepted(
            "{:a #_1 2 :b 3}", "{#_:x :a 1}", "{:a 1 #?(:clj :x)}", "{:a #?@(:phel [1 :b]) 2}", "{#?@(:phel [:a]) 1}",
            "#?(:clj {:a} :phel 1)", "#_{:a} 1", "`{:a ~@xs}",
        )
    }

    /** The forms behind the mistake may be no part of the map. */
    fun testAMapWithABracketMistakeIsNotCounted() {
        for (map in listOf(
            "(def m {:a 1 )\n(def n 2)", "(def m {:a 1 ] :b})", "(def m {:a 1\n(def n 2)", "(def m {:a '] :b})", "(def m {:a (f 1 :b})",
        )) {
            assertEquals(map, emptyList<String>(), errors(map).filter { "[PHEL210]" in it })
        }
    }

    fun testABrokenRegexIsReported() {
        for ((regex, problem) in listOf(
            "#\"(a\"" to "a ) is missing", "#\"[a\"" to "a ] is missing", "#\"a**\"" to "* has nothing to repeat",
            "#\"[z-a]\"" to "the range z-a is in the wrong order",
        )) {
            assertEquals(regex, listOf("$regex: [PHEL120] Invalid regex: $problem"), errors("(println $regex)"))
        }
        assertAccepted("#\"a(b|c)+[\\]\\w\\-]{2,3}\\1$\"", "#\"say \\\"hi\\\"\"")
    }

    fun testATagWithAWrongValueIsReported() {
        for ((tagged, message) in listOf(
            "#uuid \"bad\"" to "#uuid: [PHEL210] \"bad\" is no UUID",
            "#inst \"2020-02-30\"" to "#inst: [PHEL210] \"2020-02-30\" is no date or time, such as \"2026-04-20T12:00:00Z\"",
            "#inst 5" to "#inst: [PHEL210] #inst takes a string", "#regex :a" to "#regex: [PHEL210] #regex takes a string",
            "#php (1 2)" to "#php: [PHEL210] #php takes a vector or a map", "#php #{1}" to "#php: [PHEL210] #php takes a vector or a map",
        )) {
            assertEquals(tagged, listOf(message), errors("(println $tagged)"))
        }
        assertAccepted(
            "#uuid \"550E8400-e29b-41d4-a716-446655440000\"", "#inst \"2020\"", "#inst \"2020-01-01T10:00:00.123+0100\"", "#inst \"2020-06Z\"",
            "#regex \"(\"", "#php [1]", "#php {:a 1}", "#_#inst 5 1", "#inst #?(:phel \"2020\")",
        )
    }

    fun testATimeThatNoClockShowsIsReported() {
        for (time in listOf(
            "0000-01-01", "2020-13-01", "2020-01-01T24:00:00Z", "2020-01-01T10:60:00Z", "2020-01-01T10:00:60Z",
            "2020-01-01T10:00:00+24:00", "2020-01-01T10:00:00+10:60",
        )) {
            assertEquals(time, 1, errors("(println #inst \"$time\")").size)
        }
        assertAccepted("#inst \"2020-01-01T23:59:59Z\"", "#inst \"2020-01-01T00:00:00+23:59\"")
    }

    fun testATagNobodyRegistersIsAWarning() {
        assertEquals(listOf("#money: [PHEL210] No handler for #money is registered"), warnings("(println #money 1)"))
        assertAccepted("#money 1")
        assertEquals(emptyList<String>(), warnings("(println #?(:clj #money 1 :phel 2) #_#money 1)"))

        myFixture.addFileToProject("src/tags/readers.phel", "(ns app.readers (:require phel.reader :as r))\n(r/register-tag \"coin\" identity)\n")
        assertEquals(emptyList<String>(), warnings("(println #coin 1)"))
        assertEquals(1, warnings("(println #money 1)").size)
    }

    private fun warnings(source: String): List<String> {
        myFixture.enableInspections(PhelReaderErrorInspection::class.java)
        myFixture.configureByText("tags.phel", "(ns app.m)\n$source\n")

        return myFixture.doHighlighting(HighlightSeverity.WARNING).map { "${it.text}: ${it.description}" }
    }

    fun testKeysThatDifferOrMayDifferAreNotReported() {
        assertAccepted(
            "(def a {:a 1 \"a\" 2 'a 3 :b/a 4 ::a 5})",
            "(def a #{1 1.0 \"1\"})",
            "(def a {(rand) 1 (rand) 2 's 1 's 2})",
            "(def a {:a 1 #_ :a #_ 2})",
            "(def a #:foo{:a 1 :_/a 2 :b/a 3})",
            "(defmacro m [x y] `{~x 1 ~y 2 ~x 3})",
            "(def a {#?@(:phel [:a 1]) :b 2 :b 3})",
        )
    }

    fun testAnUnquoteNeedsAQuasiquoteAroundIt() {
        val outside = "~: [PHEL210] ~ is not valid outside quasiquote"

        assertEquals(listOf(outside), errors("(defn f [x] (g ~x))"))
        assertEquals(listOf(outside), errors("(def a '(1 ~x))"))
        assertEquals(listOf(outside), errors("(defmacro m [x] `(a ~(b ~x)))"))
        assertEquals(listOf(outside), errors("(defmacro m [x] `~~x)"))
        assertEquals(listOf("~@: [PHEL210] ~@ is not valid outside quasiquote"), errors("(defn f [xs] [~@xs])"))
        assertEquals(
            listOf("~@: [PHEL202] ~@ is only valid inside a collection within a quasiquote"),
            errors("(defmacro m [xs] `~@xs)"),
        )
    }

    fun testAnUnquoteInAQuasiquoteIsNotReported() {
        assertAccepted(
            "(defmacro m [x & xs] `(f ~x '~x [~@xs] {:a ~x} #{~x} ^{:b ~x} y))",
            "(defmacro m [x] `~x)",
            "(defmacro m [x] `(a `(b ~~x)))",
            "(defmacro m [x] `(a ~(if x `(b ~x) 1)))",
        )
    }

    fun testANestedShortFunctionIsReported() {
        assertEquals(
            listOf("#(: [PHEL210] #(...) cannot be nested; write the inner function with fn"),
            errors("(def a #(map #(inc %) %))"),
        )
        assertAccepted("(def a [#(inc %) #(dec %)])", "(def a #(map (fn [x] (inc x)) %))")
    }

    fun testMetadataOnALiteralIsReported() {
        val takers = "only a symbol, a collection or a function takes it"

        assertEquals(listOf(":k: [PHEL210] Metadata cannot be applied to :k; $takers"), errors("(def a ^:b :k)"))
        assertEquals(listOf("1: [PHEL210] Metadata cannot be applied to 1; $takers"), errors("(def a ^{:b 1} ^:c 1)"))
        assertEquals(listOf("nil: [PHEL210] Metadata cannot be applied to nil; $takers"), errors("(def a '^:b nil)"))
        assertAccepted("(def ^:b a ^:b [^:c {} ^:b 'x ^:b #(inc %) ^:b (inc 1) ^:b #{} ^:b #:foo{:a 1}])")
    }

    fun testWhatTheReaderSkipsIsNotReported() {
        assertAccepted(
            "(def a [#_ {:a 1 :a 2} 1])",
            "(def a #?(:clj ^:b :k :phel 1))",
            "(def a #?(:default ^:b :k :phel 1))",
            "(def a [#?@(:clj [{:a}])])",
        )
        assertEquals(1, errors("(def a #?(:clj 1 :default {:a}))").size)
        assertEquals(1, errors("(def a #?(:phel {:a} :default 1))").size)
    }

    fun testADiscardWithoutAFormIsReported() {
        for (source in listOf(
            "(f #_)", "[1 #_]", "{:a 1 #_}", "#{1 #_}", "#(f #_)", "#?(:phel 1 #_)", "(f 1) #_", "(f #_ ; not there yet\n)",
            "#_(f #_) 1", "#?(:clj (f #_) :phel 1)",
        )) {
            assertEquals(source, listOf("#_: [PHEL110] Expected a form after #_"), errors(source))
        }
        assertEquals(1, errors("(f #_#_ 1)").size)

        assertAccepted("(f #_ 1)", "(f #_#_ 1 2)", "(f #_ #_ 1 2)", "(f #_ ; one\n 1)", "#_(f) 1", "(f '#_ a b)")
    }

    /** Phel checks a literal before it skips the form around it. */
    fun testABrokenLiteralIsReportedWhereTheReaderSkips() {
        for (literal in listOf("08", "1/0", ":a/", "\"\\400\"", "\\o400", "#\"(\"")) {
            for (form in listOf("#_ $literal 1", "#_(f [$literal]) 1", "#?(:clj $literal :phel 1)", "[#?@(:clj [$literal])]")) {
                val found = errors("(println $form)")

                assertEquals("$form: $found", 1, found.size)
                assertTrue("$form: $found", found.single().startsWith("$literal: [PHEL120]"))
            }
        }
    }

    fun testAPlaceholderBeyondTheLimitIsReported() {
        assertEquals(listOf("%256: [PHEL210] #(...) takes at most 255 arguments"), errors("(println #(+ %1 %256))"))
        assertEmpty(errors("(println #(+ %1 %255 %&) %300)"))
    }
}
