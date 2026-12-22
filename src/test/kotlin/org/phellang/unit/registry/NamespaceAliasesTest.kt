package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.phellang.registry.Namespace

class NamespaceAliasesTest {

    @Test
    fun `a short namespace names its registry namespace`() {
        assertEquals(Namespace.STRING, Namespace.fromShortName("string"))
        assertEquals(Namespace.HTTP_CLIENT, Namespace.fromShortName("http-client"))
    }

    @Test
    fun `a short namespace is matched case-insensitively`() {
        assertEquals(Namespace.HTTP_CLIENT, Namespace.fromShortName("HTTP-Client"))
    }

    /** Phel declares `(ns phel.http-client)`; `http_client` was the pre-1.0.0-rc3 `api.json` spelling. */
    @Test
    fun `the underscore spelling of http-client names nothing`() {
        assertNull(Namespace.fromShortName("http_client"))
    }

    @Test
    fun `an unknown short namespace names nothing`() {
        assertNull(Namespace.fromShortName("bogus"))
        assertNull(Namespace.fromShortName(""))
    }
}
