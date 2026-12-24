package org.phellang.tools

import org.phellang.tools.generator.PhpDocParser
import org.phellang.tools.generator.PhpRegistryGenerator
import org.phellang.tools.generator.RegistryFile
import org.phellang.tools.http.PhpDocFetcher

/** The php/doc-en directories of the extensions in the official PHP Docker image. Add a name to cover another one. */
private val CORE_EXTENSIONS = setOf(
    "strings", "array", "math", "json", "var", "ctype",
    "datetime", "filesystem", "pcre", "url", "funchand", "classobj",
    "mbstring", "spl", "random", "hash", "mhash", "password", "misc", "info",
    "errorfunc", "outcontrol", "exec", "network", "dir", "mail", "stream",
    "filter", "iconv", "curl", "session", "openssl", "sodium", "zlib",
    "posix", "readline", "fileinfo", "tokenizer", "libxml", "simplexml",
    "xml", "xmlwriter", "dom", "pdo", "opcache",
)

/** Functions that every PHP has, although the docs list them under an optional extension, by its directory. */
private val CORE_FUNCTIONS_OF_OPTIONAL_EXTENSIONS = mapOf(
    "image" to setOf(
        "getimagesize", "getimagesizefromstring", "image_type_to_extension", "image_type_to_mime_type",
        "iptcembed", "iptcparse",
    ),
    "sem" to setOf("ftok"),
)

/** Regenerates `registry/php.tsv` from the PHP documentation. Usage: `./gradlew updatePhpRegistry` */
fun main() {
    val snapshot = PhpDocFetcher(CORE_EXTENSIONS + CORE_FUNCTIONS_OF_OPTIONAL_EXTENSIONS.keys).fetch()
    val functions = PhpDocParser.parse(snapshot.pages)
        .filter { CORE_FUNCTIONS_OF_OPTIONAL_EXTENSIONS[it.extension]?.contains(it.name) ?: true }

    RegistryFile("php.tsv").write(
        source = listOf(
            "Written by `./gradlew updatePhpRegistry`, do not edit by hand.",
            "Summaries and signatures come from the PHP Documentation, https://github.com/php/doc-en, at commit",
            "${snapshot.ref}, licensed under CC-BY 3.0,",
            "https://creativecommons.org/licenses/by/3.0/legalcode. Hover links each function to its page on php.net.",
        ),
        lines = PhpRegistryGenerator.linesFor(functions),
    )
}
