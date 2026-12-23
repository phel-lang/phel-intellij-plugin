package org.phellang.integration.inspection

import org.phellang.inspection.deprecated.PhelBackslashNamespaceInspection
import org.phellang.integration.PhelIntegrationTestCase

/** Where the released Phel 1.0.0 warns about a `\` between the parts of a name, and what it tells to write. */
class PhelBackslashNamespaceInspectionTest : PhelIntegrationTestCase() {

    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(PhelBackslashNamespaceInspection())
    }

    private fun assertConverted(source: String, expected: String) {
        myFixture.configureByText("backslash.phel", source)
        myFixture.launchAction(myFixture.findSingleIntention("Convert to dot-separated name"))

        assertEquals(expected, myFixture.file.text)
    }

    private fun reportsIn(source: String): List<String> {
        myFixture.configureByText("backslash.phel", source)

        return myFixture.doHighlighting().filter { it.description?.startsWith("Backslash") == true }.map { it.text }
    }

    fun testANamespace() {
        assertConverted("(ns my-app<caret>\\core)", "(ns my-app.core)")
        assertConverted("(ns app (:require phel<caret>\\string :as s))", "(ns app (:require phel.string :as s))")
        assertConverted("(ns app)\n(phel<caret>\\string/join \",\" xs)", "(ns app)\n(phel.string/join \",\" xs)")
    }

    fun testAClass() {
        assertConverted("(ns app (:use Phel<caret>\\Lang\\Keyword))", "(ns app (:use Phel.Lang.Keyword))")
        assertConverted("(ns app (:use \\Phel<caret>\\Lang\\Keyword))", "(ns app (:use Phel.Lang.Keyword))")
        assertConverted("(ns app (:use \\phpDocumentor<caret>\\Reflection\\DocBlock))", "(ns app (:use phpDocumentor.Reflection.DocBlock))")
        assertConverted("(ns app)\n(\\Phel\\Lang<caret>\\Keyword/create \"a\")", "(ns app)\n(Phel.Lang.Keyword/create \"a\")")
        assertConverted("(ns app)\n(try 1 (catch \\App<caret>\\Oops e 2))", "(ns app)\n(try 1 (catch App.Oops e 2))")
    }

    /** `phpDocumentor.Reflection.DocBlock` is a Phel namespace outside `(:use ...)`, so there is no fix to offer. */
    fun testAClassInALowerCaseNamespaceHasNoReplacement() {
        val source = "(ns app)\n(\\phpDocumentor\\Reflection<caret>\\DocBlock/make)"

        assertEquals(listOf("\\phpDocumentor\\Reflection\\DocBlock/make"), reportsIn(source))
        assertEmpty(myFixture.filterAvailableIntentions("Convert to dot-separated name"))
    }

    fun testWhatIsNoSeparatorIsNotReported() {
        assertEmpty(reportsIn("(ns app (:use \\DateTime))\n(\\DateTime. \"now\") \\DateTime/ATOM (catch \\Throwable e 1)"))
        assertEmpty(reportsIn("(ns app)\n'\\Foo\\Bar (defn f [^\\Phel\\Lang\\Keyword k] k) \"a\\\\b\" \\a"))
    }
}
