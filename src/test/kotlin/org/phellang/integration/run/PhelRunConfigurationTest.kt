package org.phellang.integration.run

import com.intellij.execution.configurations.RuntimeConfigurationError
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.JDOMExternalizerUtil
import org.jdom.Element
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.run.PhelRunConfiguration
import org.phellang.run.PhelRunConfigurationType
import org.phellang.run.settings.PhelRunConfigurationEditor
import java.io.File

class PhelRunConfigurationTest : PhelIntegrationTestCase() {

    private fun newConfiguration() = PhelRunConfiguration(project, PhelRunConfigurationType.fileFactory(), "Phel")

    fun testRoundTripsThroughXml() {
        val saved = newConfiguration().apply {
            scriptPath = "/project/src/main.phel"
            programArguments = "\"two words\" -v"
            workingDirectory = "/project"
        }
        val element = Element("configuration")
        saved.writeExternal(element)

        val loaded = newConfiguration()
        loaded.readExternal(element)

        assertEquals("/project/src/main.phel", loaded.scriptPath)
        assertEquals(listOf("two words", "-v"), loaded.arguments())
        assertEquals("/project", loaded.workingDirectory)
    }

    fun testReadsBackEmptyFieldsFromAConfigurationNeverConfigured() {
        val element = Element("configuration")
        newConfiguration().writeExternal(element)

        val loaded = newConfiguration()
        loaded.readExternal(element)

        assertEquals("", loaded.scriptPath)
        assertEquals("", loaded.workingDirectory)
        assertEmpty(loaded.arguments())
    }

    /** A configuration saved without the program arguments key must load as a plain script run. */
    fun testLoadsAnElementSavedBeforeProgramArgumentsExisted() {
        val element = Element("configuration")
        JDOMExternalizerUtil.writeField(element, "SCRIPT_PATH", "/project/src/main.phel")

        val loaded = newConfiguration()
        loaded.readExternal(element)

        assertEquals("/project/src/main.phel", loaded.scriptPath)
        assertEmpty(loaded.arguments())
    }

    fun testTheEditorKeepsEveryField() {
        val shown = newConfiguration().apply {
            scriptPath = "/project/src/main.phel"
            programArguments = "\"two words\" -v"
            workingDirectory = "/project"
        }
        val saved = newConfiguration()

        val editor = PhelRunConfigurationEditor(project)
        try {
            editor.resetFrom(shown)
            editor.applyTo(saved)
        } finally {
            Disposer.dispose(editor)
        }

        assertEquals("/project/src/main.phel", saved.scriptPath)
        assertEquals("\"two words\" -v", saved.programArguments)
        assertEquals("/project", saved.workingDirectory)
    }

    fun testRejectsAnUnsetScript() {
        assertEquals("No Phel file specified", validationErrorOf(newConfiguration()))
    }

    fun testRejectsAScriptThatDoesNotExist() {
        val configuration = newConfiguration().apply { scriptPath = "/nowhere/missing.phel" }

        val message = validationErrorOf(configuration)

        assertTrue(message, message.startsWith("Phel file does not exist"))
    }

    fun testRejectsAProjectWithNoPhelBinary() {
        val script = File.createTempFile("phel-run-", ".phel")
        try {
            val configuration = newConfiguration().apply { scriptPath = script.absolutePath }

            val message = validationErrorOf(configuration)

            assertTrue(message, message.startsWith("Phel binary not found"))
        } finally {
            script.delete()
        }
    }

    private fun validationErrorOf(configuration: PhelRunConfiguration): String {
        try {
            configuration.checkConfiguration()
        } catch (e: RuntimeConfigurationError) {
            return e.message.orEmpty()
        }
        fail("expected checkConfiguration to reject this configuration")
        error("unreachable")
    }

    fun testNamesItselfAfterTheScriptFile() {
        val configuration = newConfiguration().apply { scriptPath = "/project/src/main.phel" }

        assertEquals("main.phel", configuration.suggestedName())
    }

    fun testFallsBackToTheProjectRootAsWorkingDirectory() {
        val configuration = newConfiguration().apply { scriptPath = "/project/src/main.phel" }

        assertEquals(project.basePath.orEmpty(), configuration.effectiveWorkingDirectory())
    }

    fun testKeepsAnExplicitWorkingDirectory() {
        val configuration = newConfiguration().apply { workingDirectory = "/elsewhere" }

        assertEquals("/elsewhere", configuration.effectiveWorkingDirectory())
    }
}
