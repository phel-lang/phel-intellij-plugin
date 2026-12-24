package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.registry.Namespace
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunctionRegistry

/**
 * The curated native-PHP seed ([org.phellang.registry.phpNativeFunctions]) as wired into the
 * registry under [Namespace.PHP_NATIVE]. Reads through the public registry so it also proves the
 * hand-wiring (kept outside the GENERATED regions) is in effect.
 */
class PhpNativeFunctionsTest {

    // The superglobals share this namespace but are variables, not functions: they carry no
    // signature and link to php.net's reserved-variables page. See PhpSuperglobalsTest.
    private val functions = PhelFunctionRegistry.getFunctions(Namespace.PHP_NATIVE)
        .filterNot { it.name.startsWith("php/$") }

    @Test
    fun `every entry is php-prefixed, ranked by whether it is deprecated, with a php_net link`() {
        assertTrue(functions.isNotEmpty(), "expected native PHP functions to be registered")
        functions.forEach { fn ->
            assertTrue(fn.name.startsWith("php/"), "expected a php/ name, got: ${fn.name}")
            val priority = if (fn.isDeprecated) PhelCompletionPriority.DEPRECATED_FUNCTIONS else PhelCompletionPriority.PHP_NATIVE_FUNCTIONS
            assertEquals(priority, fn.completion.priority, fn.name)
            val docs = fn.documentation.links.docs
            assertTrue(
                docs.startsWith("https://www.php.net/manual/en/") && docs.endsWith(".php"),
                "expected a php.net link for ${fn.name}, got: $docs",
            )
        }
    }

    @Test
    fun `strlen resolves with a signature and its php_net slug`() {
        val strlen = functions.single { it.name == "php/strlen" }
        assertTrue(strlen.signature.startsWith("(php/strlen"), "unexpected signature: ${strlen.signature}")
        assertEquals("https://www.php.net/manual/en/function.strlen.php", strlen.documentation.links.docs)
    }

    @Test
    fun `the generated core set is comprehensive, covering functions absent from the original seed`() {
        assertTrue(functions.size >= 1100, "expected the generated core set, got ${functions.size}")
        // str_decrement (PHP 8.3) was not in the hand-authored seed; the doc-en generator covers it.
        assertNotNull(PhelFunctionRegistry.getFunction("php/str_decrement"))
        // mbstring and spl extensions are part of the core set.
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
        val strftime = PhelFunctionRegistry.getFunction("php/strftime")!!.documentation.deprecation!!
        assertEquals("PHP 8.1", strftime.version)
        assertEquals("use IntlDateFormatter::format() instead", strftime.advice)
        assertNull(strftime.replacement, "another function's arguments differ, so there is no safe rename")

        listOf("php/metaphone", "php/mb_ereg", "php/lcg_value").forEach { assertTrue(PhelFunctionRegistry.getFunction(it)?.isDeprecated == true, it) }
        listOf("php/strlen", "php/mb_strlen", "php/mb_str_split").forEach { assertFalse(PhelFunctionRegistry.getFunction(it)?.isDeprecated == true, it) }
    }

    @Test
    fun `advice holds no HTML, as the warning shows it as text and hover as HTML`() {
        functions.mapNotNull { it.documentation.deprecation?.advice }.forEach { advice ->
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
    fun `underscores in the name become dashes in the php_net slug`() {
        val arrayMap = functions.single { it.name == "php/array_map" }
        assertEquals("https://www.php.net/manual/en/function.array-map.php", arrayMap.documentation.links.docs)
        assertFalse(arrayMap.documentation.links.docs.contains("array_map"), "the slug must use a dash, not an underscore")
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
        assertEquals("Alias of implode(): Join array elements with a string", join.documentation.summary)

        listOf("chop", "sizeof", "pos", "key_exists", "fputs", "is_writeable", "strchr", "user_error", "session_commit")
            .forEach { assertNotNull(PhelFunctionRegistry.getFunction("php/$it"), it) }
    }

    @Test
    fun `a deprecated alias names the function to call instead`() {
        mapOf(
            "is_long" to "is_int", "is_integer" to "is_int", "is_double" to "is_float", "doubleval" to "floatval",
            "socket_set_timeout" to "stream_set_timeout",
        ).forEach { (alias, function) ->
            val deprecation = PhelFunctionRegistry.getFunction("php/$alias")!!.documentation.deprecation!!
            assertEquals("php/$function", deprecation.replacement, alias)
            assertNotNull(PhelFunctionRegistry.getFunction("php/$function"), function)
        }
    }

    @Test
    fun `functions documented on the page of a method link to that page`() {
        val dateAdd = PhelFunctionRegistry.getFunction("php/date_add")!!
        assertEquals("(php/date_add object interval)", dateAdd.signature)
        assertEquals("https://www.php.net/manual/en/datetime.add.php", dateAdd.documentation.links.docs)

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
