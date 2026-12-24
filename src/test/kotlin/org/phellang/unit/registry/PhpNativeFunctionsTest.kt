package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.fixtures.registryLines
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunctionDoc
import org.phellang.registry.PhelFunctionRegistry
import org.phellang.registry.PhelRegistryLine

class PhpNativeFunctionsTest {

    private val entries = registryLines("php.tsv")
        .associate { PhelRegistryLine.readFunction(it) to PhelRegistryLine.readDoc(it) }

    /** Variables, which are written like functions. */
    private val superglobals = entries.keys.filter { it.name.startsWith("php/$") }

    private val functions = entries.keys - superglobals.toSet()

    private fun docOf(name: String): PhelFunctionDoc = entries.entries.single { it.key.name == name }.value

    @Test
    fun `every entry is ranked by whether it is deprecated, and has its page of the manual`() {
        functions.forEach { function ->
            val priority = if (function.isDeprecated) {
                PhelCompletionPriority.DEPRECATED_FUNCTIONS
            } else {
                PhelCompletionPriority.PHP_NATIVE_FUNCTIONS
            }
            assertEquals(priority, function.priority, function.name)
        }
        assertEquals(emptyList<String>(), entries.filterValues { it.phpPage == null }.map { it.key.name })
    }

    @Test
    fun `strlen resolves with a signature and its page`() {
        val strlen = functions.single { it.name == "php/strlen" }
        assertEquals("(php/strlen string)", strlen.signature)
        assertEquals("function.strlen", docOf("php/strlen").phpPage)
    }

    @Test
    fun `every PHP superglobal is registered as a value and not as a call`() {
        val names = listOf("GLOBALS", "_SERVER", "_GET", "_POST", "_FILES", "_COOKIE", "_SESSION", "_REQUEST", "_ENV")
        assertEquals(names.map { "php/$$it" }, superglobals.map { it.name })

        superglobals.forEach {
            assertEquals("", it.signature, it.name)
            assertFalse(it.isCallOnly, it.name)
            assertEquals(PhelCompletionPriority.PHP_INTEROP, it.priority, it.name)
            assertTrue(docOf(it.name).summary.isNotBlank(), it.name)
        }
    }

    @Test
    fun `the generated core set is comprehensive, covering functions absent from the original seed`() {
        assertTrue(functions.size >= 1100, "expected the generated core set, got ${functions.size}")
        assertNotNull(PhelFunctionRegistry.getFunction("php/str_decrement"))
        assertNotNull(PhelFunctionRegistry.getFunction("php/mb_strlen"))
        assertNotNull(PhelFunctionRegistry.getFunction("php/iterator_to_array"))
    }

    @Test
    fun `the random functions are part of the core set, with every way to call them`() {
        listOf("random_int", "random_bytes", "rand", "mt_rand", "mt_srand", "srand").forEach { name ->
            assertNotNull(PhelFunctionRegistry.getFunction("php/$name"), "php/$name")
        }
        assertEquals("(php/mt_rand)\n(php/mt_rand min max)", PhelFunctionRegistry.getFunction("php/mt_rand")!!.signature)
        assertEquals("(php/random_int min max)", PhelFunctionRegistry.getFunction("php/random_int")!!.signature)
    }

    @Test
    fun `functions PHP deprecated say since when and what to do`() {
        val strftime = PhelFunctionRegistry.getFunction("php/strftime")!!.deprecation!!
        assertEquals("PHP 8.1", strftime.version)
        assertEquals("use IntlDateFormatter::format() instead", strftime.advice)
        assertNull(strftime.replacement, "another function's arguments differ, so there is no safe rename")

        listOf("php/metaphone", "php/mb_ereg", "php/lcg_value").forEach { assertTrue(PhelFunctionRegistry.getFunction(it)?.isDeprecated == true, it) }
        listOf("php/strlen", "php/mb_strlen", "php/mb_str_split").forEach { assertFalse(PhelFunctionRegistry.getFunction(it)?.isDeprecated == true, it) }
    }

    @Test
    fun `advice holds no HTML, as the warning shows it as text and hover as HTML`() {
        functions.mapNotNull { it.deprecation?.advice }.forEach { advice ->
            assertTrue(advice.none { it in "<>&" }, advice)
        }
    }

    @Test
    fun `a Phel function with the name of a deprecated PHP function is not deprecated`() {
        listOf("metaphone", "strftime", "app/metaphone", "text/mb_split").forEach {
            assertFalse(PhelFunctionRegistry.getFunction(it)?.isDeprecated == true, it)
        }
    }

    @Test
    fun `functions PHP 8 removed are not offered`() {
        listOf("each", "create_function", "money_format", "hebrevc", "convert_cyr_string", "fgetss", "__autoload").forEach {
            assertNull(PhelFunctionRegistry.getFunction("php/$it"), it)
        }
    }

    @Test
    fun `covers the functions of every extension a standard PHP has`() {
        listOf(
            "hash", "password_hash", "error_log", "ob_start", "sleep", "uniqid", "getenv", "memory_get_usage", "exec",
            "header", "opendir", "mail", "stream_get_contents", "filter_var", "iconv", "curl_exec", "session_start",
            "openssl_encrypt", "gzencode", "posix_getpid", "readline", "finfo_open", "libxml_get_errors",
            "simplexml_load_string", "token_get_all", "xml_parse", "sodium_crypto_secretbox", "opcache_reset",
        ).forEach { assertNotNull(PhelFunctionRegistry.getFunction("php/$it"), it) }
    }

    @Test
    fun `underscores in the name become dashes in the name of the page`() {
        assertEquals("function.array-map", docOf("php/array_map").phpPage)
    }

    @Test
    fun `native functions resolve by their full php name`() {
        assertNotNull(PhelFunctionRegistry.getFunction("php/strlen"))
        assertNotNull(PhelFunctionRegistry.getFunction("php/array_map"))
    }

    @Test
    fun `an alias shows the forms of its function`() {
        val join = PhelFunctionRegistry.getFunction("php/join")!!
        assertEquals("(php/join separator array)\n(php/join array)", join.signature)
        assertEquals("Alias of implode(): Join array elements with a string", docOf("php/join").summary)

        listOf("chop", "sizeof", "pos", "key_exists", "fputs", "is_writeable", "strchr", "user_error", "session_commit")
            .forEach { assertNotNull(PhelFunctionRegistry.getFunction("php/$it"), it) }
    }

    @Test
    fun `a deprecated alias names the function to call instead`() {
        mapOf(
            "is_long" to "is_int", "is_integer" to "is_int", "is_double" to "is_float", "doubleval" to "floatval",
            "socket_set_timeout" to "stream_set_timeout",
        ).forEach { (alias, function) ->
            val deprecation = PhelFunctionRegistry.getFunction("php/$alias")!!.deprecation!!
            assertEquals("php/$function", deprecation.replacement, alias)
            assertNotNull(PhelFunctionRegistry.getFunction("php/$function"), function)
        }
    }

    @Test
    fun `functions documented on the page of a method link to that page`() {
        val dateAdd = PhelFunctionRegistry.getFunction("php/date_add")!!
        assertEquals("(php/date_add object interval)", dateAdd.signature)
        assertEquals("datetime.add", docOf("php/date_add").phpPage)

        listOf("date_format", "timezone_open", "date_interval_format", "xmlwriter_text", "curl_file_create", "pdo_drivers")
            .forEach { assertNotNull(PhelFunctionRegistry.getFunction("php/$it"), it) }
    }

    @Test
    fun `covers what every PHP has but documents under an optional extension, and no more of that extension`() {
        listOf(
            "getimagesize", "getimagesizefromstring", "image_type_to_extension", "image_type_to_mime_type",
            "iptcembed", "iptcparse", "ftok",
        ).forEach { assertNotNull(PhelFunctionRegistry.getFunction("php/$it"), it) }

        listOf("imagecreate", "sem_get").forEach { assertNull(PhelFunctionRegistry.getFunction("php/$it"), it) }
    }
}
