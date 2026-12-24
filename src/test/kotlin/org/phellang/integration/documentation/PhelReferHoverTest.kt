package org.phellang.integration.documentation

import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

class PhelReferHoverTest : PhelIntegrationTestCase() {

    private fun hoverAtLast(source: String, needle: String): String {
        val file = myFixture.configureByText("refer_hover.phel", source) as PhelFile
        val offset = file.text.lastIndexOf(needle)
        val symbol = PsiTreeUtil.findElementOfClassAtOffset(file, offset, PhelSymbol::class.java, false)!!

        val html = PhelSymbolDocumentationResolver().resolveDocumentation(symbol, symbol).orEmpty()
        return StringUtil.unescapeXmlEntities(html.replace(Regex("<[^>]*>"), " ")).replace(Regex("\\s+"), " ").trim()
    }

    fun testAReferredStandardLibraryFunctionShowsItsDocumentation() {
        val doc = hoverAtLast("(ns my\\app\n  (:require phel.string :refer [join]))\n(defn f [] (join \",\" [1 2]))\n", "join")

        assertTrue("expected string/join's summary, got: $doc", doc.contains("Joins the elements of coll"))
    }

    /** `xhover.string` shares a short name with `phel.string`, and is another namespace. */
    fun testAReferredProjectFunctionShowsItsOwnDocumentation() {
        myFixture.addFileToProject(
            "src/xhover/string.phel", "(ns xhover.string)\n(defn join \"Project join.\" [a b] a)\n"
        )

        val doc = hoverAtLast("(ns my\\app\n  (:require xhover.string :refer [join]))\n(defn f [] (join 1 2))\n", "join")

        assertTrue("expected the project docstring, got: $doc", doc.contains("Project join."))
        assertFalse("not phel.string's docs: $doc", doc.contains("Joins the elements of coll"))
    }

    fun testAReferredProjectFunctionNamedLikeACoreOneShowsItsOwnDocumentation() {
        myFixture.addFileToProject(
            "src/xhover/tools.phel", "(ns xhover.tools)\n(defn update \"Project update.\" [a] a)\n"
        )

        val doc = hoverAtLast("(ns my.app\n  (:require xhover.tools :refer [update]))\n(defn f [] (update 1))\n", "update")

        assertTrue("expected the project docstring, got: $doc", doc.contains("Project update."))
    }

    fun testAPrivateFunctionHidesTheReferredAndTheCoreOneOfItsName() {
        val requires = mapOf("join" to "\n  (:require phel.string :refer [join])", "map" to "")

        for ((name, require) in requires) {
            val doc = hoverAtLast(
                "(ns my.app$require)\n(defn- $name \"For this namespace.\" [a b] a)\n(defn f [] ($name 1 2))\n", name
            )

            assertTrue("$name: $doc", doc.startsWith("app/$name ($name a b) For this namespace."))
        }
    }

    fun testAPrivateFunctionOfAnotherFileOfTheNamespaceShowsItsDocumentation() {
        myFixture.addFileToProject("src/xhover/more.phel", "(in-ns xhover.main)\n(defn- hidden \"In more.\" [a] a)\n")

        val doc = hoverAtLast("(ns xhover.main)\n(defn f [] (hidden 1))\n", "hidden")

        assertTrue(doc, doc.startsWith("main/hidden (hidden a) In more."))
    }

    fun testADeclaredFunctionShowsTheDocumentationOfItsDefinition() {
        val source = "(ns my.app)\n(declare count)\n(defn f [] (count 1 2))\n(defn count \"Mine.\" [a b] a)\n"

        val doc = hoverAtLast(source, "count 1 2")

        assertTrue(doc, doc.startsWith("app/count (count a b) Mine."))
    }

    fun testAFunctionInACommentHidesNothing() {
        val doc = hoverAtLast("(ns my.app)\n(comment (defn- map \"Not me.\" [a] a))\n(defn f [] (map inc []))\n", "map")

        assertFalse(doc, doc.contains("Not me."))
        assertTrue(doc, doc.contains("(map f"))
    }

    /** Phel warns that the file's `update` replaces the referred one, and calls the file's. */
    fun testAFunctionOfTheFileHidesTheReferredOneOfItsName() {
        myFixture.addFileToProject(
            "src/xhover/tools.phel", "(ns xhover.tools)\n(defn update \"Project update.\" [a] a)\n"
        )
        val source = "(ns my.app\n  (:require xhover.tools :refer [update]))\n" +
            "(defn update \"The file's update.\" [a b] a)\n(defn f [] (update 1 2))\n"
        myFixture.configureByText("refer_hover.phel", source)

        val doc = hoverAtLast(source, "update")

        assertTrue("expected the file's docstring, got: $doc", doc.contains("The file's update."))
    }
}
