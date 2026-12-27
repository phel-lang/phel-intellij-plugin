package org.phellang.unit.run

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.util.EnvironmentUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.run.execution.PhelRunCommandLine
import java.io.File
import java.nio.charset.StandardCharsets

/** The command lines of https://phel-lang.org/documentation/tooling/cli-commands/ */
class PhelRunCommandLineTest {

    private val binary = File("/project/vendor/bin/phel")
    private val script = "/project/src/main.phel"
    private val workingDir = "/project"

    private fun assertArguments(command: GeneralCommandLine, vararg expected: String) {
        assertEquals(listOf(binary.absolutePath) + expected, command.getCommandLineList(null))
    }

    /** `phel run [options] [--] <path> [<argv>...]`: the `--` keeps an argument like `-v` from `phel` itself. */
    @Test
    fun `runs a file, with its arguments behind a separator`() {
        assertArguments(PhelRunCommandLine.run(binary, script, workingDir), "run", script)
        assertArguments(
            PhelRunCommandLine.run(binary, script, workingDir, listOf("two words", "-v")),
            "run", "--", script, "two words", "-v",
        )
    }

    @Test
    fun `starts a REPL`() {
        assertArguments(PhelRunCommandLine.repl(binary, workingDir), "repl")
    }

    @Test
    fun `tests everything, or the given paths`() {
        assertArguments(PhelRunCommandLine.test(binary, emptyList(), workingDir), "test")
        assertArguments(
            PhelRunCommandLine.test(binary, listOf("tests/a.phel", "/My Projects/b.phel"), workingDir, filter = ""),
            "test", "tests/a.phel", "/My Projects/b.phel",
        )
    }

    /** `phel test [options] [--] [<paths>...]` */
    @Test
    fun `asks for a report and for one test before the paths`() {
        val report = File("/tmp/phel-report.xml")

        assertArguments(
            PhelRunCommandLine.test(binary, listOf("tests/html.phel"), workingDir, report, PhelRunCommandLine.exactNameFilter("adds")),
            "test", "--reporter=default", "--reporter=junit-xml", "--output=${report.absolutePath}", "--filter=/^adds$/", "tests/html.phel",
        )
    }

    /** The IDE's own `PATH` may lack `php`, which `vendor/bin/phel` needs, so the environment of the shell is used. */
    @Test
    fun `every command runs in the working directory with the environment of the shell`() {
        for (command in listOf(
            PhelRunCommandLine.run(binary, script, workingDir),
            PhelRunCommandLine.repl(binary, workingDir),
            PhelRunCommandLine.test(binary, emptyList(), workingDir),
        )) {
            assertEquals(File(workingDir), command.workDirectory)
            assertEquals(StandardCharsets.UTF_8, command.charset)
            assertEquals(emptyMap<String, String>(), EnvironmentUtil.getEnvironmentMap() - command.environment.keys)
        }
    }

    /**
     * `compile-filter-regex` in `phel/test/selector.phel` reads a text between slashes as PCRE and anything else as a
     * substring, so that `adds` would also run `adds-more`. `\Q...\E` does not protect the slash.
     */
    @Test
    fun `the filter for one test is a pattern of its whole name`() {
        val filters = mapOf(
            "basic-tags" to "/^basic\\-tags$/",
            "empty?" to "/^empty\\?$/",
            "parse*" to "/^parse\\*$/",
            "a.b" to "/^a\\.b$/",
            "x+y" to "/^x\\+y$/",
            "a/b" to "/^a\\/b$/",
            "abc_123" to "/^abc_123$/",
            "größe" to "/^größe$/",
        )

        assertEquals(filters, filters.keys.associateWith(PhelRunCommandLine::exactNameFilter))
    }
}
