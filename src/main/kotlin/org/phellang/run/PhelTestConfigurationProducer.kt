package org.phellang.run

import com.intellij.execution.actions.ConfigurationContext
import com.intellij.execution.actions.LazyRunConfigurationProducer
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiElement
import org.phellang.language.psi.files.PhelFile
import org.phellang.run.test.PhelTestDetection

/**
 * Runs the `deftest` around the caret, or else the whole test file, with `phel test`.
 *
 * The type parameter must stay [PhelCliRunConfiguration]. The platform passes every configuration of the shared
 * [PhelRunConfigurationType] to each producer, so a narrower one throws a `ClassCastException` in the generated bridge
 * method, and the Run popup breaks for every Phel file. The `as?` below does the check.
 */
class PhelTestConfigurationProducer : LazyRunConfigurationProducer<PhelCliRunConfiguration>() {

    override fun getConfigurationFactory(): ConfigurationFactory = PhelRunConfigurationType.testFactory()

    override fun setupConfigurationFromContext(
        configuration: PhelCliRunConfiguration,
        context: ConfigurationContext,
        sourceElement: Ref<PsiElement>,
    ): Boolean {
        val testConfiguration = configuration as? PhelTestConfiguration ?: return false
        val location = locate(context) ?: return false

        testConfiguration.setPaths(listOf(location.path))
        testConfiguration.testName = location.testName
        testConfiguration.workingDirectory = context.project.basePath.orEmpty()
        testConfiguration.setName(testConfiguration.suggestedName())
        return true
    }

    /** Compares the test name too: otherwise a run of one test would reuse the configuration of the whole file. */
    override fun isConfigurationFromContext(
        configuration: PhelCliRunConfiguration,
        context: ConfigurationContext,
    ): Boolean {
        val testConfiguration = configuration as? PhelTestConfiguration ?: return false
        val location = locate(context) ?: return false

        return testConfiguration.paths() == listOf(location.path) &&
                testConfiguration.testName == location.testName
    }

    private fun locate(context: ConfigurationContext): TestLocation? {
        val element = context.psiLocation ?: return null
        val file = element.containingFile as? PhelFile ?: return null
        if (!PhelTestDetection.isTestFile(file)) return null

        val path = file.virtualFile?.path ?: return null

        return TestLocation(path, PhelTestDetection.enclosingDeftestName(element).orEmpty())
    }

    private data class TestLocation(val path: String, val testName: String)
}
