package org.phellang.run.execution

import com.intellij.execution.configurations.GeneralCommandLine
import org.phellang.core.cli.PhelCliCommand
import java.io.File

/** The `phel` command lines, as documented at https://phel-lang.org/documentation/tooling/cli-commands/ */
object PhelRunCommandLine {

    /**
     * `phel run [options] [--] <path> [<argv>...]`. Without the `--`, `phel` would read an argument such as `-v` as
     * its own option.
     */
    fun run(
        binary: File,
        scriptPath: String,
        workingDirectory: String,
        arguments: List<String> = emptyList(),
    ): GeneralCommandLine {
        val positional = if (arguments.isEmpty()) listOf(scriptPath) else listOf(END_OF_OPTIONS, scriptPath) + arguments

        return PhelCliCommand.of(binary, "run", positional, workingDirectory)
    }

    fun repl(binary: File, workingDirectory: String): GeneralCommandLine =
        PhelCliCommand.of(binary, "repl", emptyList(), workingDirectory)

    /**
     * `phel test [options] [--] [<paths>...]`. Without paths it runs the whole suite.
     *
     * With a [reportFile], the `default` reporter still writes to the console. A [filter] has to be anchored, see
     * [exactNameFilter].
     *
     * Do not add `--ns`: `phel` compares it with a namespace derived from the file's location, not its `(ns ...)` form.
     * `tests/html.phel` with `(ns test.html)` counts as `tests.html`, and a wrong namespace silently selects nothing.
     */
    fun test(
        binary: File,
        paths: List<String>,
        workingDirectory: String,
        reportFile: File? = null,
        filter: String? = null,
    ): GeneralCommandLine {
        val reporters = if (reportFile == null) {
            emptyList()
        } else {
            listOf("--reporter=default", "--reporter=junit-xml", "$OUTPUT_OPTION${reportFile.absolutePath}")
        }

        val selectors = if (filter.isNullOrBlank()) emptyList() else listOf("$FILTER_OPTION$filter")

        return PhelCliCommand.of(binary, "test", reporters + selectors + paths, workingDirectory)
    }

    /**
     * A pattern for `--filter` that selects [testName] only. `phel` takes a bare name as a substring, so `basic-tags`
     * would also run `basic-tags-extended`. Text between slashes is used as a PCRE pattern (`compile-filter-regex` in
     * `phel/test/selector.phel`).
     *
     * Not [Regex.escape]: a `/` inside its `\Q...\E` would still end the pattern. Characters above ASCII have no
     * special meaning in PCRE, and a backslash before one is unsafe.
     */
    fun exactNameFilter(testName: String): String =
        testName.map { char ->
            when {
                char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char == '_' -> char.toString()
                char.code > 127 -> char.toString()
                else -> "\\$char"
            }
        }.joinToString("", prefix = "/^", postfix = "$/")

    /** Where `junit-xml` writes. The process handler reads it back from the command line. */
    const val OUTPUT_OPTION = "--output="

    private const val FILTER_OPTION = "--filter="

    /** Everything after this is positional, whatever it starts with. */
    private const val END_OF_OPTIONS = "--"
}
