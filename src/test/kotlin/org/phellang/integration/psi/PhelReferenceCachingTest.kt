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

        replace(file, "(defn helper [x] x)", "(defn renamed [x] x)")

        assertNull(
            "the definition is gone, so the cached target must have gone with it",
            symbolNamed(file, "helper").reference?.resolve(),
        )
    }

    fun testAnEditOfAnotherFormKeepsTheReference() {
        val file = myFixture.configureByText(
            "elsewhere.phel", "(ns app.elsewhere)\n(defn helper [x] x)\n(defn caller [] (helper 1))\n"
        ) as PhelFile
        val usage = symbolNamed(file, "helper")
        val reference = usage.reference

        replace(file, "[x] x", "[x] (inc x)")

        assertSame(usage, symbolNamed(file, "helper"))
        assertSame(reference, usage.reference)
    }

    /** The symbol stays the same element, only the word before it changes. */
    fun testADefinitionThatTurnsIntoAUseLeadsToTheDefinition() {
        val file = myFixture.configureByText(
            "turns.phel", "(ns app.turns)\n(def total 1)\n(println total)\n(def- total 2)\n"
        ) as PhelFile
        val symbol = symbolNamed(file, "total")
        assertNull("a definition with several usages lets the user choose", symbol.reference?.resolve())

        replace(file, "def- total", "inc total")

        assertSame(symbol, symbolNamed(file, "total"))
        val definition = PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).first { it.text == "total" }
        assertSame(definition, symbol.reference?.resolve())
    }

    fun testTheRangeFollowsTheTextOfTheSymbol() {
        val file = myFixture.configureByText("range.phel", "(ns app.range)\n(str/join \",\" [1])\n") as PhelFile
        val symbol = symbolNamed(file, "str/join")
        assertEquals("join", symbol.reference?.canonicalText)

        replace(file, "str/", "strings/")

        assertSame(symbol, symbolNamed(file, "strings/join"))
        assertEquals("join", symbol.reference?.canonicalText)
    }

    private fun replace(file: PhelFile, old: String, new: String) {
        val documents = PsiDocumentManager.getInstance(project)
        val document = documents.getDocument(file)!!
        val start = document.text.indexOf(old)

        WriteCommandAction.runWriteCommandAction(project) { document.replaceString(start, start + old.length, new) }
        documents.commitDocument(document)
    }
}
