package org.phellang.core.cli

import com.intellij.execution.configurations.GeneralCommandLine
import java.io.File
import java.nio.charset.StandardCharsets

/** The command line of a `phel` subcommand. */
object PhelCliCommand {

    /** With the login shell's environment: see [PhelCliEnvironment]. */
    fun of(
        binary: File,
        subcommand: String,
        arguments: List<String>,
        workingDirectory: String,
    ): GeneralCommandLine =
        GeneralCommandLine(binary.absolutePath)
            .withParameters(listOf(subcommand) + arguments)
            .withWorkDirectory(workingDirectory)
            .withCharset(StandardCharsets.UTF_8)
            .withEnvironment(PhelCliEnvironment.loginShellEnvironment())
}
