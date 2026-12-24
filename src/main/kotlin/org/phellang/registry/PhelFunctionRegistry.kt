package org.phellang.registry

import org.jetbrains.annotations.TestOnly

/**
 * The functions of Phel's standard library and of PHP, from the files that `updatePhelRegistry` and
 * `updatePhpRegistry` write.
 */
object PhelFunctionRegistry {

    private val FILES = listOf("/registry/phel.tsv", "/registry/php.tsv")

    val functions: List<PhelFunction> =
        FILES.flatMap { file -> readLines(file) { it.map(PhelRegistryLine::readFunction).toList() } }

    private val functionsByName: Map<String, PhelFunction> = functions.associateBy { it.name }

    private val functionsByNamespace: Map<String, List<PhelFunction>> = functions.groupBy { it.namespace }

    private val unqualifiedNames: Set<String> = functions.mapTo(HashSet()) { it.name.substringAfter("/") }

    /** As `api.json` names them: `string`, `schema.coercer`. */
    val namespaces: Set<String> get() = functionsByNamespace.keys

    fun getFunctionsIn(namespace: String): List<PhelFunction> = functionsByNamespace[namespace].orEmpty()

    fun getFunction(name: String): PhelFunction? = testFunctionsByName[name] ?: functionsByName[name]

    /** [name] is given without its namespace. */
    fun hasFunctionCalled(name: String): Boolean =
        name in unqualifiedNames || testFunctionsByName.keys.any { it.substringAfter("/") == name }

    /** Reads the file again: hover asks for one function at a time, and the texts take more room than all the rest. */
    fun docOf(function: PhelFunction): PhelFunctionDoc {
        val start = PhelRegistryLine.startOf(function)

        return FILES.firstNotNullOf { file -> readLines(file) { lines -> lines.firstOrNull { it.startsWith(start) } } }
            .let(PhelRegistryLine::readDoc)
    }

    private fun <T> readLines(file: String, read: (Sequence<String>) -> T): T =
        PhelFunctionRegistry::class.java.getResourceAsStream(file)!!.bufferedReader()
            .useLines { lines -> read(lines.filterNot { it.startsWith("#") }) }

    // Test-only: api.json carries almost no deprecations, so tests install their own. Only [getFunction] and
    // [hasFunctionCalled] read them; completion does not.

    private var testFunctionsByName: Map<String, PhelFunction> = emptyMap()

    /** Pair with [clearTestFunctions]: the registry is shared by all tests. */
    @TestOnly
    fun installTestFunctions(overlay: List<PhelFunction>) {
        testFunctionsByName = overlay.associateBy { it.name }
    }

    @TestOnly
    fun clearTestFunctions() {
        testFunctionsByName = emptyMap()
    }
}
