package org.phellang.integration.editor

import com.intellij.formatting.FormattingContext
import com.intellij.formatting.service.FormattingNotificationService
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.testFramework.replaceService
import org.phellang.integration.PhelIntegrationTestCase
import java.io.File

/** Reformat Code with the project's `phel`, a shell script here. */
class PhelExternalFormatterTest : PhelIntegrationTestCase() {

    private val base get() = File(project.basePath!!)

    fun testTakesTheTextThatPhelWrites() {
        installPhel("""printf '(ns app)\n' > "$2"""")

        assertEquals("(ns app)\n", reformatted("( ns   app )\n"))
    }

    fun testRunsFmtInTheProjectFolder() {
        installPhel("""echo "$1 in $(pwd -P)" > "$2"""")

        assertEquals("fmt in ${base.canonicalPath}\n", reformatted("(ns app)\n"))
    }

    fun testAFailureKeepsTheTextAndSaysWhy() {
        val messages = Messages()
        project.replaceService(FormattingNotificationService::class.java, messages, testRootDisposable)
        installPhel("""echo changed > "$2"; echo "unbalanced (" >&2; exit 3""")

        assertEquals("( ns   app )\n", reformatted("( ns   app )\n"))
        assertEquals(listOf("Phel formatter: unbalanced ("), messages.shown)
    }

    fun testCancellingStopsPhelAndKeepsTheText() {
        val pid = File(base, "bin/pid")
        installPhel("""echo $$ > "${pid.path}.new"; mv "${pid.path}.new" "${pid.path}"; sleep 5; echo changed > "$2"""")
        myFixture.configureByText("cancelled.phel", "( ns   app )\n")
        val indicator = EmptyProgressIndicator()
        ApplicationManager.getApplication().executeOnPooledThread {
            while (!pid.exists()) Thread.sleep(10)
            indicator.cancel()
        }

        assertThrows(ProcessCanceledException::class.java) {
            ProgressManager.getInstance().runProcess(::reformat, indicator)
        }

        assertEquals("( ns   app )\n", myFixture.editor.document.text)
        assertFalse("phel is still running", isRunning(pid.readText().trim().toLong()))
    }

    /** What the IDE would show in a balloon. In a test it only prints it. */
    private class Messages : FormattingNotificationService {
        val shown = ArrayList<String>()

        override fun reportError(groupId: String, displayId: String?, title: String, message: String, vararg actions: AnAction) {
            shown += "$title: $message"
        }

        override fun reportErrorAndNavigate(
            groupId: String, displayId: String?, title: String, message: String, context: FormattingContext, offset: Int,
        ) = reportError(groupId, displayId, title, message)
    }

    private fun reformatted(text: String): String {
        myFixture.configureByText("${getTestName(true)}.phel", text)
        reformat()

        return myFixture.file.text
    }

    private fun reformat() = WriteCommandAction.runWriteCommandAction(project) {
        CodeStyleManager.getInstance(project).reformat(myFixture.file)
    }

    private fun isRunning(pid: Long): Boolean = ProcessHandle.of(pid).map { it.isAlive }.orElse(false)
}
