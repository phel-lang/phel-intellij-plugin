package org.phellang.integration.run

import com.intellij.execution.RunManager
import com.intellij.execution.actions.ConfigurationContext
import com.intellij.execution.configurations.RunConfiguration
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.run.PhelRunConfiguration
import org.phellang.run.PhelRunConfigurationType
import org.phellang.run.PhelTestConfiguration

class PhelTestConfigurationProducerTest : PhelIntegrationTestCase() {

    private val testFile = """
        (ns test.html
          (:require phel.test :refer [deftest is]))

        (deftest basic-tags
          (is (= "<div></div>" (html [:div]))))

        (deftest empty-tags
          (is (= "<h1></h1>" (html [:h1]))))
    """.trimIndent()

    private fun contextAt(text: String, marker: String): ConfigurationContext {
        val file = myFixture.configureByText("html.phel", text)
        val offset = text.indexOf(marker)
        assertTrue("marker '$marker' not found in fixture", offset >= 0)

        return ConfigurationContext(file.findElementAt(offset)!!)
    }

    private fun configurationAt(text: String, marker: String): RunConfiguration? =
        contextAt(text, marker).configurationsFromContext?.firstOrNull()?.configuration

    private fun testConfigurationAt(text: String, marker: String): PhelTestConfiguration {
        val configuration = configurationAt(text, marker)
        assertInstanceOf(configuration, PhelTestConfiguration::class.java)
        return configuration as PhelTestConfiguration
    }

    fun testTheNamespaceFormRunsTheWholeFile() {
        val configuration = testConfigurationAt(testFile, "(ns")

        assertEquals("", configuration.testName)
        assertEquals("Tests: html.phel", configuration.name)
        assertEquals(listOf(myFixture.file.virtualFile.path), configuration.paths())
    }

    fun testAContextInsideATestRunsOnlyThatTest() {
        val configuration = testConfigurationAt(testFile, "basic-tags")

        assertEquals("basic-tags", configuration.testName)
        assertEquals("basic-tags", configuration.name)
    }

    fun testTheDeepestPartOfATestStillRunsThatTest() {
        val configuration = testConfigurationAt(testFile, "\"<div></div>\"")

        assertEquals("basic-tags", configuration.testName)
    }

    fun testTheWorkingDirectoryIsTheProjectRoot() {
        val configuration = testConfigurationAt(testFile, "(ns")

        assertEquals(project.basePath.orEmpty(), configuration.workingDirectory)
    }

    fun testANonTestFileStillProducesARunConfiguration() {
        val configuration = configurationAt("(ns app.html)\n\n(defn greet [] \"hi\")\n", "(ns")

        assertInstanceOf(configuration, PhelRunConfiguration::class.java)
    }

    fun testAFileThatOnlyLooksLikeATestStillProducesARunConfiguration() {
        val configuration = configurationAt("(ns app.html)\n\n(deftest basic-tags\n  (is true))\n", "basic-tags")

        assertInstanceOf(configuration, PhelRunConfiguration::class.java)
    }

    /** The three kinds share one type, so the IDE asks each producer about the saved ones of the others too. */
    fun testRunningAgainTakesTheConfigurationOfTheFirstRun() {
        val saved = RunManager.getInstance(project)
        for (kind in PhelRunConfigurationType.getInstance().configurationFactories) {
            saved.addConfiguration(saved.createConfiguration("Another ${kind.name}", kind))
        }

        for ((text, marker) in listOf(
            testFile to "basic-tags", testFile to "empty-tags", testFile to "(ns", "(ns app.html)" to "(ns",
        )) {
            assertNull(marker, contextAt(text, marker).findExisting())

            val first = contextAt(text, marker).configurationsFromContext!!.first().configurationSettings
            saved.addConfiguration(first)

            assertSame(marker, first, contextAt(text, marker).findExisting())
        }
    }

    override fun tearDown() {
        try {
            RunManager.getInstance(project).run { allSettings.forEach(::removeConfiguration) }
        } finally {
            super.tearDown()
        }
    }
}
