package org.phellang.integration.annotator

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.application.runWriteActionAndWait
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiManager
import org.phellang.inspection.PhelArityMismatchInspection
import org.phellang.integration.PhelIntegrationTestCase

class PhelExternalChangeListenerTest : PhelIntegrationTestCase() {

    private lateinit var shape: VirtualFile

    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(PhelArityMismatchInspection::class.java)

        shape = myFixture.tempDirFixture.createFile("shape.phel", "(ns app.shape)\n(defn area [x] x)\n")
        myFixture.configureByText("main.phel", "(ns app.main (:require app.shape))\n(defn run [] (app.shape/area 1))\n")
        assertEmpty(warnings())
    }

    private fun warnings(): List<String> =
        myFixture.doHighlighting(HighlightSeverity.WEAK_WARNING).map(HighlightInfo::getDescription)

    private fun changeOnDisk(text: String) = runWriteActionAndWait { VfsUtil.saveText(shape, text) }

    /** The platform keeps the old highlighting after a change in such a file. Parsing it would create the document. */
    fun testAnOpenFileSeesWhatChangedInAFileWithPsiButNoDocument() {
        assertNotNull(PsiManager.getInstance(project).findFile(shape))
        assertNull(FileDocumentManager.getInstance().getCachedDocument(shape))

        changeOnDisk("(ns app.shape)\n(defn area [x y] x)\n")

        assertEquals(listOf("Wrong number of args (1) passed to 'app.shape/area'. Expected: 2."), warnings())
    }

    fun testAnOpenFileSeesWhatChangedInAFileWithADocument() {
        val document = FileDocumentManager.getInstance().getDocument(shape)!!

        changeOnDisk("(ns app.shape)\n(defn area [x y] x)\n")

        PsiDocumentManager.getInstance(project).commitDocument(document)
        assertEquals(listOf("Wrong number of args (1) passed to 'app.shape/area'. Expected: 2."), warnings())
    }
}
