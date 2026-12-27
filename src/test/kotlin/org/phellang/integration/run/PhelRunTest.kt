package org.phellang.integration.run

import com.intellij.execution.ExecutionResult
import com.intellij.execution.RunManager
import com.intellij.execution.RunnerAndConfigurationSettings
import com.intellij.execution.actions.ConfigurationContext
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.runners.ExecutionEnvironmentBuilder
import com.intellij.execution.testframework.sm.runner.SMTestProxy
import com.intellij.execution.testframework.sm.runner.ui.SMTRunnerConsoleView
import com.intellij.openapi.util.Disposer
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.PlatformTestUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.run.PhelReplConfiguration
import org.phellang.run.PhelRunConfiguration
import org.phellang.run.PhelRunConfigurationType
import java.io.File

/** Starts a configuration as the Run button does, with a shell script in the place of `phel`. */
class PhelRunTest : PhelIntegrationTestCase() {

    private val tests = """
        (ns test.shapes
          (:require phel.test :refer [deftest is]))

        (deftest adds
          (is (= 2 (+ 1 1)))
          (is (= 4 (+ 2 2))))

        (deftest adds-more
          (is (= 5 (+ 2 2)) "two and two"))

        (deftest breaks
          (is (= 1 (/ 1 0))))
    """.trimIndent()

    /** What Phel 1.0.0 writes for [tests]. */
    private val report = """
        <?xml version="1.0" encoding="UTF-8"?><testsuites tests="4" failures="1" errors="1" skipped="0" time="0.0"><testsuite name="test.shapes" tests="4" failures="1" errors="1" skipped="0" time="0.0"><testcase name="adds" classname="" file="/app/tests/shapes.phel" line="5"></testcase><testcase name="adds" classname="" file="/app/tests/shapes.phel" line="6"></testcase><testcase name="adds-more" classname="" file="/app/tests/shapes.phel" line="9"><failure message="two and two; Form: (= 5 (+ 2 2)); expected: 5; actual: 4" type="AssertionFailed">(= 5 (+ 2 2))</failure></testcase><testcase name="breaks" classname="" file="/app/tests/shapes.phel" line="12"><error message="Division by zero" type="DivisionByZeroError">(= 1 (/ 1 0))</error></testcase></testsuite></testsuites>
    """.trimIndent()

    fun testTheTreeShowsHowEachTestEndedAndLeadsToIt() {
        installPhel("for option in \"$@\"; do case \$option in --output=*) cat > \"\${option#--output=}\" <<'XML'\n$report\nXML\n;; esac; done")
        myFixture.addFileToProject("tests/shapes.phel", tests)

        val console = run(created("Phel tests")).executionConsole as SMTRunnerConsoleView
        val root = console.resultsViewer.testsRootNode
        PlatformTestUtil.waitWithEventsDispatching("the tree did not end", { root.wasLaunched() && !root.isInProgress }, TIMEOUT_SECONDS)

        val suite = root.children.single()
        assertEquals("test.shapes", suite.name)
        assertEquals("shapes.phel", placeOf(suite))
        assertEquals(
            listOf("adds" to "passed", "adds-more" to "two and two; Form: (= 5 (+ 2 2)); expected: 5; actual: 4", "breaks" to "Division by zero"),
            suite.children.map { it.name to if (it.isPassed) "passed" else it.errorMessage },
        )
        assertEquals(listOf("adds", "adds-more", "breaks"), suite.children.map(::placeOf))
    }

    fun testATestIsRunByItsName() {
        val file = myFixture.configureByText("shapes.phel", tests)
        val test = ConfigurationContext(file.findElementAt(tests.indexOf("adds-more"))!!).configurationsFromContext!!.single()

        val (options, output) = argumentsOf(test.configurationSettings).partition { !it.startsWith("--output=") }

        assertEquals(
            listOf("test", "--reporter=default", "--reporter=junit-xml", "--filter=/^adds\\-more$/", file.virtualFile.path),
            options,
        )
        assertFalse("the report was left behind", File(output.single().removePrefix("--output=")).exists())
    }

    fun testAFileIsRunWithItsArguments() {
        val settings = created("Phel file")
        (settings.configuration as PhelRunConfiguration).run {
            scriptPath = "/app/src/main.phel"
            programArguments = "\"two words\" -v"
        }

        assertEquals(listOf("run", "--", "/app/src/main.phel", "two words", "-v"), argumentsOf(settings))
    }

    fun testARepl() {
        val settings = created("Phel REPL")

        assertEquals(listOf("repl"), argumentsOf(settings))
        assertEquals("Phel REPL", (settings.configuration as PhelReplConfiguration).suggestedName())
    }

    private fun created(kind: String): RunnerAndConfigurationSettings {
        val factory = PhelRunConfigurationType.getInstance().configurationFactories.single { it.name == kind }

        return RunManager.getInstance(project).createConfiguration(kind, factory)
    }

    /** What `phel` is given, in the folder of the project. */
    private fun argumentsOf(settings: RunnerAndConfigurationSettings): List<String> {
        val phel = installPhel("{ pwd -P; printf '%s\\n' \"$@\"; } > \"$0.call\"")
        run(settings)
        val call = File("${phel.path}.call").readLines()

        assertEquals(File(project.basePath!!).canonicalPath, call.first())
        return call.drop(1)
    }

    private fun run(settings: RunnerAndConfigurationSettings): ExecutionResult {
        val environment = ExecutionEnvironmentBuilder.create(DefaultRunExecutor.getRunExecutorInstance(), settings).build()
        val result = environment.state!!.execute(environment.executor, environment.runner)!!
        Disposer.register(testRootDisposable, result.executionConsole)
        result.processHandler.startNotify()
        PlatformTestUtil.waitWithEventsDispatching("phel did not end", { result.processHandler.isProcessTerminated }, TIMEOUT_SECONDS)

        return result
    }

    /** Where a double-click on [node] goes. */
    private fun placeOf(node: SMTestProxy): String? =
        node.getLocation(project, GlobalSearchScope.projectScope(project))?.psiElement?.let { it.containingFile.takeIf { file -> file == it }?.name ?: it.text }

    private companion object {
        const val TIMEOUT_SECONDS = 30
    }
}
