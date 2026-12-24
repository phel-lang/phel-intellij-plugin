package org.phellang.integration.registry

import com.intellij.openapi.util.Disposer
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

/** The shared light project hands out the same index after `Disposer`, so `clear` must still empty it then. */
class PhelProjectSymbolIndexClearTest : PhelIntegrationTestCase() {

    private fun index() = PhelProjectSymbolIndex.getInstance(project)

    private fun givenIndexed(path: String, name: String): PhelFile {
        val file = myFixture.configureByText(path, "(ns app\\clearing)\n(defn $name [] 1)\n") as PhelFile
        index().refreshFileFromPsi(file)
        return file
    }

    fun testClearEmptiesTheIndex() {
        givenIndexed("clear-one.phel", "clear-one")
        assertFalse("precondition: the index must hold something", index().getAllSymbols().isEmpty())

        index().clear()

        assertEmpty(index().getAllSymbols())
    }

    fun testClearStillWorksOnAnAlreadyDisposedIndex() {
        val index = index()
        givenIndexed("clear-two.phel", "clear-two")
        Disposer.dispose(index)

        // The disposed instance is still the service, as for a later test method.
        givenIndexed("clear-three.phel", "clear-three")
        assertFalse(index.getAllSymbols().isEmpty())

        index.clear()

        assertEmpty(index.getAllSymbols())
    }

    fun testClearedIndexCanBeRepopulated() {
        givenIndexed("clear-four.phel", "clear-four")
        index().clear()

        givenIndexed("clear-five.phel", "clear-five")

        assertEquals(listOf("clear-five"), index().getAllSymbols().map { it.name })
    }

    fun testFindByNameSeesNothingAfterAClear() {
        givenIndexed("clear-six.phel", "clear-six")
        assertFalse(index().findByName("clear-six").isEmpty())

        index().clear()

        assertEmpty(index().findByName("clear-six"))
    }
}
