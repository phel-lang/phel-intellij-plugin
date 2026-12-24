package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelNamespaceNames

class PhelNamespaceNamesTest {

    @Nested
    inner class NamespaceExtraction {

        @Test
        fun `should extract namespace from qualified function name`() {
            assertEquals("str", PhelNamespaceNames.extractNamespace("str/join"))
            assertEquals("schema.coercer", PhelNamespaceNames.extractNamespace("schema.coercer/coerce"))
        }

        @Test
        fun `should return null for unqualified function name`() {
            assertNull(PhelNamespaceNames.extractNamespace("map"))
            assertNull(PhelNamespaceNames.extractNamespace("contains?"))
        }

        @Test
        fun `should not take the division function for a qualified name`() {
            assertNull(PhelNamespaceNames.extractNamespace("/"))
        }

        @Test
        fun `should handle function names with special characters`() {
            assertEquals("str", PhelNamespaceNames.extractNamespace("str/contains?"))
        }
    }

    @Nested
    inner class PhelNamespaceConversion {

        @Test
        fun `should convert short namespace to Phel format`() {
            assertEquals("phel.str", PhelNamespaceNames.toPhelNamespace("str"))
        }
    }

    @Nested
    inner class NamespacesWithoutARequire {

        @Test
        fun `should identify core namespace`() {
            assertTrue(PhelNamespaceNames.isCoreNamespace("core"))
            assertTrue(PhelNamespaceNames.isCoreNamespace(null))
        }

        @Test
        fun `should not identify non-core namespaces as core`() {
            assertFalse(PhelNamespaceNames.isCoreNamespace("str"))
            assertFalse(PhelNamespaceNames.isCoreNamespace("php"))
        }

        @Test
        fun `core and the interop prefix are never required`() {
            assertTrue(PhelNamespaceNames.isNeverRequired("core"))
            assertTrue(PhelNamespaceNames.isNeverRequired("php"))
            assertFalse(PhelNamespaceNames.isNeverRequired("string"))
        }
    }

    @Nested
    inner class ExtractShortNamespace {

        @Test
        fun `extracts the last segment with either separator`() {
            assertEquals("string", PhelNamespaceNames.extractShortNamespace("phel.string"))
            assertEquals("utils", PhelNamespaceNames.extractShortNamespace("phel-project\\utils"))
            assertEquals("deep", PhelNamespaceNames.extractShortNamespace("a\\b.c\\deep"))
        }

        @Test
        fun `returns same string if no separator`() {
            assertEquals("utils", PhelNamespaceNames.extractShortNamespace("utils"))
        }

        @Test
        fun `handles empty string`() {
            assertEquals("", PhelNamespaceNames.extractShortNamespace(""))
        }

        @Test
        fun `handles a separator at either end`() {
            assertEquals("", PhelNamespaceNames.extractShortNamespace("phel\\"))
            assertEquals("test", PhelNamespaceNames.extractShortNamespace("\\test"))
        }
    }
}
