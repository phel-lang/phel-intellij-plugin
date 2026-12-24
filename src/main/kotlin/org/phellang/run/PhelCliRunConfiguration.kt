package org.phellang.run

import com.intellij.execution.ExecutionException
import com.intellij.execution.Executor
import com.intellij.execution.configurations.CommandLineState
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.configurations.LocatableConfigurationBase
import com.intellij.execution.configurations.RunProfileState
import com.intellij.execution.configurations.RuntimeConfigurationError
import com.intellij.execution.process.KillableColoredProcessHandler
import com.intellij.execution.process.ProcessHandler
import com.intellij.execution.process.ProcessTerminatedListener
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.execution.ui.ConsoleView
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.JDOMExternalizerUtil
import org.jdom.Element
import org.phellang.core.cli.PhelCliLocator
import java.io.File

/** A `phel` command launched from the IDE: finds the binary, picks the working directory, runs it in a console. */
abstract class PhelCliRunConfiguration(
    project: Project,
    factory: ConfigurationFactory,
    name: String,
) : LocatableConfigurationBase<RunProfileState>(project, factory, name) {

    var workingDirectory: String = ""

    protected abstract fun commandLine(binary: File): GeneralCommandLine

    /** Falls back to the project root, where `phel` finds `phel-config.php`. */
    fun effectiveWorkingDirectory(): String = workingDirectory.ifBlank { project.basePath.orEmpty() }

    override fun checkConfiguration() {
        val basePath = project.basePath ?: throw RuntimeConfigurationError("No project base path available")
        if (PhelCliLocator.locate(basePath) == null) {
            throw RuntimeConfigurationError(PhelCliLocator.NOT_FOUND_MESSAGE)
        }
    }

    /** Looked up again at launch: a `composer install` may have run since [checkConfiguration]. */
    protected fun requireBinary(): File {
        val basePath = project.basePath ?: throw ExecutionException("No project base path available")
        return PhelCliLocator.locate(basePath) ?: throw ExecutionException(PhelCliLocator.NOT_FOUND_MESSAGE)
    }

    /** Killable, so that Stop ends a long script or a REPL that waits for input. */
    protected open fun createProcessHandler(commandLine: GeneralCommandLine): ProcessHandler =
        KillableColoredProcessHandler(commandLine)

    /** Null keeps the platform's default console. */
    protected open fun createConsoleView(executor: Executor): ConsoleView? = null

    override fun getState(executor: Executor, environment: ExecutionEnvironment): RunProfileState =
        object : CommandLineState(environment) {
            override fun startProcess(): ProcessHandler {
                val handler = createProcessHandler(commandLine(requireBinary()))
                ProcessTerminatedListener.attach(handler)
                return handler
            }

            override fun createConsole(executor: Executor): ConsoleView? =
                createConsoleView(executor) ?: super.createConsole(executor)
        }

    override fun writeExternal(element: Element) {
        super.writeExternal(element)
        JDOMExternalizerUtil.writeField(element, WORKING_DIRECTORY_FIELD, workingDirectory)
    }

    override fun readExternal(element: Element) {
        super.readExternal(element)
        workingDirectory = JDOMExternalizerUtil.readField(element, WORKING_DIRECTORY_FIELD).orEmpty()
    }

    protected companion object {
        // Saved in workspace.xml: a changed name loses the stored value.
        const val WORKING_DIRECTORY_FIELD = "WORKING_DIRECTORY"
    }
}
