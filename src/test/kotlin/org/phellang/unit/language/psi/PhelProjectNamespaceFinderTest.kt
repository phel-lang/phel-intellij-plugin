package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.registry.Namespace

class PhelProjectNamespaceFinderTest {

    @Nested
    inner class ExtractShortNamespace {

        @Test
        fun `extracts short name from full namespace`() {
            assertEquals("utils", PhelProjectNamespaceFinder.extractShortNamespace("phel-project\\utils"))
            assertEquals("math", PhelProjectNamespaceFinder.extractShortNamespace("phel-project\\math"))
            assertEquals("core", PhelProjectNamespaceFinder.extractShortNamespace("phel.core"))
        }

        @Test
        fun `handles nested namespaces`() {
            assertEquals("helpers", PhelProjectNamespaceFinder.extractShortNamespace("my-app\\lib\\helpers"))
            assertEquals("deep", PhelProjectNamespaceFinder.extractShortNamespace("a\\b\\c\\deep"))
        }

        @Test
        fun `returns same string if no separator`() {
            assertEquals("utils", PhelProjectNamespaceFinder.extractShortNamespace("utils"))
            assertEquals("core", PhelProjectNamespaceFinder.extractShortNamespace("core"))
        }

        @Test
        fun `handles empty string`() {
            assertEquals("", PhelProjectNamespaceFinder.extractShortNamespace(""))
        }

        @Test
        fun `handles a separator at either end`() {
            assertEquals("", PhelProjectNamespaceFinder.extractShortNamespace("phel\\"))
            assertEquals("test", PhelProjectNamespaceFinder.extractShortNamespace("\\test"))
        }
    }

    @Nested
    inner class RegistryNamespaceOf {

        @Test
        fun `a stdlib namespace is filed under its name without phel`() {
            assertEquals("string", PhelProjectNamespaceFinder.registryNamespaceOf("phel.string"))
            assertEquals("schema.coercer", PhelProjectNamespaceFinder.registryNamespaceOf("phel.schema.coercer"))
        }

        /** `api.json` spells it `http-client` since Phel 1.0.0-rc3, as every require does. */
        @Test
        fun `a hyphenated stdlib namespace keeps its hyphen`() {
            assertEquals("http-client", PhelProjectNamespaceFinder.registryNamespaceOf("phel.http-client"))
            assertEquals("http-client", PhelProjectNamespaceFinder.registryNamespaceOf("phel\\http-client"))
        }

        /** Phel declares `(ns phel.http-client)`; nothing declares `phel.http_client`. */
        @Test
        fun `the underscore spelling of a hyphenated stdlib namespace is no stdlib namespace`() {
            assertNull(PhelProjectNamespaceFinder.registryNamespaceOf("phel.http_client"))
            assertFalse(PhelProjectNamespaceFinder.isStandardLibrary("phel.http_client"))
            assertNull(PhelProjectNamespaceFinder.getStandardLibraryFullNamespace("http_client"))
        }

        @Test
        fun `a project namespace has no registry name`() {
            assertNull(PhelProjectNamespaceFinder.registryNamespaceOf("app.http-client"))
            assertNull(PhelProjectNamespaceFinder.registryNamespaceOf("http-client"))
        }
    }

    @Nested
    inner class IsStandardLibrary {

        @Test
        fun `recognizes standard library namespaces`() {
            assertTrue(PhelProjectNamespaceFinder.isStandardLibrary("phel.string"))
            assertTrue(PhelProjectNamespaceFinder.isStandardLibrary("phel.json"))
            assertTrue(PhelProjectNamespaceFinder.isStandardLibrary("phel.core"))
            assertTrue(PhelProjectNamespaceFinder.isStandardLibrary("phel.http"))
            assertTrue(PhelProjectNamespaceFinder.isStandardLibrary("phel.html"))
        }

        @Test
        fun `rejects non-standard namespaces`() {
            assertFalse(PhelProjectNamespaceFinder.isStandardLibrary("phel-project\\utils"))
            assertFalse(PhelProjectNamespaceFinder.isStandardLibrary("my-app\\core"))
            assertFalse(PhelProjectNamespaceFinder.isStandardLibrary("string"))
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
            assertEquals(expected, PhelProjectNamespaceFinder.STANDARD_LIBRARY_NAMESPACES)
        }

        /**
         * This map is hand-maintained while [Namespace] is regenerated by `updatePhelRegistry`, so
         * a namespace added to `NamespaceConfig` silently misses it. That drift is not cosmetic:
         * an absent entry makes `(:require phel\<ns>)` report an unknown namespace. `phel.trace`
         * shipped in Phel v0.49.0 and was missing here until this guard was added.
         *
         * `PHP_INTEROP` and `PHP_NATIVE` are excluded: they surface PHP functions through the
         * `php/` prefix and are never required as a Phel namespace.
         */
        @Test
        fun `every registry namespace is a known standard library namespace`() {
            val requireable = Namespace.entries - Namespace.PHP_INTEROP - Namespace.PHP_NATIVE

            val missing = requireable.filter { ns ->
                // SCHEMA_COERCER -> schema.coercer, HTTP_CLIENT -> http-client
                val stem = ns.name.lowercase()
                val candidates = setOf(stem, stem.replace('_', '.'), stem.replace('_', '-'))
                candidates.none { "phel.$it" in PhelProjectNamespaceFinder.STANDARD_LIBRARY_NAMESPACES }
            }

            assertTrue(
                missing.isEmpty(),
                "Namespaces known to the registry but missing from PhelProjectNamespaceFinder: $missing",
            )
        }

        @Test
        fun `every short name maps to its full namespace`() {
            val expected = mapOf(
                "ai" to "phel.ai",
                "async" to "phel.async",
                "base64" to "phel.base64",
                "bench" to "phel.bench",
                "cli" to "phel.cli",
                "core" to "phel.core",
                "edn" to "phel.edn",
                "html" to "phel.html",
                "http" to "phel.http",
                "http-client" to "phel.http-client",
                "json" to "phel.json",
                "match" to "phel.match",
                "mock" to "phel.mock",
                "pprint" to "phel.pprint",
                "reader" to "phel.reader",
                "reflect" to "phel.reflect",
                "repl" to "phel.repl",
                "router" to "phel.router",
                "schema" to "phel.schema",
                "string" to "phel.string",
                "test" to "phel.test",
                "trace" to "phel.trace",
                "transit" to "phel.transit",
                "walk" to "phel.walk",
                "watch" to "phel.watch",
            )

            assertEquals(expected, PhelProjectNamespaceFinder.STANDARD_LIBRARY_SHORT_TO_FULL)
        }

        @Test
        fun `getStandardLibraryFullNamespace returns correct namespace`() {
            assertEquals("phel.string", PhelProjectNamespaceFinder.getStandardLibraryFullNamespace("string"))
            assertEquals("phel.json", PhelProjectNamespaceFinder.getStandardLibraryFullNamespace("json"))
            assertEquals("phel.core", PhelProjectNamespaceFinder.getStandardLibraryFullNamespace("core"))
        }

        @Test
        fun `getStandardLibraryFullNamespace is case insensitive`() {
            assertEquals("phel.string", PhelProjectNamespaceFinder.getStandardLibraryFullNamespace("STRING"))
            assertEquals("phel.json", PhelProjectNamespaceFinder.getStandardLibraryFullNamespace("JSON"))
        }

        @Test
        fun `getStandardLibraryFullNamespace returns null for unknown`() {
            assertNull(PhelProjectNamespaceFinder.getStandardLibraryFullNamespace("unknown"))
            assertNull(PhelProjectNamespaceFinder.getStandardLibraryFullNamespace("php"))
        }
    }
}
