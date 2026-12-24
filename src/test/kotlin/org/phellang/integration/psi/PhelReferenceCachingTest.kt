package org.phellang.integration.psi

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

/** `ResolveCache` keys on the reference instance, so `getReference()` must return the same one every time. */
class PhelReferenceCachingTest : PhelIntegrationTestCase() {

    private fun symbolNamed(file: PhelFile, name: String): PhelSymbol =
        PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).last { it.text == name }

    fun testTheSameElementKeepsTheSameReference() {
        val file = myFixture.configureByText(
            "caching.phel", "(ns app\\caching)\n(defn helper [x] x)\n(defn caller [] (helper 1))\n"
        ) as PhelFile
        val usage = symbolNamed(file, "helper")

        assertSame("a fresh reference per call leaves ResolveCache permanently cold", usage.reference, usage.reference)
    }

    fun testResolutionIsStableAcrossRepeatedCalls() {
        val file = myFixture.configureByText(
            "stable.phel", "(ns app\\stable)\n(defn helper [x] x)\n(defn caller [] (helper 1))\n"
        ) as PhelFile
        val usage = symbolNamed(file, "helper")

        val first = usage.reference?.resolve()
        val second = usage.reference?.resolve()

        assertNotNull("the usage should resolve to its definition", first)
        assertSame(first, second)
    }

    fun testEditingInvalidatesTheCachedResolution() {
        val file = myFixture.configureByText(
            "invalidate.phel", "(ns app\\invalidate)\n(defn helper [x] x)\n(defn caller [] (helper 1))\n"
        ) as PhelFile

        assertNotNull("precondition: resolves before the edit", symbolNamed(file, "helper").reference?.resolve())

        val documentManager = PsiDocumentManager.getInstance(project)
        WriteCommandAction.runWriteCommandAction(project) {
            val document = documentManager.getDocument(file)!!
            document.setText(document.text.replace("(defn helper [x] x)", "(defn renamed [x] x)"))
            documentManager.commitDocument(document)
        }

        assertNull(
            "the definition is gone, so the cached target must have gone with it",
            symbolNamed(file, "helper").reference?.resolve(),
        )
    }
}
