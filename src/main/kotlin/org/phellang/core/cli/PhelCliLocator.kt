package org.phellang.core.cli

import java.io.File

object PhelCliLocator {

    private val PROJECT_CANDIDATES = listOf("bin/phel", "vendor/bin/phel")

    private const val EXECUTABLE_NAME = "phel"

    const val NOT_FOUND_MESSAGE =
        "Phel binary not found. Looked for ./bin/phel and ./vendor/bin/phel relative to project root, then PATH."

    /** The project's own `phel` comes first: it may pin another version than the one on the `PATH`. */
    fun locate(basePath: String): File? = locate(basePath, loginShellPathEntries())

    /** Takes the `PATH` entries, so that a test does not depend on a `phel` installed on the machine. */
    internal fun locate(basePath: String, pathEntries: List<String>): File? =
        locateInProject(basePath) ?: locateOnPath(pathEntries)

    private fun locateInProject(basePath: String): File? =
        PROJECT_CANDIDATES.asSequence()
            .map { File(basePath, it) }
            .firstOrNull { it.isExecutableFile() }

    private fun locateOnPath(pathEntries: List<String>): File? =
        pathEntries.asSequence()
            .map { File(it, EXECUTABLE_NAME) }
            .firstOrNull { it.isExecutableFile() }

    /** Of the login shell, for the reason [PhelCliEnvironment] gives. */
    private fun loginShellPathEntries(): List<String> =
        PhelCliEnvironment.loginShellEnvironment()["PATH"]
            ?.split(File.pathSeparatorChar)
            ?.filter { it.isNotBlank() }
            .orEmpty()

    private fun File.isExecutableFile(): Boolean = isFile && canExecute()
}
