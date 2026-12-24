package org.phellang.integration.psi

import com.intellij.psi.PsiManager
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

/** The PHP plugin is not on the test classpath: these check the PSI shape and what counts as a class. */
class PhelUseClassNavigationTest : PhelIntegrationTestCase() {

    fun testDotFormUseEntryIsSingleSymbol() {
        val symbol = symbolFor(
            "(ns app\\main\n  (:use Phel.Compiler.CompilerFacade))\n",
            "Phel.Compiler.CompilerFacade"
        )
        assertEquals("Phel.Compiler.CompilerFacade", symbol.text)
        assertTrue("dot-form :use entry should be a use-class symbol", PhelNamespaceUtils.isUseClassSymbol(symbol))
    }

    fun testBackslashFormUseEntryIsSingleSymbol() {
        val symbol = symbolFor(
            "(ns app\\main\n  (:use Phel\\Compiler\\CompilerFacade))\n",
            "Phel\\Compiler\\CompilerFacade"
        )
        assertEquals("Phel\\Compiler\\CompilerFacade", symbol.text)
        assertTrue(PhelNamespaceUtils.isUseClassSymbol(symbol))
    }

    fun testBareClassUseEntryIsRecognised() {
        val symbol = symbolFor(
            "(ns app\\main\n  (:use Countable Traversable))\n",
            "Countable"
        )
        assertEquals("Countable", symbol.text)
        assertTrue(PhelNamespaceUtils.isUseClassSymbol(symbol))
    }

    fun testMultipleEntriesInOneUseClauseAllRecognised() {
        val phelFile = phelFileFor("(ns app\\main\n  (:use Countable Traversable InvalidArgumentException))\n")
        for (entry in listOf("Countable", "Traversable", "InvalidArgumentException")) {
            assertTrue(
                "$entry should be a use-class symbol",
                PhelNamespaceUtils.isUseClassSymbol(symbolIn(phelFile, entry))
            )
        }
    }

    fun testRequireNamespaceIsNotAUseClassSymbol() {
        val symbol = symbolFor(
            "(ns app\\main\n  (:require app\\util))\n",
            "app\\util"
        )
        assertFalse(":require namespace must not be treated as a :use class", PhelNamespaceUtils.isUseClassSymbol(symbol))
    }

    fun testBareUseEntryDoesNotResolveToSameNamedInFileUsage() {
        // `(:use Foo)` shares its text with `(php/new Foo)`: it must resolve to a PHP class or nothing, never there.
        val file = myFixture.addFileToProject(
            "src/useclass_main.phel",
            "(ns app\\main\n  (:use Foo))\n(defn bar [] (php/new Foo))\n"
        )
        val phelFile = PsiManager.getInstance(project).findFile(file.virtualFile) as PhelFile
        val useOffset = phelFile.text.indexOf("Foo))") // the `:use Foo` entry
        val resolved = phelFile.findReferenceAt(useOffset + 1)?.resolve()
        assertNull("(:use Foo) must not resolve to an in-file usage of Foo", resolved)
    }

    private fun symbolFor(source: String, entry: String): PhelSymbol = symbolIn(phelFileFor(source), entry)

    private fun phelFileFor(source: String): PhelFile {
        val file = myFixture.addFileToProject(
            "src/useclass_main.phel", source)
        return PsiManager.getInstance(project).findFile(file.virtualFile) as PhelFile
    }

    private fun symbolIn(phelFile: PhelFile, entry: String): PhelSymbol {
        val offset = phelFile.text.indexOf(entry)
        assertTrue("entry '$entry' not found in source", offset >= 0)
        val element = phelFile.findElementAt(offset + 1)
        return PsiTreeUtil.getParentOfType(element, PhelSymbol::class.java, false)
            ?: error("no PhelSymbol at '$entry'")
    }
}
