package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.language.psi.references.PhpClassResolver

class PhpClassResolverFqnTest {

    @Test
    fun `dot-separated entry folds to backslash absolute FQN`() {
        assertEquals(
            "\\Phel\\Compiler\\CompilerFacade",
            PhpClassResolver.phpFqnFromUseEntry("Phel.Compiler.CompilerFacade")
        )
    }

    @Test
    fun `legacy backslash entry becomes absolute FQN`() {
        assertEquals(
            "\\Phel\\Compiler\\CompilerFacade",
            PhpClassResolver.phpFqnFromUseEntry("Phel\\Compiler\\CompilerFacade")
        )
    }

    @Test
    fun `already-absolute entry is left intact`() {
        assertEquals(
            "\\Phel\\Compiler\\CompilerFacade",
            PhpClassResolver.phpFqnFromUseEntry("\\Phel\\Compiler\\CompilerFacade")
        )
    }

    @Test
    fun `bare class name gets a leading backslash`() {
        assertEquals("\\Countable", PhpClassResolver.phpFqnFromUseEntry("Countable"))
        assertEquals("\\InvalidArgumentException", PhpClassResolver.phpFqnFromUseEntry("InvalidArgumentException"))
    }

    private val useIndex = mapOf("DateTime" to "\\DateTime", "CompilerFacade" to "\\Phel\\Compiler\\CompilerFacade")

    @Test
    fun `each spelling of a class in interop leads to that class`() {
        val classes = mapOf(
            "\\DateTime" to "\\DateTime",
            "\\DateTime." to "\\DateTime",
            "\\App\\User/find" to "\\App\\User",
            "CompilerFacade." to "\\Phel\\Compiler\\CompilerFacade",
            "CompilerFacade/VERSION" to "\\Phel\\Compiler\\CompilerFacade",
            "ArrayObject." to "\\ArrayObject",
            "CompilerFacade" to "\\Phel\\Compiler\\CompilerFacade",
            "ArrayObject" to "\\ArrayObject",
            "App.User" to "\\App\\User",
            "App.User." to "\\App\\User",
            "App.User/find" to "\\App\\User",
        )

        for ((text, expected) in classes) assertEquals(expected, PhpClassResolver.classFqnIn(text, useIndex), text)
    }

    @Test
    fun `new, a method, a field and a name of Phel are no class`() {
        for (text in listOf("new", ".format", ".-y", "map", "str/join", "..", ".", "/", "app.user", "app.user/find")) {
            assertNull(PhpClassResolver.classFqnIn(text, useIndex), text)
        }
    }

    @Test
    fun `a short value tag names the class Phel backs it with`() {
        assertEquals("\\Phel\\Lang\\Collections\\Map\\PersistentMapInterface", PhpClassResolver.typeTagFqn("map", useIndex))
    }

    @Test
    fun `a bare class name in a tag resolves through the use table`() {
        assertEquals("\\DateTime", PhpClassResolver.typeTagFqn("DateTime", useIndex))
        assertEquals("\\Phel\\Compiler\\CompilerFacade", PhpClassResolver.typeTagFqn("CompilerFacade", useIndex))
    }

    @Test
    fun `any other name in a tag is taken as written`() {
        for (name in listOf("Phel.Lang.Keyword", "Phel\\Lang\\Keyword", "\\Phel\\Lang\\Keyword")) {
            assertEquals("\\Phel\\Lang\\Keyword", PhpClassResolver.typeTagFqn(name, useIndex), name)
        }
        assertEquals("\\ArrayObject", PhpClassResolver.typeTagFqn("ArrayObject", useIndex))
    }

    @Test
    fun `a PHP type names no class`() {
        assertNull(PhpClassResolver.typeTagFqn("int", useIndex))
        assertNull(PhpClassResolver.typeTagFqn("null", useIndex))
    }

    @Test
    fun `blank input yields null`() {
        assertNull(PhpClassResolver.phpFqnFromUseEntry(""))
        assertNull(PhpClassResolver.phpFqnFromUseEntry("   "))
        assertNull(PhpClassResolver.phpFqnFromUseEntry("\\"))
    }
}
