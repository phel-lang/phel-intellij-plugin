package org.phellang.editor.format

import com.intellij.execution.ExecutionException
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.execution.process.ProcessHandler
import com.intellij.execution.process.ProcessOutput
import com.intellij.formatting.service.AsyncDocumentFormattingService
import com.intellij.formatting.service.AsyncFormattingRequest
import com.intellij.formatting.service.FormattingService
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiFile
import org.phellang.core.cli.PhelCliCommand
import org.phellang.core.cli.PhelCliLocator
import org.phellang.language.psi.files.PhelFile
import java.io.File
import java.io.IOException
import java.util.EnumSet
import java.util.concurrent.TimeUnit

class PhelExternalFormatter : AsyncDocumentFormattingService() {

    override fun getName(): String = "phel fmt"

    override fun getNotificationGroupId(): String = NOTIFICATION_GROUP_ID

    override fun getFeatures(): MutableSet<FormattingService.Feature> =
        EnumSet.noneOf(FormattingService.Feature::class.java)

    /**
     * Only when the project actually has a `phel` binary.
     *
     * Claiming a file this service cannot format would shadow [PhelFormattingModelBuilder]: the
     * platform stops at the first formatting service that accepts the file, so Reformat Code would
     * report an error instead of falling back to the built-in formatter.
     */
    override fun canFormat(file: PsiFile): Boolean {
        if (file !is PhelFile) return false
        val basePath = file.project.basePath ?: return false
        return PhelCliLocator.locate(basePath) != null
    }

    override fun createFormattingTask(request: AsyncFormattingRequest): FormattingTask? {
        val basePath = request.context.project.basePath ?: return null
        val binary = PhelCliLocator.locate(basePath) ?: return null

        return PhelFormattingTask(request, binary, basePath)
    }

    private class PhelFormattingTask(
        private val request: AsyncFormattingRequest,
        private val binary: File,
        private val workingDirectory: String,
    ) : FormattingTask {

        @Volatile
        private var process: ProcessHandler? = null

        override fun run() {
            try {
                format(File.createTempFile("phel-fmt-", ".phel"))
            } catch (e: IOException) {
                fail(e)
            } catch (e: ExecutionException) {
                fail(e)
            }
        }

        private fun format(workFile: File) {
            try {
                workFile.writeText(request.documentText)

                val result = runPhel(workFile)
                when {
                    result.isCancelled -> throw ProcessCanceledException()
                    result.isTimeout ->
                        request.onError(NOTIFICATION_TITLE, "phel fmt did not finish within $TIMEOUT_SECONDS seconds")
                    result.exitCode != 0 -> request.onError(
                        NOTIFICATION_TITLE,
                        result.stdout.trim().ifEmpty { "phel fmt exited with code ${result.exitCode}" }
                    )
                    else -> request.onTextReady(workFile.readText())
                }
            } finally {
                workFile.delete()
            }
        }

        /** Ends the process too when the progress is cancelled or the time is up. */
        private fun runPhel(workFile: File): ProcessOutput {
            val command = PhelCliCommand.of(binary, "fmt", listOf(workFile.path), workingDirectory)
                .withRedirectErrorStream(true)
            val started = CapturingProcessHandler(command).also { process = it }
            val indicator = ProgressManager.getInstance().progressIndicator ?: EmptyProgressIndicator()

            return started.runProcessWithProgressIndicator(indicator, TIMEOUT_MILLIS)
        }

        private fun fail(cause: Exception) = request.onError(NOTIFICATION_TITLE, cause.message ?: cause.toString())

        /** Called when the same document is formatted again before this is done. */
        override fun cancel(): Boolean {
            process?.destroyProcess()
            return true
        }

        override fun isRunUnderProgress(): Boolean = true
    }

    private companion object {
        const val NOTIFICATION_GROUP_ID = "Phel"
        const val NOTIFICATION_TITLE = "Phel formatter"

        const val TIMEOUT_SECONDS = 30L
        val TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS).toInt()
    }
}
