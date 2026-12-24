package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.registry.Namespace
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionRegistry

/** `updatePhelRegistry` deletes nothing: after an upstream rename, the old namespace file keeps shipping. */
class PhelRegistrySourceTest {

    private val stdlibFunctions: List<PhelFunction> =
        (Namespace.entries - Namespace.PHP_INTEROP - Namespace.PHP_NATIVE).flatMap(PhelFunctionRegistry::getFunctions)

    @Test
    fun `every source link points at the same Phel release`() {
        val releases = stdlibFunctions
            .mapNotNull { RELEASE.find(it.documentation.links.github)?.groupValues?.get(1) }
            .groupingBy { it }
            .eachCount()

        assertEquals(1, releases.size, "registry links span several Phel releases, so a namespace was not regenerated: $releases")
    }

    @Test
    fun `a namespaced function is filed under the namespace its source file declares`() {
        val misfiled = stdlibFunctions
            .filter { it.namespace != CORE }
            .mapNotNull { function ->
                val path = SOURCE_PATH.find(function.documentation.links.github)?.groupValues?.get(1)
                    ?: return@mapNotNull null
                val declared = path.replace('/', '.')
                "${function.name} from $path.phel".takeIf {
                    function.namespace != declared || !function.name.startsWith("$declared/")
                }
            }

        assertTrue(misfiled.isEmpty(), "registry names that no require of their namespace produces: $misfiled")
    }

    @Test
    fun `every callable function of phel test has a signature`() {
        val unsigned = PhelFunctionRegistry.getFunctions(Namespace.TEST)
            // `-methods` and `-prefers` are multimethod tables, not callables: api.json gives them no signature.
            .filterNot { "*" in it.name || it.name.endsWith("-methods") || it.name.endsWith("-prefers") }
            .filter { it.signature.isBlank() }

        assertEquals(emptyList<String>(), unsigned.map { it.name })
    }

    @Test
    fun `most functions of every namespace are documented`() {
        val undocumented = stdlibFunctions.groupBy { it.namespace }
            .filterValues { functions -> functions.count { it.documentation.summary.isBlank() } * 2 >= functions.size }

        assertEquals(emptySet<String>(), undocumented.keys)
    }

    private companion object {
        const val CORE = "core"
        val RELEASE = Regex("""/phel-lang/blob/([^/]+)/""")
        val SOURCE_PATH = Regex("""/phel-lang/blob/[^/]+/src/phel/(.+?)\.phel""")
    }
}
