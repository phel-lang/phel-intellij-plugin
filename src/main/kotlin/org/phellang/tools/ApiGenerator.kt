package org.phellang.tools

import org.phellang.tools.generator.ApiOmissions
import org.phellang.tools.generator.KotlinCodeGenerator
import org.phellang.tools.generator.RegistryWiringGenerator
import org.phellang.tools.http.ApiFetcher
import java.io.File

/** Regenerates the Phel function registry from https://phel-lang.org/api.json. Usage: `./gradlew updatePhelRegistry` */
fun main() {
    println("=".repeat(60))
    println("Phel Function Registry Generator")
    println("=".repeat(60))
    println()

    val outputDir = determineOutputDirectory()
    println("Output directory: ${outputDir.absolutePath}")
    println()

    val fetcher = ApiFetcher()
    val apiFunctions = ApiOmissions.complete(fetcher.fetchApiFunctions())

    println()
    println("Functions by namespace:")
    apiFunctions.groupBy { it.namespace }.toSortedMap().forEach { (namespace, functions) ->
        println("  $namespace: ${functions.size} functions")
    }
    println()

    println("Generating Kotlin files...")
    val dataDir = File(outputDir, "data").apply { mkdirs() }
    val generator = KotlinCodeGenerator(dataDir)
    generator.generate(apiFunctions)

    RegistryWiringGenerator(outputDir).generate()

    println()
    println("=".repeat(60))
    println("Generation complete!")
    println("Total functions processed: ${apiFunctions.size}")
    println("=".repeat(60))
}

private fun determineOutputDirectory(): File {
    // Does not ask for registry/data: the generator has to work when that directory is gone.
    if (!File("src/main/kotlin/org/phellang").isDirectory) {
        throw IllegalStateException(
            "Could not find output directory. Please run this tool from the project root directory."
        )
    }
    return File("src/main/kotlin/org/phellang/registry").apply { mkdirs() }
}
