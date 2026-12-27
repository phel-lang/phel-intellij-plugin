package org.phellang.unit.actions.namespace

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.phellang.actions.namespace.PhelNamespaceGenerator

class PhelNamespaceGeneratorTest {

    @ParameterizedTest
    @CsvSource(
        "/work/app,            user.phel, user",
        "/work/app,            user,      user",
        "/work/app/src,        user.phel, user",
        "/work/app/modules,    user.phel, modules.user",
        "/work/app/src/main/a, user.phel, a.user",
        "/work/app/src/a/b/c,  user.phel, a.b.c.user",
        "/work/app/public/a,   user.phel, a.user",
        "/work/app/tests/a,    user.phel, a.user",
        // Only the folders in front of the code are left out.
        "/work/app/src/a/src,  user.phel, a.src.user",
        "/work/app/src/a,      user.service,      a.user.service",
        "/work/app/src/a,      user.service.phel, a.user.service",
        "/elsewhere/lib,       user.phel, lib.user",
        "/work/app-lib/src/a,  user.phel, a.user",
    )
    fun `the namespace follows the folders below the source root`(directory: String, file: String, namespace: String) {
        assertEquals(namespace, PhelNamespaceGenerator().generateNamespace("/work/app", directory, file))
    }

    @Test
    fun `without a project folder the name is all there is`() {
        assertEquals("user", PhelNamespaceGenerator().generateNamespace(null, "/work/app/src/a", "user.phel"))
    }
}
