package org.phellang.run.test

/** Writes a test report as the service messages that the platform's test runner reads from the process output. */
object PhelTestServiceMessages {

    fun render(report: PhelTestReport): List<String> = buildList {
        for (suite in report.suites) {
            add(message("testSuiteStarted", "name" to suite.name, "locationHint" to locationOf(suite.name)))
            for (case in suite.cases) addAll(render(suite.name, case))
            add(message("testSuiteFinished", "name" to suite.name))
        }
    }

    /** `phel://<namespace>[/<test>]`, which [PhelTestLocator] resolves. A suite is named after its Phel namespace. */
    private fun locationOf(vararg segments: String): String =
        segments.joinToString("/", prefix = "${PhelTestLocator.PROTOCOL}://")

    private fun render(suiteName: String, case: PhelTestCase): List<String> = buildList {
        add(message("testStarted", "name" to case.name, "locationHint" to locationOf(suiteName, case.name)))

        when (val outcome = case.outcome) {
            is PhelTestCase.Outcome.Passed -> Unit

            is PhelTestCase.Outcome.Skipped ->
                add(message("testIgnored", "name" to case.name, "message" to outcome.message))

            is PhelTestCase.Outcome.Failed ->
                add(message("testFailed", "name" to case.name, "message" to outcome.message, "details" to outcome.details))

            // `error='true'` is what separates a crash from a failed assertion in the tree.
            is PhelTestCase.Outcome.Errored ->
                add(
                    message(
                        "testFailed",
                        "name" to case.name,
                        "message" to outcome.message,
                        "details" to outcome.details,
                        "error" to "true",
                    )
                )
        }

        val duration = case.durationMillis
        if (duration == null) {
            add(message("testFinished", "name" to case.name))
        } else {
            add(message("testFinished", "name" to case.name, "duration" to duration.toString()))
        }
    }

    private fun message(name: String, vararg attributes: Pair<String, String>): String {
        val rendered = attributes.joinToString(" ") { (key, value) -> "$key='${escape(value)}'" }

        return "##teamcity[$name $rendered]"
    }

    /** The escapes that service messages require. */
    private fun escape(value: String): String = buildString {
        for (character in value) {
            when (character) {
                '|' -> append("||")
                '\'' -> append("|'")
                '\n' -> append("|n")
                '\r' -> append("|r")
                '[' -> append("|[")
                ']' -> append("|]")
                else -> append(character)
            }
        }
    }
}
