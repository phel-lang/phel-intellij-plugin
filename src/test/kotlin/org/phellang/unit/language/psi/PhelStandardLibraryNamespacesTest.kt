package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelStandardLibraryNamespaces

class PhelStandardLibraryNamespacesTest {

    @Nested
    inner class RegistryNamespaceOf {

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
            assertFalse(PhelStandardLibraryNamespaces.isStandardLibrary("phel.http_client"))
            assertNull(PhelStandardLibraryNamespaces.fullNameOf("http_client"))
        }

        @Test
        fun `a project namespace has no registry name`() {
            assertNull(PhelStandardLibraryNamespaces.registryNamespaceOf("app.http-client"))
            assertNull(PhelStandardLibraryNamespaces.registryNamespaceOf("http-client"))
        }
    }

    @Nested
    inner class IsStandardLibrary {

        @Test
        fun `recognizes standard library namespaces`() {
            assertTrue(PhelStandardLibraryNamespaces.isStandardLibrary("phel.string"))
            assertTrue(PhelStandardLibraryNamespaces.isStandardLibrary("phel.json"))
            assertTrue(PhelStandardLibraryNamespaces.isStandardLibrary("phel.core"))
            assertTrue(PhelStandardLibraryNamespaces.isStandardLibrary("phel.http"))
            assertTrue(PhelStandardLibraryNamespaces.isStandardLibrary("phel.html"))
        }

        @Test
        fun `rejects non-standard namespaces`() {
            assertFalse(PhelStandardLibraryNamespaces.isStandardLibrary("phel-project\\utils"))
            assertFalse(PhelStandardLibraryNamespaces.isStandardLibrary("my-app\\core"))
            assertFalse(PhelStandardLibraryNamespaces.isStandardLibrary("string"))
        }
    }

    @Nested
    inner class StandardLibraryNamespaces {

        @Test
        fun `all expected standard library namespaces are defined`() {
            val expected = setOf(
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
            assertEquals(expected, PhelStandardLibraryNamespaces.ALL)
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
        fun `fullNameOf returns correct namespace`() {
            assertEquals("phel.string", PhelStandardLibraryNamespaces.fullNameOf("string"))
            assertEquals("phel.json", PhelStandardLibraryNamespaces.fullNameOf("json"))
            assertEquals("phel.core", PhelStandardLibraryNamespaces.fullNameOf("core"))
        }

        @Test
        fun `fullNameOf is case insensitive`() {
            assertEquals("phel.string", PhelStandardLibraryNamespaces.fullNameOf("STRING"))
            assertEquals("phel.json", PhelStandardLibraryNamespaces.fullNameOf("JSON"))
        }

        @Test
        fun `fullNameOf returns null for unknown`() {
            assertNull(PhelStandardLibraryNamespaces.fullNameOf("unknown"))
            assertNull(PhelStandardLibraryNamespaces.fullNameOf("php"))
        }
    }
}
