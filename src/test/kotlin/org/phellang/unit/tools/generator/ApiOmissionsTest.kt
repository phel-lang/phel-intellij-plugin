package org.phellang.unit.tools.generator

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.tools.generator.ApiOmissions
import org.phellang.tools.model.ApiFunction

class ApiOmissionsTest {

    private fun listed(namespace: String, name: String) =
        ApiFunction(namespace, name, description = "From the API.", signatures = listOf("(f x)"))

    @Test
    fun `an interface the api leaves out is added after what it lists`() {
        val api = listOf(listed("router", "router/router"), listed("json", "json/encode"))

        val completed = ApiOmissions.complete(api)

        assertEquals(api, completed.dropLast(1))
        assertEquals("router/Router", completed.last().name)
        assertEquals("router", completed.last().namespace)
    }

    @Test
    fun `it has no signature because an interface is not called`() {
        val added = ApiOmissions.complete(listOf(listed("router", "router/router"))).last()

        assertTrue(added.signatures.isEmpty())
    }

    @Test
    fun `an entry the api starts to list is kept as the api has it`() {
        val api = listOf(listed("router", "router/router"), listed("router", "router/Router"))

        assertEquals(api, ApiOmissions.complete(api))
    }

    @Test
    fun `nothing is added to a namespace the api no longer has`() {
        val api = listOf(listed("json", "json/encode"))

        assertEquals(api, ApiOmissions.complete(api))
    }
}
