package org.phellang.unit.tools

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.phellang.tools.generator.PhpDocParser
import org.phellang.tools.model.PhpDeprecation
import org.phellang.tools.model.PhpDocPage
import org.phellang.tools.model.PhpFunctionDoc

class PhpDocParserTest {

    @Test
    fun `parses name, tag-stripped summary and a signature with an optional param`() {
        val xml = """
            <refentry>
             <refnamediv>
              <refname>substr</refname>
              <refpurpose>Return part of a <function>string</function></refpurpose>
             </refnamediv>
             <refsect1 role="description">
              &reftitle.description;
              <methodsynopsis>
               <type>string</type><methodname>substr</methodname>
               <methodparam><type>string</type><parameter>string</parameter></methodparam>
               <methodparam><type>int</type><parameter>offset</parameter></methodparam>
               <methodparam choice="opt"><type class="union"><type>int</type><type>null</type></type><parameter>length</parameter><initializer>&null;</initializer></methodparam>
              </methodsynopsis>
             </refsect1>
            </refentry>
        """.trimIndent()

        val doc = parse(xml, "strings")!!

        assertEquals("substr", doc.name)
        assertEquals("Return part of a string", doc.summary)
        assertEquals("(php/substr string offset [length])", doc.signature)
        assertEquals("strings", doc.extension)
    }

    @Test
    fun `marks a repeated param as variadic`() {
        val xml = """
            <refnamediv><refname>array_merge</refname><refpurpose>Merge one or more arrays</refpurpose></refnamediv>
            <methodsynopsis>
             <type>array</type><methodname>array_merge</methodname>
             <methodparam rep="repeat"><type>array</type><parameter>arrays</parameter></methodparam>
            </methodsynopsis>
        """.trimIndent()

        assertEquals("(php/array_merge & arrays)", parse(xml, "array")!!.signature)
    }

    @Test
    fun `resolves DocBook type entities in the summary to their bare name`() {
        val xml = """
            <refnamediv><refname>array_all</refname><refpurpose>Checks if all &array; elements satisfy a callback</refpurpose></refnamediv>
            <methodsynopsis><methodname>array_all</methodname><methodparam><parameter>array</parameter></methodparam></methodsynopsis>
        """.trimIndent()

        assertEquals("Checks if all array elements satisfy a callback", parse(xml, "array")!!.summary)
    }

    @Test
    fun `handles a function with no parameters`() {
        val xml = """
            <refnamediv><refname>time</refname><refpurpose>Return current Unix timestamp</refpurpose></refnamediv>
            <methodsynopsis><type>int</type><methodname>time</methodname></methodsynopsis>
        """.trimIndent()

        assertEquals("(php/time)", parse(xml, "datetime")!!.signature)
    }

    @Test
    fun `lists every form of a function that can be called in several ways`() {
        val xml = """
            <refnamediv><refname>mt_rand</refname><refpurpose>Generate a random value</refpurpose></refnamediv>
            <methodsynopsis><type>int</type><methodname>mt_rand</methodname><void/></methodsynopsis>
            <methodsynopsis>
             <type>int</type><methodname>mt_rand</methodname>
             <methodparam><type>int</type><parameter>min</parameter></methodparam>
             <methodparam><type>int</type><parameter>max</parameter></methodparam>
            </methodsynopsis>
        """.trimIndent()

        assertEquals("(php/mt_rand)\n(php/mt_rand min max)", parse(xml, "random")!!.signature)
    }

    @Test
    fun `leaves out the shape of a callback parameter`() {
        val xml = """
            <refnamediv><refname>array_all</refname><refpurpose>Checks all elements</refpurpose></refnamediv>
            <methodsynopsis>
             <methodname>array_all</methodname>
             <methodparam><parameter>array</parameter></methodparam>
             <methodparam><parameter>callback</parameter></methodparam>
            </methodsynopsis>
            <methodsynopsis>
             <methodname><replaceable>callback</replaceable></methodname>
             <methodparam><parameter>value</parameter></methodparam>
             <methodparam><parameter>key</parameter></methodparam>
            </methodsynopsis>
        """.trimIndent()

        assertEquals("(php/array_all array callback)", parse(xml, "array")!!.signature)
    }

    @Test
    fun `leaves out a form that PHP removed`() {
        val xml = """
            <refnamediv><refname>implode</refname><refpurpose>Join array elements</refpurpose></refnamediv>
            <methodsynopsis>
             <methodname>implode</methodname>
             <methodparam><parameter>separator</parameter></methodparam>
             <methodparam><parameter>array</parameter></methodparam>
            </methodsynopsis>
            <simpara>Alternative signature (not supported with named arguments):</simpara>
            <methodsynopsis>
             <methodname>implode</methodname>
             <methodparam><parameter>array</parameter></methodparam>
            </methodsynopsis>
            <simpara>Legacy signature (deprecated as of PHP 7.4.0, removed as of PHP 8.0.0):</simpara>
            <methodsynopsis>
             <methodname>implode</methodname>
             <methodparam><parameter>array</parameter></methodparam>
             <methodparam><parameter>separator</parameter></methodparam>
            </methodsynopsis>
        """.trimIndent()

        assertEquals("(php/implode separator array)\n(php/implode array)", parse(xml, "strings")!!.signature)
    }

    @Test
    fun `reads the version and the advice of a deprecated function`() {
        val doc = parse(
            deprecatedPage(
                "strftime",
                warning = "&warn.deprecated.function-8-1-0.alternatives;",
                attribute = "#[\\Deprecated(since: '8.1', message: 'use IntlDateFormatter::format() instead')]",
            ),
            "datetime",
        )!!

        assertEquals(PhpDeprecation("8.1", "use IntlDateFormatter::format() instead"), doc.deprecation)
    }

    @Test
    fun `reads a deprecation that only the attribute states, and unescapes its advice`() {
        val doc = parse(
            deprecatedPage(
                "lcg_value",
                attribute = """#[\Deprecated(since: '8.4', message: "use \\Random\\Randomizer::getFloat() instead")]""",
            ),
            "random",
        )!!

        assertEquals(PhpDeprecation("8.4", "use \\Random\\Randomizer::getFloat() instead"), doc.deprecation)
    }

    @Test
    fun `prefers the version of the warning, since PHP's attribute is wrong about strptime`() {
        val page = deprecatedPage(
            "strptime",
            warning = "&warn.deprecated.function-8-1-0;",
            attribute = "#[\\Deprecated(since: '8.2', message: 'use date_parse_from_format()')]",
        )

        assertEquals("8.1", parse(page, "datetime")!!.deprecation?.since)
    }

    @Test
    fun `reads a deprecation that only the warning states`() {
        val page = deprecatedPage("metaphone", warning = "&warn.deprecated.function-8-6-0;")

        assertEquals(PhpDeprecation("8.6"), parse(page, "strings")!!.deprecation)
    }

    @Test
    fun `knows the mb_ereg family is deprecated although its pages do not say so`() {
        val expected = PhpDeprecation("8.6", "because the underlying library is no longer maintained")
        listOf("mb_ereg", "mb_eregi_replace", "mb_regex_encoding", "mb_split").forEach { name ->
            assertEquals(expected, parse(deprecatedPage(name), "mbstring")!!.deprecation, name)
        }
        assertNull(parse(deprecatedPage("mb_str_split"), "mbstring")!!.deprecation)
    }

    @Test
    fun `a deprecated feature of a function does not deprecate the function`() {
        val page = deprecatedPage("strlen", warning = "&warn.deprecated.feature-8-5-0;")

        assertNull(parse(page, "strings")!!.deprecation)
    }

    @Test
    fun `leaves out a function that PHP removed`() {
        assertNull(parse(deprecatedPage("each", warning = "&warn.deprecated.function-7-2-0.removed-8-0-0;"), "array"))
        assertNull(parse(deprecatedPage("gone", warning = "&warn.removed.alias-8-0-0;"), "array"))
    }

    private fun deprecatedPage(name: String, warning: String = "", attribute: String = "") = """
        <refnamediv><refname>$name</refname><refpurpose>Does something</refpurpose></refnamediv>
        <refsynopsisdiv>$warning</refsynopsisdiv>
        <methodsynopsis>
         <modifier role="attribute">$attribute</modifier>
         <type>string</type><methodname>$name</methodname>
        </methodsynopsis>
    """.trimIndent()

    @Test
    fun `leaves out documented functions that Phel cannot call`() {
        assertNull(parse(deprecatedPage("__halt_compiler"), "misc"))
        assertNull(parse(deprecatedPage("ob_iconv_handler"), "iconv"))
    }

    @Test
    fun `skips class methods (refname contains a scope resolution)`() {
        val xml = """
            <refnamediv><refname>DateTime::format</refname><refpurpose>Formats the date</refpurpose></refnamediv>
            <methodsynopsis><methodname>DateTime::format</methodname></methodsynopsis>
        """.trimIndent()

        assertNull(parse(xml, "datetime"))
    }

    @Test
    fun `returns null when there is no method synopsis to build a signature from`() {
        val xml = "<refnamediv><refname>whatever</refname><refpurpose>Some prose</refpurpose></refnamediv>"

        assertNull(parse(xml, "misc"))
    }

    @Test
    fun `reads the function that a method's page documents with it, and links to that page`() {
        val doc = parse(methodPage, "datetime")!!

        assertEquals("date_add", doc.name)
        assertEquals("(php/date_add object interval)", doc.signature)
        assertEquals("Adds an interval", doc.summary)
        assertEquals("datetime.add", doc.page)
    }

    @Test
    fun `names no page for a function that has its own`() {
        val xml = """
            <refentry xml:id="function.str-pad"><refnamediv><refname>str_pad</refname><refpurpose>Pad</refpurpose></refnamediv>
            <methodsynopsis><methodname>str_pad</methodname></methodsynopsis></refentry>
        """.trimIndent()

        assertNull(parse(xml, "strings")!!.page)
    }

    @Test
    fun `gives an alias the forms and the summary of its function`() {
        val docs = parseAll(
            aliasPage("join", "<function>implode</function>"),
            """
            <refnamediv><refname>implode</refname><refpurpose>Join array elements</refpurpose></refnamediv>
            <methodsynopsis>
             <methodname>implode</methodname>
             <methodparam><parameter>separator</parameter></methodparam>
             <methodparam><parameter>array</parameter></methodparam>
            </methodsynopsis>
            <methodsynopsis><methodname>implode</methodname><methodparam><parameter>array</parameter></methodparam></methodsynopsis>
            """,
        )

        val join = docs.single { it.name == "join" }
        assertEquals("(php/join separator array)\n(php/join array)", join.signature)
        assertEquals("Alias of implode(): Join array elements", join.summary)
        assertNull(join.deprecation)
    }

    @Test
    fun `an alias that PHP deprecated is replaced by its function`() {
        val docs = parseAll(
            aliasPage("is_long", "<function>is_int</function>", warning = "&warn.deprecated.alias-8-6-0;"),
            deprecatedPage("is_int"),
        )

        assertEquals(PhpDeprecation("8.6", replacement = "is_int"), docs.single { it.name == "is_long" }.deprecation)
        assertNull(docs.single { it.name == "is_int" }.deprecation)
    }

    @Test
    fun `an alias of a method takes the object first, unless the method is static`() {
        val instance = methodOnlyPage("DateInterval::format", "<modifier>public</modifier>", "format")
        val static = methodOnlyPage("DateInterval::createFromDateString", "<modifier>public</modifier> <modifier>static</modifier>", "datetime")

        val docs = parseAll(
            aliasPage("date_interval_format", "<methodname>DateInterval::format</methodname>"), instance,
            aliasPage("date_interval_create_from_date_string", "<methodname>DateInterval::createFromDateString</methodname>"), static,
        )

        assertEquals(
            listOf(
                "(php/date_interval_format object format)",
                "(php/date_interval_create_from_date_string datetime)",
            ),
            docs.map { it.signature },
        )
        assertEquals("Alias of DateInterval::format(): Does something", docs.first().summary)
    }

    @Test
    fun `prefers the page of the method over the alias page that points to it`() {
        val docs = parseAll(aliasPage("date_add", "<methodname>DateTime::add</methodname>"), methodPage)

        assertEquals(listOf("datetime.add"), docs.map { it.page })
    }

    @Test
    fun `prefers a function's own page over the page of a method that also documents it`() {
        val doc = parseAll(methodPage, deprecatedPage("date_add")).single()

        assertEquals("Does something", doc.summary)
        assertNull(doc.page)
    }

    @Test
    fun `leaves out an alias that PHP removed or whose function is unknown`() {
        val removed = aliasPage("is_real", "<function>is_float</function>", warning = "&warn.deprecated.alias-7-4-0.removed-8-0-0;")

        assertEquals(listOf("is_float"), parseAll(removed, deprecatedPage("is_float")).map { it.name })
        assertEquals(emptyList<PhpFunctionDoc>(), parseAll(aliasPage("gone", "<function>nowhere</function>")))
    }

    private val methodPage = """
        <refentry xml:id="datetime.add">
        <refnamediv><refname>DateTime::add</refname><refname>date_add</refname><refpurpose>Adds an interval</refpurpose></refnamediv>
        <methodsynopsis role="DateTime">
         <modifier>public</modifier><methodname>DateTime::add</methodname>
         <methodparam><parameter>interval</parameter></methodparam>
        </methodsynopsis>
        <methodsynopsis>
         <methodname>date_add</methodname>
         <methodparam><parameter>object</parameter></methodparam>
         <methodparam><parameter>interval</parameter></methodparam>
        </methodsynopsis>
        </refentry>
    """.trimIndent()

    private fun methodOnlyPage(method: String, modifiers: String, parameter: String) = """
        <refnamediv><refname>$method</refname><refpurpose>Does something</refpurpose></refnamediv>
        <methodsynopsis>
         $modifiers <methodname>$method</methodname><methodparam><parameter>$parameter</parameter></methodparam>
        </methodsynopsis>
    """.trimIndent()

    private fun aliasPage(name: String, target: String, warning: String = "") = """
        <refnamediv><refname>$name</refname><refpurpose>&Alias; $target</refpurpose></refnamediv>
        <refsynopsisdiv>$warning</refsynopsisdiv>
        <simpara>&info.function.alias; $target.</simpara>
    """.trimIndent()

    private fun parseAll(vararg pages: String): List<PhpFunctionDoc> =
        PhpDocParser.parse(pages.map { PhpDocPage("any", it) })

    private fun parse(xml: String, extension: String): PhpFunctionDoc? =
        PhpDocParser.parse(listOf(PhpDocPage(extension, xml))).singleOrNull()
}
