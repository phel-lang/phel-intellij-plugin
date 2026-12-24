package org.phellang.run.test

import com.intellij.execution.Executor
import com.intellij.execution.configurations.RunConfiguration
import com.intellij.execution.testframework.sm.runner.SMTRunnerConsoleProperties
import com.intellij.execution.testframework.sm.runner.SMTestLocator

/** The platform builds the tree from the service messages in the output. [PhelTestLocator] finds the test of a node. */
class PhelTestConsoleProperties(
    configuration: RunConfiguration,
    executor: Executor,
) : SMTRunnerConsoleProperties(configuration, FRAMEWORK_NAME, executor) {

    init {
        // The report has no ids: a test is known by its suite and its name.
        isIdBasedTestTree = false
    }

    override fun getTestLocator(): SMTestLocator = PhelTestLocator

    companion object {
        const val FRAMEWORK_NAME = "Phel"
    }
}
