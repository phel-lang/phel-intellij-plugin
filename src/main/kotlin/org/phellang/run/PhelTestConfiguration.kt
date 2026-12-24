package org.phellang.run

import com.intellij.execution.Executor
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.configurations.RunConfiguration
import com.intellij.execution.process.ProcessHandler
import com.intellij.execution.testframework.sm.SMTestRunnerConnectionUtil
import com.intellij.execution.ui.ConsoleView
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.JDOMExternalizerUtil
import com.intellij.util.execution.ParametersListUtil
import org.jdom.Element
import org.phellang.run.execution.PhelRunCommandLine
import org.phellang.run.settings.PhelTestConfigurationEditor
import org.phellang.run.test.PhelTestConsoleProperties
import org.phellang.run.test.PhelTestProcessHandler
import java.io.File

/**
 * Runs `phel test` and shows the result as a test tree. The tree is built from a JUnit XML report when the process
 * exits, so it does not fill in during the run.
 */
class PhelTestConfiguration(
    project: Project,
    factory: ConfigurationFactory,
    name: String,
) : PhelCliRunConfiguration(project, factory, name) {

    /** The paths to run, empty for the whole suite. Encoded with [ParametersListUtil]: a path may hold a space. */
    var testPaths: String = ""

    /** The plain name of a single test, empty for every test in scope. [commandLine] turns it into an exact filter. */
    var testName: String = ""

    override fun getConfigurationEditor(): SettingsEditor<out RunConfiguration> = PhelTestConfigurationEditor(project)

    /** Each launch gets its own report file. [PhelTestProcessHandler] finds it in the command line. */
    override fun commandLine(binary: File): GeneralCommandLine =
        PhelRunCommandLine.test(
            binary,
            paths(),
            effectiveWorkingDirectory(),
            FileUtil.createTempFile("phel-test-", ".xml", true),
            filter = testName.ifBlank { null }?.let(PhelRunCommandLine::exactNameFilter),
        )

    override fun createProcessHandler(commandLine: GeneralCommandLine): ProcessHandler =
        PhelTestProcessHandler(commandLine)

    override fun createConsoleView(executor: Executor): ConsoleView {
        val properties = PhelTestConsoleProperties(this, executor)
        return SMTestRunnerConnectionUtil.createConsole(properties.testFrameworkName, properties)
    }

    fun paths(): List<String> = ParametersListUtil.parse(testPaths)

    fun setPaths(paths: List<String>) {
        testPaths = ParametersListUtil.join(paths)
    }

    /** File names only: the stored paths are absolute, and the run widget is narrow. */
    override fun suggestedName(): String {
        if (testName.isNotBlank()) return testName

        val paths = paths()
        if (paths.isEmpty()) return "All tests"

        return "Tests: ${paths.joinToString(" ") { File(it).name }}"
    }

    override fun writeExternal(element: Element) {
        super.writeExternal(element)
        JDOMExternalizerUtil.writeField(element, TEST_PATHS_FIELD, testPaths)
        JDOMExternalizerUtil.writeField(element, TEST_NAME_FIELD, testName)
    }

    override fun readExternal(element: Element) {
        super.readExternal(element)
        testPaths = JDOMExternalizerUtil.readField(element, TEST_PATHS_FIELD).orEmpty()
        testName = JDOMExternalizerUtil.readField(element, TEST_NAME_FIELD).orEmpty()
    }

    private companion object {
        // Saved in workspace.xml: a changed name loses the stored value.
        const val TEST_PATHS_FIELD = "TEST_PATHS"
        const val TEST_NAME_FIELD = "TEST_NAME"
    }
}
