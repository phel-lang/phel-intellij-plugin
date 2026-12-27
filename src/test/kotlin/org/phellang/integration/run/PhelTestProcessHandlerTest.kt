package org.phellang.integration.run

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.ProcessEvent
import com.intellij.execution.process.ProcessListener
import com.intellij.execution.process.ProcessOutputType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.util.Key
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.phellang.run.execution.PhelRunCommandLine
import org.phellang.run.test.PhelTestProcessHandler
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class PhelTestProcessHandlerTest : BasePlatformTestCase() {

    private class Run(val output: String, val errors: String, val outputAtTermination: String?)

    fun testAMalformedReportIsReportedAsAnError() {
        val report = reportOf("<testsuite name=\"s\"><testcase ")

        val run = runWith(report)

        assertTrue(run.errors, run.errors.contains("Could not read the test report: "))
        assertFalse(run.output, run.output.contains("##teamcity"))
        assertNotNull("the end of the process was not announced", run.outputAtTermination)
        assertFalse("the report was left behind", report.exists())
    }

    fun testAReadableReportFillsTheTreeBeforeTheEndIsAnnounced() {
        val report = reportOf("""<testsuite name="s"><testcase name="adds"/></testsuite>""")

        val run = runWith(report)

        assertTrue(run.outputAtTermination, run.outputAtTermination.orEmpty().contains("testFinished name='adds'"))
        assertFalse(run.errors, run.errors.contains("Could not read"))
        assertFalse("the report was left behind", report.exists())
    }

    /** Phel writes none when it stops early, such as at an option that it does not know. */
    fun testAnEmptyOrMissingReportIsNoError() {
        for (report in listOf(reportOf(""), reportOf("").apply { delete() })) {
            val run = runWith(report)

            assertFalse(run.errors, run.errors.contains("Could not read"))
            assertNotNull("the end of the process was not announced", run.outputAtTermination)
        }
    }

    private fun reportOf(xml: String): File =
        File.createTempFile("phel-report-", ".xml").apply {
            deleteOnExit()
            writeText(xml)
        }

    /** Off the UI thread, where the platform does not allow waiting for a process. */
    private fun runWith(report: File): Run =
        ApplicationManager.getApplication().executeOnPooledThread(Callable { runProcess(report) }).get()

    private fun runProcess(report: File): Run {
        val java = File(System.getProperty("java.home"), "bin/java").path
        val handler = PhelTestProcessHandler(
            GeneralCommandLine(java, "-version", "${PhelRunCommandLine.OUTPUT_OPTION}${report.absolutePath}")
        )
        val output = CopyOnWriteArrayList<String>()
        val errors = CopyOnWriteArrayList<String>()
        var outputAtTermination: String? = null
        handler.addProcessListener(object : ProcessListener {
            override fun onTextAvailable(event: ProcessEvent, outputType: Key<*>) {
                val sink = if (ProcessOutputType.isStderr(outputType)) errors else output
                sink.add(event.text)
            }

            override fun processTerminated(event: ProcessEvent) {
                outputAtTermination = output.joinToString("")
            }
        })

        handler.startNotify()
        val ended = handler.waitFor(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS))
        if (!ended) handler.destroyProcess()
        assertTrue("the process did not end", ended)

        return Run(output.joinToString(""), errors.joinToString(""), outputAtTermination)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 30L
    }
}
