package org.phellang.integration.registry

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.vfs.newvfs.events.VFileContentChangeEvent
import com.intellij.openapi.vfs.newvfs.events.VFileDeleteEvent
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.PlatformTestUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile
import org.phellang.indexing.PhelFileChangeListener
import org.phellang.indexing.PhelProjectSymbolIndex

/**
 * VFS_CHANGES is an application-level topic, so the listener sees `.phel` events for files anywhere
 * on disk. Only files that belong to this project's content may feed its symbol index; a `.phel`
 * file elsewhere must not leak into completion or go-to-definition.
 */
class PhelFileChangeListenerTest : PhelIntegrationTestCase() {

    private fun listener() = PhelFileChangeListener(project)

    private fun <T> read(block: () -> T): T =
        ApplicationManager.getApplication().runReadAction<T> { block() }

    fun testInProjectPhelFileIsIndexed() {
        val file = myFixture.addFileToProject("src/a.phel", "(ns app\\a)\n(defn foo [] 1)\n") as PhelFile
        val vf = file.virtualFile

        assertTrue(read { listener().shouldIndex(vf) })
    }

    fun testPhelFileOutsideProjectContentIsExcluded() {
        // Not attached to any content root — stands in for a .phel file in another project or a
        // temp/scratch directory that VFS_CHANGES still delivers.
        val foreign = LightVirtualFile("foreign.phel", "(ns other)\n(defn bar [] 1)\n")

        assertFalse(read { listener().shouldIndex(foreign) })
    }

    fun testNonPhelFileInProjectIsExcluded() {
        val vf = myFixture.addFileToProject("src/notes.txt", "not phel").virtualFile

        assertFalse(read { listener().shouldIndex(vf) })
    }

    fun testAChangedFileIsIndexedAndADeletedOneIsForgotten() {
        val file = myFixture.addFileToProject("src/heard.phel", "(ns app.heard)\n(defn greet [] 1)\n").virtualFile
        val index = PhelProjectSymbolIndex.getInstance(project)
        // Built and then emptied, so only the listener can fill it.
        index.getAllSymbols()
        index.clear()

        listener().after(listOf(VFileContentChangeEvent(null, file, 0, 1)))
        PlatformTestUtil.waitWithEventsDispatching(
            "the changed file was not indexed", { index.findInNamespace("app.heard", "greet") != null }, 10,
        )

        listener().after(listOf(VFileDeleteEvent(null, file)))
        assertNull(index.findInNamespace("app.heard", "greet"))
    }
}
