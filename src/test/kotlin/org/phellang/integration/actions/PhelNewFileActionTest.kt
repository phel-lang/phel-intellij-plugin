package org.phellang.integration.actions

import com.intellij.ide.IdeView
import com.intellij.ide.ui.newItemPopup.NewItemSimplePopupPanel
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.LangDataKeys
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.TestDialogManager
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.DumbModeTestUtils
import com.intellij.testFramework.TestActionEvent
import com.intellij.ui.UiInterceptors
import com.intellij.util.ui.UIUtil
import org.phellang.integration.PhelIntegrationTestCase
import java.io.IOException

/** New > Phel File: the popup asks for a name, and the file gets the namespace of its folder. */
class PhelNewFileActionTest : PhelIntegrationTestCase() {

    override fun setUp() {
        super.setUp()
        deleteSources()
    }

    override fun tearDown() {
        try {
            deleteSources()
        } finally {
            super.tearDown()
        }
    }

    private fun deleteSources() {
        val sources = LocalFileSystem.getInstance().refreshAndFindFileByPath("${project.basePath}/src")
        WriteAction.run<IOException> { sources?.delete(this) }
    }

    fun testTheFileDeclaresTheNamespaceOfItsFolder() {
        val file = newFile("src/app/web", "user")

        assertEquals("${project.basePath}/src/app/web/user.phel", file.virtualFile.path)
        assertEquals("(ns app.web.user)\n\n", file.text)
    }

    fun testATypedExtensionIsNotPartOfTheNamespace() {
        val file = newFile("src", "user.phel")

        assertEquals("user.phel", file.name)
        assertEquals("(ns user)\n\n", file.text)
    }

    fun testADotInTheNameIsPartOfTheNamespace() {
        val file = newFile("src/app", "user.service")

        assertEquals("user.service.phel", file.name)
        assertEquals("(ns app.user.service)\n\n", file.text)
    }

    fun testASlashInTheNameMakesTheFolder() {
        val file = newFile("src/app", "admin/user")

        assertEquals("${project.basePath}/src/app/admin/user.phel", file.virtualFile.path)
        assertEquals("(ns app.admin.user)\n\n", file.text)
    }

    /** The IDE shows what goes wrong while the file is made, so nothing on the way may swallow it. */
    fun testANameThatIsTakenIsReported() {
        val taken = newFile("src", "user")
        val messages = ArrayList<String>()
        TestDialogManager.setTestDialog({ messages += it; Messages.OK }, testRootDisposable)

        assertNull(createFile("src", "user"))
        assertEquals(1, messages.size)
        assertTrue(messages.single(), messages.single().contains(taken.name))
    }

    fun testAFileCanBeMadeWhileTheIdeIndexes() {
        val file = DumbModeTestUtils.computeInDumbModeSynchronously(project) { newFile("src", "user") }

        assertEquals("user.phel", file.name)
    }

    fun testTheNewMenuOffersIt() {
        val menu = ActionManager.getInstance().getAction("NewGroup") as DefaultActionGroup

        assertTrue(menu.getChildren(ActionManager.getInstance()).any { ActionManager.getInstance().getId(it) == ACTION })
    }

    private fun newFile(folder: String, name: String): PsiFile = createFile(folder, name) as PsiFile

    private fun createFile(folder: String, name: String): PsiElement? {
        val view = View(PsiManager.getInstance(project).findDirectory(VfsUtil.createDirectories("${project.basePath}/$folder"))!!)
        val context = SimpleDataContext.builder().add(CommonDataKeys.PROJECT, project).add(LangDataKeys.IDE_VIEW, view).build()
        val action = ActionManager.getInstance().getAction(ACTION)

        UiInterceptors.register(object : UiInterceptors.UiInterceptor<JBPopup>(JBPopup::class.java) {
            override fun doIntercept(component: JBPopup) {
                val panel = UIUtil.findComponentOfType(component.content, NewItemSimplePopupPanel::class.java)!!
                panel.textField.text = name
                panel.applyAction.consume(null)
            }
        })
        ActionUtil.performAction(action, TestActionEvent.createTestEvent(action, context))

        return view.selected
    }

    private class View(private val directory: PsiDirectory) : IdeView {
        var selected: PsiElement? = null

        override fun getDirectories(): Array<PsiDirectory> = arrayOf(directory)
        override fun getOrChooseDirectory(): PsiDirectory = directory
        override fun selectElement(element: PsiElement) {
            selected = element
        }
    }

    private companion object {
        const val ACTION = "Phel.NewFile"
    }
}
