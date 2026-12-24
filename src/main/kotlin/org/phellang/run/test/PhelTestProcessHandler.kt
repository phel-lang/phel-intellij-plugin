package org.phellang.run.test

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.KillableColoredProcessHandler
import com.intellij.execution.process.ProcessOutputTypes
import org.phellang.run.execution.PhelRunCommandLine
import org.xml.sax.SAXException
import java.io.File
import java.io.IOException

/**
 * Runs `phel test` and turns its report into service messages, from which the platform builds the test tree. They have
 * to go out before the termination is announced: the runner accepts none after it.
 */
class PhelTestProcessHandler(
    commandLine: GeneralCommandLine,
) : KillableColoredProcessHandler(commandLine) {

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

    /** Empty without a report: the run was stopped or failed early, and the console shows what happened. */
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
