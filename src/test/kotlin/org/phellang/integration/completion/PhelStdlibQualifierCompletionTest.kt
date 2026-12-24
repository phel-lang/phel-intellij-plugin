package org.phellang.integration.completion

import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.annotator.validators.PhelFunctionReferenceValidator
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

/**
 * A stdlib name offered where its registry spelling, `string/upper-case`, means something else.
 *
 * With `(:require app.string)` the default alias `string` is the project's. Completion offered
 * `string/upper-case` anyway, and accepting it added `(:require phel.string)`, which takes `string`
 * over (the compiler keeps the last alias of a name) and re-points every `string/` call to
 * `app.string`. It is now offered under a qualifier that names `phel.string` here: its full name when
 * it is required, else an alias of its own that the accepted completion requires it under.
 */
class PhelStdlibQualifierCompletionTest : PhelIntegrationTestCase() {

    override fun setUp() {
        super.setUp()
        PhelProjectSymbolIndex.getInstance(project).refreshFileFromPsi(
            myFixture.addFileToProject("src/app/string.phel", "(ns app.string)\n(defn join \"App join.\" [a b] a)\n") as PhelFile
        )
    }

    private fun completed(source: String): String {
        myFixture.configureByText("stdlib_qualifier.phel", source)
        myFixture.completeBasic()
        return myFixture.file.text
    }

    fun testATakenShortNameGetsAnAliasOfItsOwn() {
        val text = completed("(ns app.main\n  (:require app.string))\n(phel-string/upper-ca<caret>)\n")

        assertTrue(text, text.contains("(phel-string/upper-case)"))
        assertTrue(text, text.contains("(:require phel.string :as phel-string)"))
        assertTrue(text, text.contains("(:require app.string)"))
    }

    fun testTheRegistrySpellingIsNotOfferedWhereItMeansTheProjectNamespace() {
        myFixture.configureByText("taken.phel", "(ns app.main\n  (:require app.string))\n(string/upper-ca<caret>)\n")
        myFixture.completeBasic()

        assertDoesntContain(myFixture.lookupElementStrings.orEmpty(), "string/upper-case")
        assertFalse(myFixture.file.text, myFixture.file.text.contains("phel.string"))
    }

    /** `phel.string` is required, but a later require took `string`: its full name still names it. */
    fun testARequiredStdlibNamespaceWhoseShortNameIsTakenIsOfferedByItsFullName() {
        val text = completed("(ns app.main\n  (:require phel.string)\n  (:require app.string))\n(phel.string/upper-ca<caret>)\n")

        assertTrue(text, text.contains("(phel.string/upper-case)"))
        assertEquals("no second require: $text", 1, Regex("\\(:require phel\\.string").findAll(text).count())
    }

    fun testAFreeShortNameIsStillTheRegistrySpelling() {
        val text = completed("(ns app.main)\n(string/upper-ca<caret>)\n")

        assertTrue(text, text.contains("(string/upper-case)"))
        assertTrue(text, text.contains("(:require phel.string)"))
    }

    fun testAnAliasOfCoreLeavesItsFunctionsBare() {
        for (namespace in listOf("phel.core", "clojure.core", "clojure.set")) {
            myFixture.configureByText("alias.phel", "(ns app.main\n  (:require $namespace :as c))\n(ma<caret>)\n")
            myFixture.completeBasic()

            assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "map")
        }
    }

    fun testADiscardedRequireDoesNotCount() {
        val text = completed("(ns app.main\n  (:require #_phel.string phel.walk))\n(string/upper-ca<caret>)\n")

        assertTrue(text, text.contains("(string/upper-case)"))
        assertTrue(text, text.contains("(:require phel.string)"))
    }

    fun testARequireByTheClojureNameCounts() {
        val text = completed("(ns app.main\n  (:require clojure.string))\n(string/upper-ca<caret>)\n")

        assertTrue(text, text.contains("(string/upper-case)"))
        assertEquals(text, 1, Regex(":require").findAll(text).count())
    }

    fun testARequireByTheClojureNameWhoseShortNameIsTakenCounts() {
        val text = completed("(ns app.main\n  (:require clojure.string)\n  (:require app.string))\n(phel.string/upper-ca<caret>)\n")

        assertTrue(text, text.contains("(phel.string/upper-case)"))
        assertEquals(text, 2, Regex(":require").findAll(text).count())
    }

    // What completion now writes must be accepted.

    private fun configured(source: String): PhelFile {
        val file = myFixture.configureByText("full_name.phel", source) as PhelFile
        PhelProjectSymbolIndex.getInstance(project).refreshFileFromPsi(file)
        return file
    }

    fun testAStdlibCallByFullNameIsChecked() {
        val file = configured(
            "(ns app.main\n  (:require phel.string)\n  (:require app.string))\n(phel.string/upper-case \"a\")\n(phel.string/nope \"a\")\n"
        )

        assertEmpty(PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "phel.string/upper-case")))
        assertEquals(
            listOf("Cannot resolve function 'nope' in namespace 'phel.string'"),
            PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "phel.string/nope")).map { it.message },
        )
    }

    fun testAStdlibCallByFullNameIsNotReportedByTheHighlighter() {
        configured("(ns app.main\n  (:require phel.string)\n  (:require app.string))\n(phel.string/upper-case \"a\")\n")

        val problems = myFixture.doHighlighting().filter { it.severity >= HighlightSeverity.WARNING }.mapNotNull { it.description }
        assertEmpty(problems.filter { "phel.string" in it || "upper-case" in it })
    }

    fun testAStdlibCallByFullNameShowsItsDocumentation() {
        val file = configured("(ns app.main\n  (:require phel.string))\n(phel.string/upper-case \"a\")\n")
        val symbol = symbolAtLast(file, "phel.string/upper-case")

        val doc = PhelSymbolDocumentationResolver().resolveDocumentation(symbol, symbol).orEmpty()
        assertTrue(doc, doc.contains("Converts string to all upper-case."))
    }

    /** A subnamespace's registry name keeps its middle segment: `schema.coercer/coerce`, not `coercer/coerce`. */
    fun testAnAliasedStdlibSubnamespaceIsChecked() {
        val file = configured("(ns app.main\n  (:require phel.schema.coercer :as c))\n(c/coerce 1 2)\n(c/nope 1)\n")

        assertEmpty(PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "c/coerce")))
        assertEquals(
            listOf("Cannot resolve function 'nope' in namespace 'c'"),
            PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "c/nope")).map { it.message },
        )
    }

    /** Phel knows `phel.schema.coercer` as `coercer`. */
    fun testAStdlibSubnamespaceIsOfferedUnderItsLastPart() {
        val text = completed("(ns app.main)\n(coercer/coer<caret>)\n")

        assertTrue(text, text.contains("(coercer/coerce)"))
        assertTrue(text, text.contains("(:require phel.schema.coercer)"))
    }

    fun testARequiredStdlibSubnamespaceIsOfferedWithoutAnotherRequire() {
        val text = completed("(ns app.main\n  (:require phel.schema.coercer))\n(coercer/coer<caret>)\n")

        assertTrue(text, text.contains("(coercer/coerce)"))
        assertEquals(text, 1, Regex(":require").findAll(text).count())
    }

    /** `schema.coercer/coerce` does not compile, with or without a require. */
    fun testTheRegistrySpellingOfASubnamespaceIsNotOffered() {
        myFixture.configureByText("sub_registry.phel", "(ns app.main)\n(schema.<caret>)\n")
        myFixture.completeBasic()

        assertDoesntContain(myFixture.lookupElementStrings.orEmpty(), "schema.coercer/coerce")
    }

    fun testAnAliasedStdlibSubnamespaceIsOfferedUnderItsAlias() {
        myFixture.configureByText("sub_alias.phel", "(ns app.main\n  (:require phel.schema.coercer :as c))\n(c/<caret>)\n")
        myFixture.completeBasic()

        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "c/coerce", "c/conform")
    }

    fun testAcceptingAnAliasedStdlibSubnamespaceAddsNoRequire() {
        val text = completed("(ns app.main\n  (:require phel.schema.coercer :as c))\n(c/coer<caret>)\n")

        assertTrue(text, text.contains("(c/coerce)"))
        assertEquals(text, 1, Regex(":require").findAll(text).count())
    }

    /** `clojure.set` stands for core. */
    fun testAnAliasOfClojureSetLeavesTheCoreFunctionsBare() {
        val requires = "(ns app.main\n  (:require clojure.set :as set))\n"

        myFixture.configureByText("clojure_set.phel", "$requires(map<caret>)\n")
        myFixture.completeBasic()
        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "map", "mapcat")

        assertTrue(completed("$requires(set/map<caret>)\n").endsWith("(set/map)\n"))
        assertEmpty(myFixture.lookupElementStrings.orEmpty())
    }
}
