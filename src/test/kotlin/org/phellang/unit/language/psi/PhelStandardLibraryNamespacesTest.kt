package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelStandardLibraryNamespaces

class PhelStandardLibraryNamespacesTest {

    @Test
    fun `a stdlib namespace is filed under its name without phel`() {
        assertEquals("string", PhelStandardLibraryNamespaces.registryNamespaceOf("phel.string"))
        assertEquals("schema.coercer", PhelStandardLibraryNamespaces.registryNamespaceOf("phel.schema.coercer"))
    }

    /** `api.json` spells it `http-client` since Phel 1.0.0-rc3, as every require does. */
    @Test
    fun `a hyphenated stdlib namespace keeps its hyphen`() {
        assertEquals("http-client", PhelStandardLibraryNamespaces.registryNamespaceOf("phel.http-client"))
        assertEquals("http-client", PhelStandardLibraryNamespaces.registryNamespaceOf("phel\\http-client"))
    }

    /** Phel declares `(ns phel.http-client)`; nothing declares `phel.http_client`. */
    @Test
    fun `the underscore spelling of a hyphenated stdlib namespace is no stdlib namespace`() {
        assertNull(PhelStandardLibraryNamespaces.registryNamespaceOf("phel.http_client"))
        assertNull(PhelStandardLibraryNamespaces.fullNameOf("http_client"))
    }

    @Test
    fun `a project namespace has no registry name`() {
        assertNull(PhelStandardLibraryNamespaces.registryNamespaceOf("app.http-client"))
        assertNull(PhelStandardLibraryNamespaces.registryNamespaceOf("http-client"))
    }

    @Test
    fun `the names of Clojure stand for those of Phel`() {
        assertEquals("phel.string", PhelStandardLibraryNamespaces.standardLibraryNamespaceOf("clojure.string"))
        assertEquals("phel.string", PhelStandardLibraryNamespaces.standardLibraryNamespaceOf("clojure\\string"))
        assertEquals("phel.core", PhelStandardLibraryNamespaces.standardLibraryNamespaceOf("clojure.set"))
        assertNull(PhelStandardLibraryNamespaces.standardLibraryNamespaceOf("clojure.zip"))
    }

    /** The list comes from the registry. A namespace that an update of it loses is reported as unknown in a require. */
    @Test
    fun `no standard library namespace is missing`() {
        val namespaces = setOf(
            "phel.ai",
            "phel.async",
            "phel.base64",
            "phel.bench",
            "phel.cli",
            "phel.core",
            "phel.edn",
            "phel.html",
            "phel.http",
            "phel.http-client",
            "phel.json",
            "phel.match",
            "phel.mock",
            "phel.pprint",
            "phel.reader",
            "phel.reflect",
            "phel.repl",
            "phel.router",
            "phel.schema",
            "phel.schema.coercer",
            "phel.schema.explainer",
            "phel.schema.generator",
            "phel.schema.instrument",
            "phel.schema.registry",
            "phel.schema.validator",
            "phel.string",
            "phel.test",
            "phel.test.gen",
            "phel.test.rose",
            "phel.test.selector",
            "phel.test.shrink",
            "phel.trace",
            "phel.transit",
            "phel.walk",
            "phel.watch",
        )

        assertEquals(emptySet<String>(), namespaces - PhelStandardLibraryNamespaces.ALL)
    }

    @Test
    fun `only a namespace of one segment has a short name`() {
        for (namespace in PhelStandardLibraryNamespaces.ALL) {
            val name = namespace.removePrefix("phel.")
            val expected = namespace.takeUnless { '.' in name }

            assertEquals(expected, PhelStandardLibraryNamespaces.fullNameOf(name), name)
        }
    }

    @Test
    fun `a name of something else has no full name`() {
        assertNull(PhelStandardLibraryNamespaces.fullNameOf("unknown"))
        assertNull(PhelStandardLibraryNamespaces.fullNameOf("JSON"))
        assertNull(PhelStandardLibraryNamespaces.fullNameOf("php"))
    }
}
