package org.phellang.integration.annotator

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.integration.PhelIntegrationTestCase

class PhelNamespaceValidatorTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    override fun setUp() {
        super.setUp()
        myFixture.addFileToProject("src/nsval/geometry.phel", "(ns nsval.geometry)\n(defn area [r] r)\n")
    }

    /** What the editor says at the last [call] in [source], with the fixes it offers. */
    private fun problemsOf(call: String, source: String): List<Problem> {
        myFixture.configureByText("namespace_validator${fileIndex++}.phel", source)

        return myFixture.doHighlighting(HighlightSeverity.WARNING).filter { it.startOffset == source.lastIndexOf(call) }
            .map { Problem(it.description, fixesOf(it)) }
    }

    private fun fixesOf(mark: HighlightInfo): List<String> = buildList {
        mark.findRegisteredQuickFix<Unit> { fix, _ ->
            add(fix.action.text)
            null
        }
    }

    private class Problem(val message: String, val quickFixes: List<String>)

    fun testAMissingImportSuggestsTheProjectNamespaceWithItsShortName() {
        val problem = problemsOf("geometry/area", "(ns nsval.main\n  (:require wrong.geometry))\n(geometry/area 1)\n").single()

        assertEquals("Imported namespace does not exist. Did you mean 'nsval.geometry'?", problem.message)
        assertEquals(listOf("Import 'nsval.geometry'"), problem.quickFixes)
    }

    fun testAMissingImportThatNothingResemblesHasNoFix() {
        val problem = problemsOf("missing/go", "(ns nsval.main\n  (:require totally.missing))\n(missing/go)\n").single()

        assertEquals("Imported namespace does not exist", problem.message)
        assertEmpty(problem.quickFixes)
    }

    fun testAnUnknownQualifierDoesNotExist() {
        val problem = problemsOf("nowhere/go", "(ns nsval.main)\n(nowhere/go)\n").single()

        assertEquals("Namespace 'nowhere' does not exist", problem.message)
        assertEmpty(problem.quickFixes)
    }

    fun testTheCaseOfANamespaceMatters() {
        val problem = problemsOf("jSON/encode", "(ns nsval.main)\n(jSON/encode 1)\n").single()

        assertEquals("Namespace 'jSON' does not exist", problem.message)
        assertEmpty(problem.quickFixes)
    }

    fun testAShortNameOfAnExistingNamespaceIsNotImported() {
        val namespaces = mapOf("geometry/area" to "nsval.geometry", "string/join" to "phel.string")

        for ((call, namespace) in namespaces) {
            val problem = problemsOf(call, "(ns nsval.main)\n($call 1)\n").single()

            assertEquals("Namespace '${call.substringBefore('/')}' is not imported", problem.message)
            assertEquals(listOf("Import '$namespace'"), problem.quickFixes)
        }
    }

    /** All of a `#(...)` has one color, but that is no reason to miss a mistake in it. */
    fun testANameInAShortFunctionIsChecked() {
        val string = problemsOf("string/join", "(ns nsval.main)\n(map #(string/join %) [[1]])\n").single()
        assertEquals("Namespace 'string' is not imported", string.message)
        assertEquals(listOf("Import 'phel.string'"), string.quickFixes)

        val geometry = problemsOf("geometry/nope", "(ns nsval.main\n  (:require nsval.geometry))\n(map #(geometry/nope %) [1])\n").single()
        assertEquals("Cannot resolve function 'nope' in namespace 'geometry'", geometry.message)
    }

    fun testALoneSlashIsNoQualifier() {
        val source = "(ns nsval.main)\n(defn mean [xs] (apply / xs))\n"

        assertEmpty(problemsOf("apply", source))
        assertEmpty(problemsOf("/", source))
    }

    fun testCoreAndPhpNeedNoImport() {
        assertEmpty(problemsOf("core/map", "(ns nsval.main)\n(core/map inc [1])\n"))
        assertEmpty(problemsOf("php/strlen", "(ns nsval.main)\n(php/strlen \"a\")\n"))
    }

    /** Phel finds the namespace of the file, core, and a full name of the standard library by itself. */
    fun testAFullNameThatNeedsNoImport() {
        for (name in listOf("nsval.main/go", "phel.string/join", "clojure.core/map")) {
            assertEmpty(name, problemsOf(name, "(ns nsval.main)\n(defn go [x y] [x y])\n($name 1 [2])\n"))
        }
    }

    fun testARequiredNamespaceIsFine() {
        assertEmpty(problemsOf("geometry/area", "(ns nsval.main\n  (:require nsval.geometry))\n(geometry/area 1)\n"))
        assertEmpty(problemsOf("s/join", "(ns nsval.main\n  (:require phel.string :as s))\n(s/join [1])\n"))
    }

    /** An `:as` takes the place of the short name, which then names nothing. */
    fun testTheShortNameOfANamespaceRequiredUnderAnAliasIsReported() {
        val geometry = problemsOf("geometry/area", "(ns nsval.main\n  (:require nsval.geometry :as g))\n(geometry/area 1)\n").single()
        assertEquals("Namespace 'nsval.geometry' is required as 'g'", geometry.message)
        assertEmpty(geometry.quickFixes)

        val string = problemsOf("string/join", "(ns nsval.main\n  (:require phel.string :as s))\n(string/join [1])\n").single()
        assertEquals("Namespace 'phel.string' is required as 's'", string.message)
        assertEmpty(string.quickFixes)
    }

    fun testANamespaceRequiredUnderAnAliasIsReachedByTheAliasAndItsFullName() {
        val requires = "(ns nsval.main\n  (:require nsval.geometry :as g))\n"

        assertEmpty(problemsOf("g/area", "$requires(g/area 1)\n"))
        assertEmpty(problemsOf("nsval.geometry/area", "$requires(nsval.geometry/area 1)\n"))
    }

    /** Phel loads `phel.string` for either name, and knows it by both from then on. */
    fun testTheClojureNameOfARequiredNamespaceIsFine() {
        for (require in listOf("phel.string", "phel.string :as s", "clojure.string")) {
            assertEmpty(problemsOf("clojure.string/join", "(ns nsval.main\n  (:require $require))\n(clojure.string/join [1])\n"))
        }

        val unrequired = problemsOf("clojure.string/join", "(ns nsval.main)\n(clojure.string/join [1])\n").single()
        assertEquals(listOf("Import 'clojure.string'"), unrequired.quickFixes)
    }

    fun testAnAliasOfAnotherNamespaceDoesNotHideTheMissingImport() {
        val problem = problemsOf("string/join", "(ns nsval.main\n  (:require app.string :as s))\n(string/join [1])\n").single()

        assertEquals("Namespace 'string' is not imported", problem.message)
        assertEquals(listOf("Import 'phel.string'"), problem.quickFixes)
    }

    fun testTheShortNameWorksWhenTheNamespaceIsAlsoRequiredPlainly() {
        assertEmpty(problemsOf("geometry/area", "(ns nsval.main\n  (:require nsval.geometry :as g)\n  (:require nsval.geometry))\n(geometry/area 1)\n"))
    }
}
