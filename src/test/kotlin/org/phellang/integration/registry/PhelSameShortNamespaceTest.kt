package org.phellang.integration.registry

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import org.phellang.annotator.validators.PhelFunctionReferenceValidator
import org.phellang.annotator.validators.PhelReferSymbolValidator
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver
import org.phellang.indexing.PhelProjectSymbols
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.inspection.PhelArityMismatchInspection
import org.phellang.language.psi.files.PhelFile

/** `app.util` and `lib.util` share a last segment but are two namespaces. */
class PhelSameShortNamespaceTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    override fun setUp() {
        super.setUp()
        // app.util first, so a lookup that merges the two namespaces finds app.util's entries first.
        myFixture.addFileToProject(
            "src/app/util.phel",
            "(ns app.util)\n(defn helper \"App helper.\" [x] x)\n(defn only-in-app [] 1)\n",
        )
        myFixture.addFileToProject(
            "src/lib/util.phel",
            "(ns lib.util)\n(defn helper \"Lib helper.\" [a b c] a)\n(defn count [a b] a)\n",
        )
        // Shares its short name with phel.string, whose registry entries are keyed by `string`.
        myFixture.addFileToProject(
            "src/app/string.phel",
            "(ns app.string)\n(defn join \"App join.\" [a b] a)\n",
        )
    }

    private fun main(source: String): PhelFile =
        myFixture.configureByText("main${fileIndex++}.phel", source) as PhelFile

    fun testEachNamespaceKeepsItsOwnSymbols() {
        val index = PhelProjectSymbols.of(project)

        assertSameElements(index.symbolsInNamespace("app.util").map { it.name }, "helper", "only-in-app")
        assertSameElements(index.symbolsInNamespace("lib.util").map { it.name }, "helper", "count")
        assertEmpty("a short name is no namespace", index.symbolsInNamespace("util"))
    }

    fun testABackslashNamespaceIsTheSameNamespace() {
        val index = PhelProjectSymbols.of(project)

        assertEquals("Lib helper.", index.findInNamespace("lib\\util", "helper")?.docstring)
    }

    fun testRenamingTheNamespaceMovesItsSymbols() {
        val file = main("(ns old.place)\n(defn moved [] 1)\n")
        val documentManager = PsiDocumentManager.getInstance(project)
        val document = documentManager.getDocument(file)!!
        WriteCommandAction.runWriteCommandAction(project) { document.replaceString(4, 13, "new.place") }
        documentManager.commitDocument(document)

        val index = PhelProjectSymbols.of(project)
        assertEmpty(index.symbolsInNamespace("old.place"))
        assertEquals(listOf("moved"), index.symbolsInNamespace("new.place").map { it.name })
    }

    fun testAReferIsCheckedAgainstTheNamespaceItNames() {
        val file = main("(ns app.main\n  (:require lib.util :refer [helper only-in-app]))\n")

        assertEmpty(PhelReferSymbolValidator.validateReferSymbol(symbolAtLast(file, "helper")))
        assertEquals(
            listOf("Cannot resolve 'only-in-app' in namespace 'lib.util'"),
            PhelReferSymbolValidator.validateReferSymbol(symbolAtLast(file, "only-in-app")).map { it.message },
        )
    }

    /** `phel.string` has a `split`; `app.string` does not. */
    fun testAReferFromAProjectNamespaceIsNotSatisfiedByTheStdlib() {
        val file = main("(ns app.main\n  (:require app.string :refer [join split]))\n")

        assertEmpty(PhelReferSymbolValidator.validateReferSymbol(symbolAtLast(file, "join")))
        assertEquals(
            listOf("Cannot resolve 'split' in namespace 'app.string'"),
            PhelReferSymbolValidator.validateReferSymbol(symbolAtLast(file, "split")).map { it.message },
        )
    }

    fun testReferCompletionOfAProjectNamespaceLeavesTheStdlibOut() {
        myFixture.configureByText("string_refer.phel", "(ns app.main\n  (:require app.string :refer [<caret>]))\n")
        myFixture.completeBasic()

        assertEquals(listOf("join"), myFixture.lookupElementStrings)
    }

    fun testReferCompletionOffersOnlyTheNamedNamespace() {
        myFixture.configureByText("refer_completion.phel", "(ns app.main\n  (:require lib.util :refer [<caret>]))\n")
        myFixture.completeBasic()

        val offered = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(offered, "helper", "count")
        assertDoesntContain(offered, "only-in-app")
    }

    fun testAReferIsCheckedAgainstItsOwnSpecInAClauseOfSeveral() {
        val file = main("(ns app.main\n  (:require app.util :as u lib.util :refer [count]))\n")

        assertEmpty(PhelReferSymbolValidator.validateReferSymbol(symbolAtLast(file, "count")))
    }

    fun testAReferInAVectorSpecIsChecked() {
        val file = main("(ns app.main\n  (:require [lib.util :refer [helper only-in-app]]))\n")

        assertEmpty(PhelReferSymbolValidator.validateReferSymbol(symbolAtLast(file, "helper")))
        assertEquals(
            listOf("Cannot resolve 'only-in-app' in namespace 'lib.util'"),
            PhelReferSymbolValidator.validateReferSymbol(symbolAtLast(file, "only-in-app")).map { it.message },
        )
    }

    private fun highlightingProblems(source: String): List<String> {
        main(source)
        return myFixture.doHighlighting()
            .filter { it.severity >= HighlightSeverity.WARNING }
            .mapNotNull { it.description }
    }

    /** Completion writes a full name when the short one is taken. */
    fun testAFullyQualifiedCallIntoARequiredNamespaceIsNotReported() {
        val problems = highlightingProblems("(ns app.main\n  (:require app.util lib.util))\n(app.util/helper 1)\n")

        assertEmpty(problems.filter { "app.util" in it })
    }

    fun testAFullyQualifiedCallIntoAnUnrequiredNamespaceIsReportedAsNotImported() {
        val problems = highlightingProblems("(ns app.main)\n(app.util/helper 1)\n")

        assertContainsElements(problems, "Namespace 'app.util' is not imported")
    }

    fun testAnAliasedCallIsCheckedAgainstTheAliasedNamespace() {
        val file = main("(ns app.main\n  (:require lib.util :as l))\n(l/helper 1 2 3)\n(l/only-in-app)\n")

        assertEmpty(PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "l/helper")))
        assertEquals(
            listOf("Cannot resolve function 'only-in-app' in namespace 'l'"),
            PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "l/only-in-app")).map { it.message },
        )
    }

    fun testAnAliasedCallIntoAProjectNamespaceIsNotSatisfiedByTheStdlib() {
        val file = main("(ns app.main\n  (:require app.string :as s))\n(s/join 1 2)\n(s/split \"a\" \",\")\n")

        assertEmpty(PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "s/join")))
        assertEquals(
            listOf("Cannot resolve function 'split' in namespace 's'"),
            PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "s/split")).map { it.message },
        )
    }

    fun testADefaultAliasIsCheckedAgainstItsNamespace() {
        val file = main("(ns app.main\n  (:require lib.util))\n(util/only-in-app)\n")

        assertEquals(
            listOf("Cannot resolve function 'only-in-app' in namespace 'util'"),
            PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "util/only-in-app")).map { it.message },
        )
    }

    /** The namespace is what is wrong, and the namespace validator says so. */
    fun testACallThroughTheAliasOfAMissingNamespaceIsLeftToTheNamespaceValidator() {
        val file = main("(ns app.main\n  (:require gone.string :as s))\n(s/nope 1)\n")

        assertEmpty(PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "s/nope")))
    }

    /** Excluded files are not indexed, so the plugin cannot tell which functions the namespace has. */
    fun testACallIntoAVendorNamespaceThePluginDoesNotListIsNotReported() =
        withExcludedPhelFile("newer.phel", "(ns phel.newer)\n(defn go [] 1)\n") {
            val file = main("(ns app.main\n  (:require phel.newer :as n))\n(n/go)\n")

            assertEmpty(PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, "n/go")))
        }

    fun testAliasCompletionOffersOnlyTheAliasedNamespace() {
        myFixture.configureByText("alias_completion.phel", "(ns app.main\n  (:require lib.util :as l))\n(l/<caret>)\n")
        myFixture.completeBasic()

        val offered = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(offered, "l/helper", "l/count")
        assertDoesntContain(offered, "l/only-in-app")
    }

    /** `util` is `lib.util`'s, so a plain `(:require app.util)` would not compile. */
    fun testANamesakeOfARequiredNamespaceIsRequiredUnderAnAliasOfItsOwn() {
        myFixture.configureByText(
            "namesake_completion.phel",
            "(ns app.main\n  (:require lib.util))\n(app-util/only<caret>)\n",
        )
        myFixture.completeBasic()

        val text = myFixture.file.text
        assertTrue(text, text.contains("(app-util/only-in-app)"))
        assertTrue(text, text.contains("(:require app.util :as app-util)"))
        assertTrue(text, text.contains("(:require lib.util)"))
    }

    /** Before Phel 1.0, which does not compile this, `u` was `lib.util`'s. */
    fun testAnAliasTakenOverByALaterRequireIsNotOffered() {
        myFixture.configureByText(
            "retaken_alias.phel",
            "(ns app.main\n  (:require app.util :as u)\n  (:require lib.util :as u))\n(u/<caret>)\n",
        )
        myFixture.completeBasic()

        val offered = myFixture.lookupElementStrings.orEmpty()
        assertDoesntContain(offered, "u/only-in-app")
        assertEquals(offered.toString(), 1, offered.count { it == "u/helper" })
    }

    fun testStdlibCompletionUnderAProjectAliasLeavesTheStdlibOut() {
        myFixture.configureByText("project_alias.phel", "(ns app.main\n  (:require app.string :as s))\n(s/<caret>)\n")
        myFixture.completeBasic()

        val offered = myFixture.lookupElementStrings
        if (offered == null) {
            assertTrue("the sole candidate was inserted", myFixture.file.text.contains("(s/join)"))
        } else {
            assertDoesntContain(offered, "s/split")
            assertEquals(offered.toString(), 1, offered.count { it == "s/join" })
        }
    }

    /** `app.string :as s` leaves the name `string` free for `phel.string`, which still has to be required. */
    fun testStdlibCompletionNextToAnAliasedNamesakeRequiresTheStdlib() {
        myFixture.configureByText("aliased_namesake.phel", "(ns app.main\n  (:require app.string :as s))\n(string/upper-ca<caret>)\n")
        myFixture.completeBasic()

        assertTrue(myFixture.file.text, myFixture.file.text.contains("(string/upper-case)"))
        assertTrue(myFixture.file.text, myFixture.file.text.contains("(:require phel.string)"))
    }

    /** Phel deprecated the backslash, so a require the plugin adds never has one. */
    fun testCompletionRequiresANamespaceWithDotsHoweverItsFileSpellsIt() {
        myFixture.addFileToProject("src/tools/paint.phel", "(ns tools\\paint)\n(defn brush [] 1)\n")
        myFixture.configureByText("dotted_completion.phel", "(ns app.main)\n(paint/bru<caret>)\n")
        myFixture.completeBasic()

        assertTrue(myFixture.file.text, myFixture.file.text.contains("(paint/brush)"))
        assertTrue(myFixture.file.text, myFixture.file.text.contains("(:require tools.paint)"))
    }

    fun testTheImportQuickFixRequiresANamespaceWithDots() {
        myFixture.addFileToProject("src/tools/paint.phel", "(ns tools\\paint)\n(defn brush [] 1)\n")
        myFixture.configureByText("dotted_import.phel", "(ns app.main)\n(tools\\paint/bru<caret>sh)\n")

        myFixture.launchAction(myFixture.findSingleIntention("Import 'tools.paint'"))

        myFixture.checkResult("(ns app.main\n  (:require tools.paint))\n(tools\\paint/brush)\n")
    }

    /** `core/` alone means nothing to Phel. */
    fun testANamespaceWhoseLastPartIsCoreIsRequiredToo() {
        myFixture.addFileToProject("src/shop/core.phel", "(ns shop.core)\n(defn open-shop [] 1)\n")
        myFixture.configureByText("core_of_a_project.phel", "(ns app.main)\n(core/open-<caret>)\n")
        myFixture.completeBasic()

        myFixture.checkResult("(ns app.main\n  (:require shop.core))\n(core/open-shop)\n")
    }

    /** For the compiler `php/render` is a function of PHP, even with a `(:require app.php)`. */
    fun testANamespaceWhoseLastPartIsPhpIsNotOfferedAsPhp() {
        myFixture.addFileToProject("src/app/php.phel", "(ns app.php)\n(defn render [] 1)\n")

        myFixture.configureByText("php_of_a_project.phel", "(ns app.main)\n(app-php/ren<caret>)\n")
        myFixture.completeBasic()
        myFixture.checkResult("(ns app.main\n  (:require app.php :as app-php))\n(app-php/render)\n")

        myFixture.configureByText("required_php.phel", "(ns app.main\n  (:require app.php))\n(app.php/ren<caret>)\n")
        myFixture.completeBasic()
        myFixture.checkResult("(ns app.main\n  (:require app.php))\n(app.php/render)\n")
    }

    fun testAnotherNamespaceWithTheCurrentShortNameIsOffered() {
        myFixture.configureByText("x_util.phel", "(ns x.util)\n(util/only<caret>)\n")
        myFixture.completeBasic()

        assertTrue(myFixture.file.text, myFixture.file.text.contains("(util/only-in-app)"))
    }

    private fun arityWarnings(source: String): List<String> {
        val file = main(source)
        return problemsIn(file, PhelArityMismatchInspection()).map { it.descriptionTemplate }
    }

    /** `count` takes one argument in core; `l/count` is lib.util's, which takes two. */
    fun testAnAliasedCallUsesTheAliasedNamespacesArity() {
        assertEmpty(arityWarnings("(ns app.main\n  (:require lib.util :as l))\n(l/count 1 2)\n(l/helper 1 2 3)\n"))
    }

    fun testAnAliasedCallWithTheWrongArityIsFlagged() {
        val warnings = arityWarnings("(ns app.main\n  (:require lib.util :as l))\n(l/helper 1)\n")

        assertEquals(warnings.toString(), 1, warnings.size)
        assertTrue(warnings.toString(), warnings.single().contains("'l/helper'"))
    }

    fun testADefaultAliasUsesItsNamespacesArity() {
        assertEmpty(arityWarnings("(ns app.main\n  (:require lib.util))\n(util/helper 1 2 3)\n"))
    }

    fun testAFullyQualifiedCallUsesThatNamespacesArity() {
        assertEmpty(arityWarnings("(ns app.main\n  (:require lib.util))\n(lib.util/helper 1 2 3)\n(app.util/helper 1)\n"))
    }

    /** `app.string/join` takes two; `phel.string/join` takes one or two. */
    fun testAStdlibAliasedCallUsesTheStdlibsArity() {
        assertEmpty(arityWarnings("(ns app.main\n  (:require phel.string :as s))\n(s/join [\"a\"])\n(s/join \",\" [\"a\"])\n"))
    }

    fun testAStdlibAliasedCallWithTheWrongArityIsFlagged() {
        val warnings = arityWarnings("(ns app.main\n  (:require phel.string :as s))\n(s/join)\n")

        assertEquals(warnings.toString(), 1, warnings.size)
        assertTrue(warnings.toString(), warnings.single().contains("'s/join'"))
    }

    fun testCommonQualifiedStdlibCallsAreNotFlagged() {
        val source = """
            (ns app.main
              (:require phel.string :as s)
              (:require phel.json))
            (defn run [x]
              (s/split "a,b" ",")
              (s/split "a,b" "," 2)
              (s/trim " a ")
              (s/replace "a" "a" "b")
              (s/starts-with? "ab" "a")
              (s/upper-case "a")
              (s/blank? "")
              (json/encode {:a 1})
              (json/decode "{}")
              (core/count x))
        """.trimIndent() + "\n"

        assertEmpty(arityWarnings(source))
    }

    fun testAQualifiedCallToAMissingNameTakesNoOtherNamespacesArity() {
        assertEmpty(arityWarnings("(ns app.main\n  (:require lib.util :as l))\n(l/only-in-app 1)\n"))
    }

    private fun hover(file: PhelFile, needle: String): String {
        val symbol = symbolAtLast(file, needle)
        return PhelSymbolDocumentationResolver().resolveDocumentation(symbol, symbol).orEmpty()
    }

    fun testHoverOnAReferredNameShowsTheReferringNamespacesDocs() {
        val file = main("(ns app.main\n  (:require lib.util :refer [helper]))\n(helper 1 2 3)\n")

        val doc = hover(file, "helper")
        assertTrue(doc, doc.contains("Lib helper."))
    }

    fun testHoverInsideTheReferVectorShowsTheNamedNamespacesDocs() {
        val file = main("(ns app.main\n  (:require lib.util :refer [helper]))\n")

        val doc = hover(file, "helper")
        assertTrue(doc, doc.contains("Lib helper."))
    }

    fun testHoverOnAnAliasedNameShowsTheAliasedNamespacesDocs() {
        val file = main("(ns app.main\n  (:require lib.util :as l))\n(l/helper 1 2 3)\n")

        val doc = hover(file, "l/helper")
        assertTrue(doc, doc.contains("Lib helper."))
    }

    fun testHoverOnAnAliasedProjectNameShowsItsOwnDocsNotTheStdlibs() {
        val file = main("(ns app.main\n  (:require app.string :as s))\n(s/join 1 2)\n")

        val doc = hover(file, "s/join")
        assertTrue(doc, doc.contains("App join."))
        assertFalse(doc, doc.contains("Joins the elements of coll"))
    }

    /** `json` is `phel.string` here, which has no `encode`. */
    fun testHoverThroughAnAliasDoesNotShowTheNamespaceTheAliasIsNamedLike() {
        val file = main("(ns app.main\n  (:require phel.string :as json))\n(json/encode 1)\n")

        val doc = hover(file, "json/encode")
        assertFalse(doc, doc.contains("Encodes a Phel value to a JSON string"))
    }

    fun testHoverInsideAProjectReferVectorShowsItsOwnDocsNotTheStdlibs() {
        val file = main("(ns app.main\n  (:require app.string :refer [join]))\n")

        val doc = hover(file, "join")
        assertTrue(doc, doc.contains("App join."))
        assertFalse(doc, doc.contains("Joins the elements of coll"))
    }

    fun testHoverInTheSameNamespaceShowsItsOwnDocs() {
        val file = main("(ns lib.util)\n(defn g [] (helper 1 2 3))\n")

        val doc = hover(file, "helper")
        assertTrue(doc, doc.contains("Lib helper."))
    }
}
