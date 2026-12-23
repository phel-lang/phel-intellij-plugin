package org.phellang.unit.tools

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.phellang.tools.generator.PhpDocParser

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

        val doc = PhpDocParser.parse(xml, "strings")!!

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

        assertEquals("(php/array_merge & arrays)", PhpDocParser.parse(xml, "array")!!.signature)
    }

    @Test
    fun `resolves DocBook type entities in the summary to their bare name`() {
        val xml = """
            <refnamediv><refname>array_all</refname><refpurpose>Checks if all &array; elements satisfy a callback</refpurpose></refnamediv>
            <methodsynopsis><methodname>array_all</methodname><methodparam><parameter>array</parameter></methodparam></methodsynopsis>
        """.trimIndent()

        assertEquals("Checks if all array elements satisfy a callback", PhpDocParser.parse(xml, "array")!!.summary)
    }

    @Test
    fun `handles a function with no parameters`() {
        val xml = """
            <refnamediv><refname>time</refname><refpurpose>Return current Unix timestamp</refpurpose></refnamediv>
            <methodsynopsis><type>int</type><methodname>time</methodname></methodsynopsis>
        """.trimIndent()

        assertEquals("(php/time)", PhpDocParser.parse(xml, "datetime")!!.signature)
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

        assertEquals("(php/mt_rand)\n(php/mt_rand min max)", PhpDocParser.parse(xml, "random")!!.signature)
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

        assertEquals("(php/array_all array callback)", PhpDocParser.parse(xml, "array")!!.signature)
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

        assertEquals("(php/implode separator array)\n(php/implode array)", PhpDocParser.parse(xml, "strings")!!.signature)
    }

    @Test
    fun `skips class methods (refname contains a scope resolution)`() {
        val xml = """
            <refnamediv><refname>DateTime::format</refname><refpurpose>Formats the date</refpurpose></refnamediv>
            <methodsynopsis><methodname>DateTime::format</methodname></methodsynopsis>
        """.trimIndent()

        assertNull(PhpDocParser.parse(xml, "datetime"))
    }

    @Test
    fun `returns null when there is no method synopsis to build a signature from`() {
        val xml = "<refnamediv><refname>whatever</refname><refpurpose>Some prose</refpurpose></refnamediv>"

        assertNull(PhpDocParser.parse(xml, "misc"))
    }
}
