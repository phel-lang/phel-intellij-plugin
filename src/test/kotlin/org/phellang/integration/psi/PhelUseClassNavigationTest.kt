package org.phellang.integration.psi

import com.intellij.psi.PsiManager
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

/** The PHP plugin is not on the test classpath: these check the PSI shape and what counts as a class. */
class PhelUseClassNavigationTest : PhelIntegrationTestCase() {

    fun testEveryEntryOfAUseClauseIsAClass() {
        val entries = listOf("Phel.Compiler.CompilerFacade", "Phel\\Compiler\\CompilerConfig", "Countable", "Traversable")
        val phelFile = phelFileFor("(ns app\\main\n  (:use ${entries.joinToString(" ")}))\n")

        for (entry in entries) assertTrue(entry, PhelNamespaceUtils.isUseClassSymbol(symbolIn(phelFile, entry)))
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
