package org.phellang.run.test

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.KillableColoredProcessHandler
import com.intellij.execution.process.ProcessOutputTypes
import org.phellang.run.execution.PhelRunCommandLine
import org.xml.sax.SAXException
import java.io.File
import java.io.IOException

/**
 * Runs `phel test` and, once it exits, replays its report as service messages so the test tree is
 * populated.
 *
 * `phel test` writes JUnit XML to a file rather than streaming events, so there is nothing to
 * publish until the process is done. The messages are emitted *before* termination is announced:
 * the runner stops accepting them afterwards, and the tree would stay empty.
 */
class PhelTestProcessHandler(
    commandLine: GeneralCommandLine,
) : KillableColoredProcessHandler(commandLine) {

    /**
     * Taken from the command line rather than passed alongside it, so the command stays the single
     * place the report's location is decided.
     */
    private val reportFile: File? = commandLine.parametersList.parameters
        .firstOrNull { it.startsWith(PhelRunCommandLine.OUTPUT_OPTION) }
        ?.removePrefix(PhelRunCommandLine.OUTPUT_OPTION)
        ?.let(::File)

    override fun notifyProcessTerminated(exitCode: Int) {
        try {
            for (line in PhelTestServiceMessages.render(readReport())) {
                notifyTextAvailable(line + "\n", ProcessOutputTypes.STDOUT)
            }
        } finally {
            super.notifyProcessTerminated(exitCode)
        }
    }

    /**
     * A missing report is no error: the run may have been stopped, or `phel` may have failed before
     * writing anything, and either way the console already shows what happened.
     */
    private fun readReport(): PhelTestReport {
        val report = reportFile ?: return PhelTestReport.EMPTY
        if (!report.isFile) return PhelTestReport.EMPTY

        return try {
            PhelJUnitXmlParser.parse(report.readText())
        } catch (e: IOException) {
            reportUnreadable(e)
        } catch (e: SAXException) {
            reportUnreadable(e)
        } finally {
            report.delete()
        }
    }

    private fun reportUnreadable(cause: Exception): PhelTestReport {
        notifyTextAvailable("Could not read the test report: ${cause.message}\n", ProcessOutputTypes.STDERR)
        return PhelTestReport.EMPTY
    }
}
