package org.phellang.integration.registry

import org.phellang.indexing.scanner.PhpUsageScanner
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhpUsageScannerTest : PhelIntegrationTestCase() {

    fun testClasses() {
        assertFinds("(User. 1)", "User.")
        assertFinds("[(new App.User 1) \\App\\User]", "App.User", "\\App\\User")
        assertFinds("(ns a.b (:use App.User App.Team :as T))", "App.User", "App.Team", "T")
        assertFinds("(defn ^User f [^Team|null a ^{:tag Client} b ^int c] a)", "User", "Team", "Client")
        assertFinds("(defn f [^App.User a ^?app.models.Team b] (app.models.Team. 1))", "\\App\\User", "\\app\\models\\Team")
        assertFinds(
            "(defn f [^\"App.User|null\" a ^{:tag \"?app.Team\"} b ^\"\\\\App\\\\Client\" c ^\"Shop\" d] a)",
            "\\App\\User", "\\app\\Team", "\\App\\Client", "Shop",
        )
    }

    fun testMembers() {
        assertFinds("[(User/create) User/LIMIT User/\$count]", "User/create", "User/LIMIT", "User/\$count")
        assertFinds("(set! User/count 1)", "User/count")
        assertFinds("[(.getName u) (-> u .-email)]", ".getName", ".-email")
        assertFinds("(map User/.getName us)", "User/.getName")
    }

    fun testFunctionsAndConstants() {
        assertFinds("[(php/App.helper) (map php/strlen xs) php/PHP_EOL]", "php/App.helper", "php/strlen", "php/PHP_EOL")
    }

    fun testCallables() {
        assertFinds("(php/callable helper)", "php/callable", "php/helper")
        assertFinds("(php/callable User create)", "php/callable", "User", "User/create")
        assertFinds("(php/callable user getName)", "php/callable", ".getName")
        assertFinds("(php/callable (find 1) getName)", "php/callable", ".getName")
        assertFinds("(php/callable)", "php/callable", "php/")
    }

    fun testStrings() {
        assertFinds("(hydrate \"App\\\\User\" {})", "\\App\\User")
        assertFinds("[\"\\App\\User\" \"\\\\App\\\\Team\"]", "\\App\\User", "\\App\\Team")
        assertFinds("(f \"App\\\\User::create\")", "\\App\\User/create")
        assertFinds("[\"User\" \"a\\nb c\" \"App\\\\\" \"\\\\\" \"App\\\\User is\" \"\"]")
    }

    /** Each method belongs to the type in front of it. */
    fun testMethodsOfAnInterface() {
        assertFinds(
            "(reify Shape (area [this] 1) (name [this] 2) \\Countable (count [this] 3))",
            "Shape", "Shape/area", "Shape/name", "\\Countable", "\\Countable/count",
        )
        assertFinds("(defrecord Square [a] App.Shape (area [this] a))", "Square", "App.Shape", "App.Shape/area")
        assertFinds("(reify (area [this] 1) () [x])")
    }

    fun testPhelCode() {
        assertFinds("(defn total [xs] (let [{:keys [a]} (first xs)] (str/join \", \" [a :b 'c 1.5 nil])))")
        assertFinds("; (User/create)\n(area 1)")
    }

    private fun assertFinds(code: String, vararg names: String) {
        val file = myFixture.configureByText("a.phel", code) as PhelFile

        assertEquals(code, names.toSet(), PhpUsageScanner.usagesIn(file))
    }
}
