package org.phellang.run.test

/** A parsed `phel test --reporter=junit-xml` report. */
data class PhelTestReport(val suites: List<PhelTestSuite>) {

    companion object {
        val EMPTY = PhelTestReport(emptyList())
    }
}

data class PhelTestSuite(val name: String, val cases: List<PhelTestCase>)

data class PhelTestCase(
    val name: String,
    /** Null when the report omits it. */
    val durationSeconds: Double?,
    val outcome: Outcome,
) {
    val durationMillis: Long? get() = durationSeconds?.let { (it * 1000).toLong() }

    sealed interface Outcome {
        data object Passed : Outcome

        /** [details] is a stack trace or a comparison. */
        data class Failed(val message: String, val details: String) : Outcome

        data class Errored(val message: String, val details: String) : Outcome

        data class Skipped(val message: String) : Outcome
    }
}
