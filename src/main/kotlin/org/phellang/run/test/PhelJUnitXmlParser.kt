package org.phellang.run.test

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

/**
 * Reads the report written by `phel test --reporter=junit-xml --output=<file>`.
 *
 * Throws a [org.xml.sax.SAXException] for a report that is no XML, such as the half of one that a killed run leaves.
 */
object PhelJUnitXmlParser {

    fun parse(xml: String): PhelTestReport {
        if (xml.isBlank()) return PhelTestReport.EMPTY

        val root = documentBuilder().parse(InputSource(StringReader(xml))).documentElement

        val suites = mutableListOf<PhelTestSuite>()
        collectSuites(root, suites)

        return PhelTestReport(suites)
    }

    /** Handles a `<testsuites>` wrapper, a bare `<testsuite>` and nested suites. */
    private fun collectSuites(element: Element, into: MutableList<PhelTestSuite>) {
        if (element.tagName == SUITE) {
            into += PhelTestSuite(element.getAttribute("name"), casesOf(element))
        }

        for (child in element.childElements()) {
            collectSuites(child, into)
        }
    }

    /** Direct children only: a nested suite's cases belong to that suite, not to this one. */
    private fun casesOf(suite: Element): List<PhelTestCase> =
        suite.childElements().filter { it.tagName == CASE }.map { case ->
            PhelTestCase(
                name = case.getAttribute("name"),
                durationSeconds = case.getAttribute("time").toDoubleOrNull(),
                outcome = outcomeOf(case),
            )
        }.let(::foldAssertions)

    /** One case per test: the reporter writes a `<testcase>` for each `is`, all with the name of the `deftest`. */
    private fun foldAssertions(cases: List<PhelTestCase>): List<PhelTestCase> =
        cases.groupBy { it.name }.map { (_, assertions) -> merge(assertions) }

    private fun merge(assertions: List<PhelTestCase>): PhelTestCase {
        if (assertions.size == 1) return assertions.single()

        val durations = assertions.mapNotNull { it.durationSeconds }

        return PhelTestCase(
            name = assertions.first().name,
            durationSeconds = if (durations.isEmpty()) null else durations.sum(),
            outcome = mergedOutcome(assertions.map { it.outcome }),
        )
    }

    /** The worst outcome wins: an error, then a failure. A test counts as skipped only when nothing in it ran. */
    private fun mergedOutcome(outcomes: List<PhelTestCase.Outcome>): PhelTestCase.Outcome {
        val errored = outcomes.filterIsInstance<PhelTestCase.Outcome.Errored>()
        if (errored.isNotEmpty()) {
            return PhelTestCase.Outcome.Errored(
                summarize(errored.map { it.message }, outcomes.size, "errored"),
                errored.joinToString(DETAIL_SEPARATOR) { it.details },
            )
        }

        val failed = outcomes.filterIsInstance<PhelTestCase.Outcome.Failed>()
        if (failed.isNotEmpty()) {
            return PhelTestCase.Outcome.Failed(
                summarize(failed.map { it.message }, outcomes.size, "failed"),
                failed.joinToString(DETAIL_SEPARATOR) { it.details },
            )
        }

        val skipped = outcomes.filterIsInstance<PhelTestCase.Outcome.Skipped>()
        if (skipped.size == outcomes.size) return PhelTestCase.Outcome.Skipped(skipped.first().message)

        return PhelTestCase.Outcome.Passed
    }

    /** The message of a single bad assertion, or how many there were. The details hold every one. */
    private fun summarize(messages: List<String>, total: Int, verb: String): String =
        messages.singleOrNull() ?: "${messages.size} of $total assertions $verb"

    private fun outcomeOf(case: Element): PhelTestCase.Outcome {
        for (child in case.childElements()) {
            val message = child.getAttribute("message")
            val details = child.textContent.orEmpty().trim()

            when (child.tagName) {
                "failure" -> return PhelTestCase.Outcome.Failed(message.ifEmpty { details }, details)
                "error" -> return PhelTestCase.Outcome.Errored(message.ifEmpty { details }, details)
                "skipped" -> return PhelTestCase.Outcome.Skipped(message)
            }
        }

        return PhelTestCase.Outcome.Passed
    }

    private fun Element.childElements(): List<Element> {
        val children = mutableListOf<Element>()
        val nodes = childNodes

        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) children += node as Element
        }

        return children
    }

    /** No doctype and no external entities: a parser that resolves them reads whatever file the document names. */
    private fun documentBuilder() = DocumentBuilderFactory.newInstance().apply {
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
        setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        isXIncludeAware = false
        isExpandEntityReferences = false
    }.newDocumentBuilder()

    private const val SUITE = "testsuite"
    private const val CASE = "testcase"

    private const val DETAIL_SEPARATOR = "\n\n"
}
