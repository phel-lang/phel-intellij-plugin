package org.phellang.tools

import org.phellang.tools.generator.ApiOmissions
import org.phellang.tools.generator.PhelRegistryGenerator
import org.phellang.tools.generator.RegistryFile
import org.phellang.tools.http.ApiFetcher

/** Regenerates `registry/phel.tsv` from https://phel-lang.org/api.json. Usage: `./gradlew updatePhelRegistry` */
fun main() {
    val apiFunctions = ApiOmissions.complete(ApiFetcher().fetchApiFunctions())

    println("Functions by namespace:")
    apiFunctions.groupBy { it.namespace }.toSortedMap().forEach { (namespace, functions) ->
        println("  $namespace: ${functions.size}")
    }

    val release = PhelRegistryGenerator.releaseOf(apiFunctions)
    RegistryFile("phel.tsv").write(
        source = listOf(
            "Written by `./gradlew updatePhelRegistry`, do not edit by hand.",
            "The standard library of Phel $release, from https://phel-lang.org/api.json.",
        ),
        lines = PhelRegistryGenerator.linesFor(apiFunctions),
    )
}
