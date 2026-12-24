package org.phellang.run

import com.intellij.execution.actions.ConfigurationContext
import com.intellij.execution.actions.LazyRunConfigurationProducer
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiElement
import org.phellang.language.psi.files.PhelFile
import org.phellang.run.test.PhelTestDetection

/**
 * Runs a `.phel` file that is no test file.
 *
 * The type parameter must stay [PhelCliRunConfiguration], for the reason given at [PhelTestConfigurationProducer].
 */
class PhelRunConfigurationProducer : LazyRunConfigurationProducer<PhelCliRunConfiguration>() {

    override fun getConfigurationFactory(): ConfigurationFactory =
        PhelRunConfigurationType.fileFactory()

    override fun setupConfigurationFromContext(
        configuration: PhelCliRunConfiguration,
        context: ConfigurationContext,
        sourceElement: Ref<PsiElement>,
    ): Boolean {
        val runConfiguration = configuration as? PhelRunConfiguration ?: return false
        val virtualFile = phelFilePath(context) ?: return false

        runConfiguration.scriptPath = virtualFile
        runConfiguration.workingDirectory = context.project.basePath.orEmpty()
        runConfiguration.setName(runConfiguration.suggestedName())
        return true
    }

    override fun isConfigurationFromContext(
        configuration: PhelCliRunConfiguration,
        context: ConfigurationContext,
    ): Boolean {
        val runConfiguration = configuration as? PhelRunConfiguration ?: return false

        return phelFilePath(context) == runConfiguration.scriptPath
    }

    /** Null for a test file, which [PhelTestConfigurationProducer] takes. */
    private fun phelFilePath(context: ConfigurationContext): String? {
        val file = context.psiLocation?.containingFile as? PhelFile ?: return null
        if (PhelTestDetection.isTestFile(file)) return null

        return file.virtualFile?.path
    }
}
