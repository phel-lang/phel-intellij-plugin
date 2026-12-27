package org.phellang.integration.run

import com.intellij.execution.configurations.RuntimeConfigurationError
import com.intellij.openapi.util.JDOMExternalizerUtil
import org.jdom.Element
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.run.PhelReplConfiguration
import org.phellang.run.PhelRunConfigurationType
import org.phellang.run.PhelTestConfiguration

class PhelReplAndTestConfigurationTest : PhelIntegrationTestCase() {

    private val type get() = PhelRunConfigurationType.getInstance()

    private fun replConfiguration() = PhelReplConfiguration(project, type.configurationFactories[1], "Phel REPL")

    private fun testConfiguration() = PhelTestConfiguration(project, PhelRunConfigurationType.testFactory(), "Phel tests")

    /** They are saved in the files of the user: another id orphans the configurations that use it. */
    fun testTheIdsOfTheTypeAndItsKinds() {
        assertEquals("PhelRunConfiguration", type.id)
        assertEquals(listOf("Phel", "PhelRepl", "PhelTest"), type.configurationFactories.map { it.id })
    }

    fun testReplRoundTripsThroughXml() {
        val saved = replConfiguration().apply { workingDirectory = "/project" }
        val element = Element("configuration")
        saved.writeExternal(element)

        val loaded = replConfiguration()
        loaded.readExternal(element)

        assertEquals("/project", loaded.workingDirectory)
    }

    fun testTestConfigurationRunsEverythingByDefault() {
        val configuration = testConfiguration()

        assertEmpty(configuration.paths())
        assertEquals("All tests", configuration.suggestedName())
    }

    fun testTestConfigurationIgnoresStrayWhitespace() {
        val configuration = testConfiguration().apply { testPaths = "  \n tests/a.phel \n " }

        assertEquals(listOf("tests/a.phel"), configuration.paths())
    }

    fun testTestConfigurationKeepsAPathContainingSpacesIntact() {
        val spaced = "/Users/me/My Projects/app/tests/html.phel"
        val configuration = testConfiguration().apply { setPaths(listOf(spaced)) }

        assertEquals(listOf(spaced), configuration.paths())
        assertEquals("Tests: html.phel", configuration.suggestedName())
    }

    fun testTestConfigurationNamesItselfAfterSeveralSpacedPaths() {
        val configuration = testConfiguration().apply {
            setPaths(listOf("/My Projects/app/tests/a.phel", "/My Projects/app/tests/b.phel"))
        }

        assertEquals("Tests: a.phel b.phel", configuration.suggestedName())
    }

    fun testTestConfigurationNamesItselfAfterASingleTest() {
        val configuration = testConfiguration().apply {
            testPaths = "/project/tests/html.phel"
            testName = "basic-tags"
        }

        assertEquals("basic-tags", configuration.suggestedName())
    }

    fun testTestConfigurationRoundTripsThroughXml() {
        val saved = testConfiguration().apply {
            testPaths = "/project/tests/html.phel"
            testName = "basic-tags"
            workingDirectory = "/project"
        }
        val element = Element("configuration")
        saved.writeExternal(element)

        val loaded = testConfiguration()
        loaded.readExternal(element)

        assertEquals("/project/tests/html.phel", loaded.testPaths)
        assertEquals("basic-tags", loaded.testName)
        assertEquals("/project", loaded.workingDirectory)
    }

    /** A configuration saved without the test fields must load as a whole-file run, with no filter. */
    fun testTestConfigurationLoadsAnElementSavedBeforeTheTestFieldsExisted() {
        val element = Element("configuration")
        JDOMExternalizerUtil.writeField(element, "TEST_PATHS", "tests/a.phel")

        val loaded = testConfiguration()
        loaded.readExternal(element)

        assertEquals("tests/a.phel", loaded.testPaths)
        assertEquals("", loaded.testName)
    }

    /** Saved configurations may hold unquoted paths separated by spaces, under the same key. */
    fun testTestConfigurationStillReadsUnquotedLegacyPaths() {
        val element = Element("configuration")
        JDOMExternalizerUtil.writeField(element, "TEST_PATHS", "tests/a.phel tests/b.phel")

        val loaded = testConfiguration()
        loaded.readExternal(element)

        assertEquals(listOf("tests/a.phel", "tests/b.phel"), loaded.paths())
    }

    fun testBothRejectAProjectWithNoPhelBinary() {
        for (configuration in listOf(replConfiguration(), testConfiguration())) {
            val message = try {
                configuration.checkConfiguration()
                null
            } catch (e: RuntimeConfigurationError) {
                e.message
            }

            assertNotNull("expected ${configuration.javaClass.simpleName} to reject a binary-less project", message)
            assertTrue(message!!, message.startsWith("Phel binary not found"))
        }
    }
}
