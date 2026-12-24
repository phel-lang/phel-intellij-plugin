package org.phellang.integration.registry

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.util.ProgressIndicatorBase
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile
import org.phellang.indexing.PhelProjectSymbolIndex

/**
 * Calls [PhelProjectSymbolIndex.indexFiles] directly: the `FilenameIndex` scan in `buildIndex` finds nothing
 * under the light test fixture.
 */
class PhelProjectSymbolIndexBuildTest : PhelIntegrationTestCase() {

    private fun index() = PhelProjectSymbolIndex.getInstance(project)

    fun testScanIndexesSymbolsFromEveryFile() {
        val a = myFixture.addFileToProject("src/a.phel", "(ns app\\a)\n(defn foo [] 1)\n") as PhelFile
        val b = myFixture.addFileToProject("src/b.phel", "(ns app\\b)\n(defn bar [] 2)\n") as PhelFile

        index().indexFiles(listOf(a, b))

        assertEquals(listOf("bar", "foo"), index().getAllSymbols().map { it.name }.sorted())
    }

    fun testReScanningTheSameFilesDoesNotDuplicate() {
        val a = myFixture.addFileToProject("src/a.phel", "(ns app\\a)\n(defn foo [] 1)\n") as PhelFile

        index().indexFiles(listOf(a))
        index().indexFiles(listOf(a))

        assertEquals("re-scanning must replace, not append", 1, index().findByName("foo").size)
    }

    fun testRefreshingTheSameFileIsIdempotent() {
        val file = myFixture.addFileToProject("src/a.phel", "(ns app\\a)\n(defn foo [] 1)\n") as PhelFile

        index().refreshFileFromPsi(file)
        index().refreshFileFromPsi(file)

        assertEquals(1, index().findByName("foo").size)
    }

    fun testScanHonorsCancellationAndLeavesFilesRescannable() {
        val a = myFixture.addFileToProject("src/a.phel", "(ns app\\a)\n(defn foo [] 1)\n") as PhelFile
        val b = myFixture.addFileToProject("src/b.phel", "(ns app\\b)\n(defn bar [] 2)\n") as PhelFile

        val cancelled = ProgressIndicatorBase().apply { start(); cancel() }
        try {
            ProgressManager.getInstance().runProcess({ index().indexFiles(listOf(a, b)) }, cancelled)
            fail("the scan must honor cancellation")
        } catch (expected: ProcessCanceledException) {
            // checkCanceled aborts before any file is touched.
        }

        index().indexFiles(listOf(a, b))
        assertEquals(listOf("bar", "foo"), index().getAllSymbols().map { it.name }.sorted())
        assertEquals(1, index().findByName("foo").size)
    }
}
