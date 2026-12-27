package org.phellang.integration.psi

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.annotator.validators.PhelNamespaceValidator
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

class PhelNamespaceFormTest : PhelIntegrationTestCase() {

    private fun phel(text: String): PhelFile = myFixture.configureByText("${getTestName(true)}.phel", text) as PhelFile

    /** `in-ns` also takes a string (`InNsSymbol.php`). */
    fun testTheNamespaceOfAFile() {
        val namespaces = mapOf(
            "(ns app.main)" to "app.main",
            "(ns app\\main)" to "app.main",
            "(in-ns app.main)\n(defn x [] 1)" to "app.main",
            "(in-ns \"app.main\")" to "app.main",
            "(ns (:require phel.string))" to null,
            "(defn x [] 1)" to null,
        )

        for ((text, namespace) in namespaces) assertEquals(text, namespace, PhelNamespaceForm.declaredNamespace(phel(text)))
    }

    private fun assertOwnNsIsBelow(otherForm: String) {
        val file = phel("$otherForm\n(ns app.main (:require phel.string :as s))\n(s/join \",\" [])\n")
        val call = PsiTreeUtil.findElementOfClassAtOffset(file, file.text.indexOf("s/join"), PhelSymbol::class.java, false)!!

        assertEquals("app.main", PhelNamespaceForm.fileNamespace(file))
        assertEquals("app.main", PhelNamespaceForm.declaredNamespace(file))
        assertEquals("phel.string", PhelNamespaceUtils.importedNamespaceFor(file, "s"))
        assertEmpty(PhelNamespaceValidator.validateNamespace(call))
    }

    fun testADiscardedNsIsSkipped() = assertOwnNsIsBelow("#_(ns old.name)")

    fun testADiscardedHeadMakesNoNsForm() {
        val file = phel("(#_ns println (:require phel.string :as s))\n(println #_ns)\n(#_println ns app.main)\n")

        assertEquals("(#_println ns app.main)", PhelNamespaceForm.findNamespaceDeclaration(file)?.text)
    }

    fun testADiscardedNameIsNotTheNamespace() {
        assertEquals("app.main", PhelNamespaceForm.fileNamespace(phel("(ns #_old.name app.main)\n")))
    }

    fun testAQuotedNsIsSkipped() = assertOwnNsIsBelow("'(ns old.name)")

    fun testANsInsideAnotherFormIsSkipped() = assertOwnNsIsBelow("(comment (ns old.name))")

    fun testTheTemplateOfAMacroGivesAnInNsFileNoNsForm() {
        val file = phel("(in-ns app.main)\n(defmacro m [name] `(ns ~name))\n")

        assertNull(PhelNamespaceForm.findNamespaceDeclaration(file))
        assertEquals("app.main", PhelNamespaceForm.fileNamespace(file))
        assertEquals("app.main", PhelNamespaceForm.declaredNamespace(file))
    }

    fun testANsInAReaderConditionalIsFound() {
        val file = phel("#?(:phel (ns app.main (:require phel.string :as s)))\n")

        assertEquals("app.main", PhelNamespaceForm.fileNamespace(file))
    }
}
