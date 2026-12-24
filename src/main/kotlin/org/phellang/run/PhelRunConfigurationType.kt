package org.phellang.run

import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.execution.configurations.ConfigurationType
import com.intellij.execution.configurations.ConfigurationTypeUtil
import com.intellij.execution.configurations.RunConfiguration
import com.intellij.openapi.project.Project
import org.phellang.language.infrastructure.PhelIcons
import javax.swing.Icon

class PhelRunConfigurationType : ConfigurationType {

    /** The factory ids are saved in workspace.xml: a changed one orphans the configurations that use it. */
    private val fileFactory = factory("Phel", "Phel file") { project, factory ->
        PhelRunConfiguration(project, factory, "Phel")
    }

    private val replFactory = factory("PhelRepl", "Phel REPL") { project, factory ->
        PhelReplConfiguration(project, factory, "Phel REPL")
    }

    private val testFactory = factory("PhelTest", "Phel tests") { project, factory ->
        PhelTestConfiguration(project, factory, "Phel tests")
    }

    override fun getDisplayName(): String = "Phel"

    override fun getConfigurationTypeDescription(): String = "Run Phel through the project's phel CLI"

    override fun getIcon(): Icon = PhelIcons.FILE

    override fun getId(): String = ID

    override fun getConfigurationFactories(): Array<ConfigurationFactory> =
        arrayOf(fileFactory, replFactory, testFactory)

    private fun factory(
        id: String,
        displayName: String,
        create: (Project, ConfigurationFactory) -> RunConfiguration,
    ): ConfigurationFactory = object : ConfigurationFactory(this) {

        override fun getId(): String = id

        override fun getName(): String = displayName

        override fun createTemplateConfiguration(project: Project): RunConfiguration = create(project, this)
    }

    companion object {
        /** Saved in workspace.xml with every configuration: renaming it orphans them. */
        const val ID = "PhelRunConfiguration"

        fun getInstance(): PhelRunConfigurationType =
            ConfigurationTypeUtil.findConfigurationType(PhelRunConfigurationType::class.java)

        fun fileFactory(): ConfigurationFactory = getInstance().fileFactory

        fun testFactory(): ConfigurationFactory = getInstance().testFactory
    }
}
