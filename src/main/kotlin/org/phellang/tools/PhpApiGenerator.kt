package org.phellang.tools

import org.phellang.tools.generator.PhpDocParser
import org.phellang.tools.generator.PhpRegistryGenerator
import org.phellang.tools.http.PhpDocFetcher
import java.io.File
import kotlin.system.exitProcess

/**
 * Regenerates `registry/PhpNativeFunctions.kt` from the official PHP documentation (php/doc-en).
 *
 * Usage: `./gradlew updatePhpRegistry`
 *
 * Scope is the docs sections of the extensions in the official PHP Docker image (see [CORE_EXTENSIONS]), plus
 * [CORE_FUNCTIONS_OF_OPTIONAL_EXTENSIONS]; widen coverage by adding an extension directory name. This is separate
 * from `updatePhelRegistry`, which owns the api.json-driven files under `registry/data/`.
 */
private val CORE_EXTENSIONS = setOf(
    "strings", "array", "math", "json", "var", "ctype",
    "datetime", "filesystem", "pcre", "url", "funchand", "classobj",
    "mbstring", "spl", "random", "hash", "mhash", "password", "misc", "info",
    "errorfunc", "outcontrol", "exec", "network", "dir", "mail", "stream",
    "filter", "iconv", "curl", "session", "openssl", "sodium", "zlib",
    "posix", "readline", "fileinfo", "tokenizer", "libxml", "simplexml",
    "xml", "xmlwriter", "dom", "pdo", "opcache",
)

/** What every PHP has although the docs list it under an extension that is optional, by that extension's directory. */
private val CORE_FUNCTIONS_OF_OPTIONAL_EXTENSIONS = mapOf(
    "image" to setOf(
        "getimagesize", "getimagesizefromstring", "image_type_to_extension", "image_type_to_mime_type",
        "iptcembed", "iptcparse",
    ),
    "sem" to setOf("ftok"),
)

fun main() {
    println("=".repeat(60))
    println("PHP Native Function Registry Generator (php/doc-en)")
    println("=".repeat(60))

    try {
        val registryDir = registryDirectory()

        val snapshot = PhpDocFetcher(CORE_EXTENSIONS + CORE_FUNCTIONS_OF_OPTIONAL_EXTENSIONS.keys).fetch()

        val functions = PhpDocParser.parse(snapshot.pages)
            .filter { CORE_FUNCTIONS_OF_OPTIONAL_EXTENSIONS[it.extension]?.contains(it.name) ?: true }
            .sortedBy { it.name }
        println("Parsed ${functions.size} functions")

        PhpRegistryGenerator(registryDir).generate(functions, snapshot.ref)

        println("=".repeat(60))
        println("Done. ${functions.size} native PHP functions generated.")
        println("=".repeat(60))
    } catch (e: Exception) {
        System.err.println("Error: ${e.message}")
        e.printStackTrace()
        exitProcess(1)
    }
}

private fun registryDirectory(): File {
    val dir = File("src/main/kotlin/org/phellang/registry")
    check(dir.isDirectory) { "Run from the project root: ${dir.absolutePath} not found" }
    return dir
}
