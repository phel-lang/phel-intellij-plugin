package org.phellang.integration.registry

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiManager
import com.intellij.testFramework.PlatformTestUtil
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.indexing.PhelPsiChangeListener
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

/**
 * The test registers the listener itself: the light project is shared and the service is disposed in tearDown,
 * so the service's own listeners may be detached.
 */
class PhelPsiChangeListenerTest : PhelIntegrationTestCase() {

    fun testEveryEditedFileIsReindexed() {
        val index = PhelProjectSymbolIndex.getInstance(project)

        val first = myFixture.addFileToProject("src/first.phel", "(ns app\\first)\n") as PhelFile
        val second = myFixture.addFileToProject("src/second.phel", "(ns app\\second)\n") as PhelFile

        // Run the lazy scan before the edits: otherwise the reads below build from disk and pass without the listener.
        index.getAllSymbols()
        index.clear()

        PsiManager.getInstance(project).addPsiTreeChangeListener(PhelPsiChangeListener(project), testRootDisposable)

        // Both edits land before the one scheduled pass.
        appendDefinitions(first to "alpha-fn", second to "beta-fn")
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue()

        assertEquals(
            "the first file's edit must survive a second file being edited in the same burst",
            listOf("first"),
            index.findByName("alpha-fn").map { it.shortNamespace },
        )
        assertEquals(
            listOf("second"),
            index.findByName("beta-fn").map { it.shortNamespace },
        )
    }

    private fun appendDefinitions(vararg edits: Pair<PhelFile, String>) {
        val documentManager = PsiDocumentManager.getInstance(project)

        WriteCommandAction.runWriteCommandAction(project) {
            for ((file, name) in edits) {
                val document = documentManager.getDocument(file)!!
                document.insertString(document.textLength, "(defn $name [] 1)\n")
                documentManager.commitDocument(document)
            }
        }
    }
}
