package org.phellang.tools.generator

import org.phellang.registry.PhelRegistryLine
import java.io.File

/** A file that the plugin reads its functions from. */
class RegistryFile(private val name: String) {

    /** [source] says at the top where the functions come from. */
    fun write(source: List<String>, lines: List<String>) {
        check(DIRECTORY.isDirectory) { "Run from the project root: ${DIRECTORY.absolutePath} not found" }

        val comments = source + "Each line has: ${PhelRegistryLine.COLUMNS}."
        File(DIRECTORY, name).writeText((comments.map { "# $it" } + lines).joinToString("\n", postfix = "\n"))
        println("Wrote $name (${lines.size} functions)")
    }

    private companion object {
        val DIRECTORY = File("src/main/resources/registry")
    }
}
