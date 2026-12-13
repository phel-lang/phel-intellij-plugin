package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.registry.Namespace
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionRegistry

/**
 * The generated registry agrees with the Phel sources it documents.
 *
 * `updatePhelRegistry` rewrites only the namespaces `NamespaceConfig` knows, and deletes nothing. When
 * Phel 1.0.0-rc3 renamed `api.json`'s `http_client` to `http-client`, the generator skipped it with a
 * warning and the old file kept shipping: `http_client/get`, documented from v0.54.0, a spelling no
 * require of `phel.http-client` produces.
 */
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

    private companion object {
        const val CORE = "core"
        val RELEASE = Regex("""/phel-lang/blob/([^/]+)/""")
        val SOURCE_PATH = Regex("""/phel-lang/blob/[^/]+/src/phel/(.+?)\.phel""")
    }
}
