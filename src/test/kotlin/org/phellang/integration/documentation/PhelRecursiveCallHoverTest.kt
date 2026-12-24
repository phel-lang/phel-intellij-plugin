package org.phellang.integration.documentation

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

class PhelRecursiveCallHoverTest : PhelIntegrationTestCase() {

    private val indexed = mutableListOf<VirtualFile>()

    private val factorial = """
        (ns my\app)
        (defn factorial
          "Calculates the factorial of n."
          [n]
          (if (<= n 1)
            1
            (* n (factorial (dec n)))))
    """.trimIndent()

    /** The light project is shared, and a later class scans what this one indexed. */
    override fun tearDown() {
        try {
            val index = project.getServiceIfCreated(PhelProjectSymbolIndex::class.java)
            indexed.forEach { file -> index?.removeFile(file) }
        } finally {
            super.tearDown()
        }
    }

    private fun hoverAtLast(source: String, needle: String): String {
        val file = myFixture.configureByText("hv.phel", source) as PhelFile
        file.virtualFile?.let { indexed += it }
        PhelProjectSymbolIndex.getInstance(project).refreshFileFromPsi(file)

        val offset = myFixture.file.text.lastIndexOf(needle)
        val symbol = PsiTreeUtil.findElementOfClassAtOffset(myFixture.file, offset, PhelSymbol::class.java, false)!!

        return PhelSymbolDocumentationResolver().resolveDocumentation(symbol, symbol).orEmpty()
            .replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
    }

    fun testRecursiveCallShowsTheFunctionDocumentation() {
        val doc = hoverAtLast(factorial, "factorial")

        assertTrue("expected the docstring, got: $doc", doc.contains("Calculates the factorial of n."))
        assertTrue("expected the signature, got: $doc", doc.contains("(factorial n)"))
    }

    fun testRecursiveCallIsNotDescribedAsAnArgument() {
        val doc = hoverAtLast(factorial, "factorial")

        assertFalse("a recursive call is a call, not an argument: $doc", doc.contains("Function Argument"))
    }

    fun testCallToASiblingDefinitionShowsItsDocumentation() {
        val source = "(ns my\\app)\n(defn helper \"Helps with x.\" [x] x)\n(defn g [] (helper 1))"

        val doc = hoverAtLast(source, "helper")

        assertTrue("expected helper's docstring, got: $doc", doc.contains("Helps with x."))
    }

    fun testCallToADefinitionNamedLikeACoreFunctionShowsItsDocumentation() {
        val source = "(ns my.app\n  (:refer-clojure :exclude [update]))\n(defn update \"Updates x.\" [x] x)\n(defn g [] (update 1))"

        val doc = hoverAtLast(source, "update")

        assertTrue("expected the file's own docstring, got: $doc", doc.contains("Updates x."))
    }

    fun testParameterStillReadsAsAnArgument() {
        val doc = hoverAtLast(factorial, "n 1")

        assertTrue("a parameter is still an argument: $doc", doc.contains("Function Argument"))
    }

    fun testLetBindingStillReadsAsALetBinding() {
        val source = "(ns my\\app)\n(defn f [] (let [total 1] (+ total total)))"

        val doc = hoverAtLast(source, "total")

        assertFalse("a let binding is not a function: $doc", doc.contains("(total"))
    }
}
