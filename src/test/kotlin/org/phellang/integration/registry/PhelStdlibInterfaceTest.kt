package org.phellang.integration.registry

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

/**
 * `phel.router`'s `Router`, the one stdlib interface.
 *
 * `api.json` lists runtime definitions, and `definterface` leaves none, so the registry never had it:
 * a struct implementing `router/Router` was reported as "Cannot resolve function 'Router'" (#350).
 */
class PhelStdlibInterfaceTest : PhelIntegrationTestCase() {

    fun testAStructMayImplementIt() {
        configured("(ns app.main\n  (:require phel.router))\n(defstruct my-router [table]\n  router/Router\n  (routes [this] table))\n")

        assertEmpty(unresolved())
    }

    fun testItResolvesThroughAnAlias() {
        configured("(ns app.main\n  (:require phel.router :as r))\n(defstruct my-router [table]\n  r/Router\n  (routes [this] table))\n")

        assertEmpty(unresolved())
    }

    fun testItCanBeReferred() {
        configured("(ns app.main\n  (:require phel.router :refer [Router]))\n(defstruct my-router [table]\n  Router\n  (routes [this] table))\n")

        assertEmpty(unresolved())
    }

    fun testAnotherNameInTheNamespaceIsStillReported() {
        configured("(ns app.main\n  (:require phel.router))\n(defstruct my-router [table]\n  router/Ruoter\n  (routes [this] table))\n")

        assertEquals(listOf("Cannot resolve function 'Ruoter' in namespace 'router'"), unresolved())
    }

    fun testCompletionOffersIt() {
        myFixture.configureByText(
            "implements.phel",
            "(ns app.main\n  (:require phel.router :as r))\n(defstruct my-router [table]\n  r/<caret>)\n",
        )
        myFixture.completeBasic()

        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "r/Router", "r/SymfonyRouter")
    }

    fun testHoverDocumentsIt() {
        val file = configured("(ns app.main\n  (:require phel.router))\n(defstruct my-router [table]\n  router/Router)\n")
        val symbol = symbolAtLast(file, "router/Router")

        val doc = PhelSymbolDocumentationResolver().resolveDocumentation(symbol, symbol).orEmpty()
        assertTrue(doc, doc.contains("<code>match-by-path</code>"))
    }

    private fun configured(source: String): PhelFile {
        val file = myFixture.configureByText("implements.phel", source) as PhelFile
        PhelProjectSymbolIndex.getInstance(project).refreshFileFromPsi(file)
        return file
    }

    private fun symbolAtLast(file: PhelFile, needle: String): PhelSymbol =
        PsiTreeUtil.findElementOfClassAtOffset(file, file.text.lastIndexOf(needle), PhelSymbol::class.java, false)!!

    private fun unresolved(): List<String> = myFixture.doHighlighting()
        .filter { it.severity >= HighlightSeverity.WARNING }
        .mapNotNull { it.description }
        .filter { it.startsWith("Cannot resolve") }
}
