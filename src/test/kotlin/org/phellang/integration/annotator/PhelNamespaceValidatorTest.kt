package org.phellang.integration.annotator

import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.integration.PhelIntegrationTestCase

class PhelNamespaceValidatorTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    override fun setUp() {
        super.setUp()
        myFixture.addFileToProject("src/nsval/geometry.phel", "(ns nsval.geometry)\n(defn area [r] r)\n")
    }

    /** What the editor says at the last [call] in [source], and the imports it offers there. */
    private fun problemsOf(call: String, source: String): List<Problem> {
        val offset = source.lastIndexOf(call)
        myFixture.configureByText("namespace_validator${fileIndex++}.phel", source)
        myFixture.editor.caretModel.moveToOffset(offset)
        val imports = myFixture.availableIntentions.map { it.text }.filter { it.startsWith("Import '") }

        return myFixture.doHighlighting(HighlightSeverity.WARNING).filter { it.startOffset == offset }
            .map { Problem(it.description, imports.singleOrNull()) }
    }

    private class Problem(val message: String, val quickFix: String?)

    fun testAMissingImportSuggestsTheProjectNamespaceWithItsShortName() {
        val problem = problemsOf("geometry/area", "(ns nsval.main\n  (:require wrong.geometry))\n(geometry/area 1)\n").single()

        assertEquals("Imported namespace does not exist. Did you mean 'nsval.geometry'?", problem.message)
        assertEquals("Import 'nsval.geometry'", problem.quickFix)
    }

    fun testAMissingImportThatNothingResemblesHasNoFix() {
        val problem = problemsOf("missing/go", "(ns nsval.main\n  (:require totally.missing))\n(missing/go)\n").single()

        assertEquals("Imported namespace does not exist", problem.message)
        assertNull(problem.quickFix)
    }

    fun testAnUnknownQualifierDoesNotExist() {
        val problem = problemsOf("nowhere/go", "(ns nsval.main)\n(nowhere/go)\n").single()

        assertEquals("Namespace 'nowhere' does not exist", problem.message)
        assertNull(problem.quickFix)
    }

    fun testAShortNameOfAnExistingNamespaceIsNotImported() {
        val namespaces = mapOf("geometry/area" to "nsval.geometry", "string/join" to "phel.string")

        for ((call, namespace) in namespaces) {
            val problem = problemsOf(call, "(ns nsval.main)\n($call 1)\n").single()

            assertEquals("Namespace '${call.substringBefore('/')}' is not imported", problem.message)
            assertEquals("Import '$namespace'", problem.quickFix)
        }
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

    fun testARequiredNamespaceIsFine() {
        assertEmpty(problemsOf("geometry/area", "(ns nsval.main\n  (:require nsval.geometry))\n(geometry/area 1)\n"))
        assertEmpty(problemsOf("s/join", "(ns nsval.main\n  (:require phel.string :as s))\n(s/join [1])\n"))
    }

    /** An `:as` takes the place of the short name, which then names nothing. */
    fun testTheShortNameOfANamespaceRequiredUnderAnAliasIsReported() {
        val geometry = problemsOf("geometry/area", "(ns nsval.main\n  (:require nsval.geometry :as g))\n(geometry/area 1)\n").single()
        assertEquals("Namespace 'nsval.geometry' is required as 'g'", geometry.message)
        assertNull(geometry.quickFix)

        val string = problemsOf("string/join", "(ns nsval.main\n  (:require phel.string :as s))\n(string/join [1])\n").single()
        assertEquals("Namespace 'phel.string' is required as 's'", string.message)
        assertNull(string.quickFix)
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
        assertEquals("Import 'clojure.string'", unrequired.quickFix)
    }

    fun testAnAliasOfAnotherNamespaceDoesNotHideTheMissingImport() {
        val problem = problemsOf("string/join", "(ns nsval.main\n  (:require app.string :as s))\n(string/join [1])\n").single()

        assertEquals("Namespace 'string' is not imported", problem.message)
        assertEquals("Import 'phel.string'", problem.quickFix)
    }

    fun testTheShortNameWorksWhenTheNamespaceIsAlsoRequiredPlainly() {
        assertEmpty(problemsOf("geometry/area", "(ns nsval.main\n  (:require nsval.geometry :as g)\n  (:require nsval.geometry))\n(geometry/area 1)\n"))
    }
}
