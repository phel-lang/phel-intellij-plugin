package org.phellang.integration.registry

import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.DumbModeTestUtils
import com.intellij.testFramework.LightVirtualFile
import org.phellang.indexing.PhelProjectSymbols
import org.phellang.integration.PhelIntegrationTestCase
import java.io.IOException

/** What the plugin knows of the project follows each change of its files, saved or not, made in the editor or not. */
class PhelProjectSymbolsTest : PhelIntegrationTestCase() {

    private val symbols get() = PhelProjectSymbols.of(project)

    private fun phel(path: String, text: String = GREET): VirtualFile = myFixture.addFileToProject(path, text).virtualFile

    /** The files that define `greet`. */
    private fun greeters(): List<String> = symbols.findByName("greet").map { it.file.path.removePrefix("/src/") }

    private fun change(action: () -> Unit) = WriteAction.runAndWait<IOException> { action() }

    private fun edit(file: VirtualFile, change: (Document) -> Unit) {
        val document = FileDocumentManager.getInstance().getDocument(file)!!
        WriteCommandAction.runWriteCommandAction(project) { change(document) }
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    fun testEveryFileOfTheProjectCounts() {
        phel("a.phel", "(ns app\\a)\n(defn foo [] 1)\n")
        phel("deep/b.phel", "(ns app.b)\n(def bar 2)\n")

        assertEquals(setOf("foo", "bar"), symbols.names)
        assertEquals("app\\a", symbols.findInNamespace("app.a", "foo")?.namespace)
        assertEquals(listOf("bar"), symbols.symbolsInNamespace("app\\b").map { it.name })
    }

    /** Two files of one namespace may define the same name: the answer must not change from one call to the next. */
    fun testTheOrderIsThatOfThePaths() {
        listOf("c.phel", "a.phel", "b/z.phel", "b.phel").forEach { phel(it) }

        assertEquals(listOf("a.phel", "b.phel", "b/z.phel", "c.phel"), greeters())
    }

    fun testTheLastOfTwoDefinitionsCounts() {
        phel("shape.phel", "(ns app.shape)\n(def area 1)\n(def side 1)\n(defn side [a] a)\n")
        phel("shape/more.phel", "(in-ns app.shape)\n(defn area [w h] w)\n")

        assertEquals("(area w h)", symbols.findInNamespace("app.shape", "area")?.signature)
        assertEquals("(side a)", symbols.findInNamespace("app.shape", "side")?.signature)
    }

    fun testAnUnsavedEditCounts() {
        val file = phel("a.phel")
        assertEquals(listOf("a.phel"), greeters())

        edit(file) { it.setText("(ns app.heard)\n(defn welcome [name] name)\n") }

        assertTrue(FileDocumentManager.getInstance().isFileModified(file))
        assertEmpty(greeters())
        assertEquals("(welcome name)", symbols.findByName("welcome").single().signature)
    }

    fun testEditsOfSeveralFilesCount() {
        val first = phel("first.phel", "(ns app.first)\n")
        val second = phel("second.phel", "(ns app.second)\n")
        assertEmpty(symbols.names)

        edit(first) { it.insertString(it.textLength, "(def one 1)\n") }
        edit(second) { it.insertString(it.textLength, "(def two 2)\n") }

        assertEquals("app.first", symbols.findByName("one").single().namespace)
        assertEquals("app.second", symbols.findByName("two").single().namespace)
    }

    fun testAnEditThatChangesNoDefinitionKeepsEverything() {
        val file = phel("a.phel", "(ns app.a)\n(defn greet [name] (str \"Hi \" name))\n")
        val before = symbols

        edit(file) { it.insertString(it.text.indexOf("name))"), "\"dear \" ") }
        assertSame(before, symbols)

        edit(file) { it.insertString(it.text.indexOf("name]"), "title ") }
        assertNotSame(before, symbols)
        assertEquals("(greet title name)", symbols.findByName("greet").single().signature)
    }

    fun testAnEditOfAnotherKindOfFileKeepsEverything() {
        phel("a.phel")
        val notes = myFixture.addFileToProject("notes.txt", "draft\n").virtualFile
        val before = symbols

        edit(notes) { it.setText("final\n") }

        assertSame(before, symbols)
    }

    fun testTextThatIsNotCommittedYetDoesNotCount() {
        val file = phel("a.phel")
        val document = FileDocumentManager.getInstance().getDocument(file)!!
        WriteCommandAction.runWriteCommandAction(project) { document.setText("(ns app.heard)\n(def other 1)\n") }
        assertEquals(listOf("a.phel"), greeters())

        PsiDocumentManager.getInstance(project).commitAllDocuments()

        assertEmpty(greeters())
        assertEquals(setOf("other"), symbols.names)
    }

    fun testAFileThatAnotherProgramWrites() {
        val file = phel("a.phel")
        assertEquals(listOf("a.phel"), greeters())

        change { file.setBinaryContent("(ns app.heard)\n(def other 1)\n".toByteArray()) }

        assertEquals(setOf("other"), symbols.names)
    }

    fun testARenamedFile() {
        val file = phel("before.phel")
        assertEquals(listOf("before.phel"), greeters())

        change { file.rename(this, "after.phel") }

        assertEquals(listOf("after.phel"), greeters())
    }

    fun testAMovedFile() {
        val file = phel("moved.phel")
        assertEquals(listOf("moved.phel"), greeters())

        change { file.move(this, file.parent.createChildDirectory(this, "sub")) }

        assertEquals(listOf("sub/moved.phel"), greeters())
    }

    fun testACopiedFile() {
        val file = phel("original.phel")
        assertEquals(listOf("original.phel"), greeters())

        change { file.copy(this, file.parent, "copy.phel") }

        assertEquals(listOf("copy.phel", "original.phel"), greeters())
    }

    fun testADeletedFile() {
        val file = phel("a.phel")
        assertEquals(listOf("a.phel"), greeters())

        change { file.delete(this) }

        assertEmpty(greeters())
    }

    fun testARenamedFolder() {
        val file = phel("before/file.phel")
        assertEquals(listOf("before/file.phel"), greeters())

        change { file.parent.rename(this, "after") }

        assertEquals(listOf("after/file.phel"), greeters())
    }

    fun testADeletedFolder() {
        val file = phel("gone/deep/file.phel")
        assertEquals(listOf("gone/deep/file.phel"), greeters())

        change { file.parent.parent.delete(this) }

        assertEmpty(greeters())
    }

    fun testAFileThatIsNoLongerPhelAndBack() {
        val file = phel("notes.phel")
        assertEquals(listOf("notes.phel"), greeters())

        change { file.rename(this, "notes.txt") }
        assertEmpty(greeters())

        change { file.rename(this, "notes.phel") }
        assertEquals(listOf("notes.phel"), greeters())
    }

    /** Such as a scratch file, or one of another project. */
    fun testAFileOutsideTheProjectDoesNotCount() {
        myFixture.openFileInEditor(LightVirtualFile("foreign.phel", GREET))

        assertEmpty(greeters())
    }

    fun testAFileOfAnExcludedFolderDoesNotCount() {
        withExcludedPhelFile("extra.phel", "(ns phel.extra)\n(defn greet [] 1)\n") {
            assertEmpty(greeters())
        }
    }

    /** The platform's own answer while it indexes. What is known by then may be only a part. */
    fun testThereIsNoAnswerWhileTheIdeIndexes() {
        phel("a.phel")

        val refused = DumbModeTestUtils.computeInDumbModeSynchronously<Boolean>(project) {
            try {
                symbols
                false
            } catch (_: IndexNotReadyException) {
                true
            }
        }

        assertTrue(refused)
        assertEquals(listOf("a.phel"), greeters())
    }

    private companion object {
        const val GREET = "(ns app.heard)\n(defn greet [] 1)\n"
    }
}
