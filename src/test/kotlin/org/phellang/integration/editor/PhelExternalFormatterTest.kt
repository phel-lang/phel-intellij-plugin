package org.phellang.integration.editor

import com.intellij.notification.Notification
import com.intellij.notification.Notifications
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.codeStyle.CodeStyleManager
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
        val shown = ArrayList<String>()
        project.messageBus.connect(testRootDisposable).subscribe(Notifications.TOPIC, object : Notifications {
            override fun notify(notification: Notification) {
                shown += "${notification.title}: ${notification.content}"
            }
        })
        installPhel("""echo changed > "$2"; echo "unbalanced (" >&2; exit 3""")

        assertEquals("( ns   app )\n", reformatted("( ns   app )\n"))
        assertEquals(listOf("Phel formatter: unbalanced ("), shown)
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
