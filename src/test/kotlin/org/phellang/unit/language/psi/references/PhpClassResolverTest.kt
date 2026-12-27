package org.phellang.unit.language.psi.references

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.language.psi.references.PhpClassResolver

class PhpClassResolverTest {

    @Test
    fun `each spelling of a class in a use entry leads to that class`() {
        val classes = mapOf(
            "Phel.Compiler.CompilerFacade" to "\\Phel\\Compiler\\CompilerFacade",
            "Phel\\Compiler\\CompilerFacade" to "\\Phel\\Compiler\\CompilerFacade",
            "\\Phel\\Compiler\\CompilerFacade" to "\\Phel\\Compiler\\CompilerFacade",
            "Countable" to "\\Countable",
            "" to null,
            "   " to null,
            "\\" to null,
        )

        for ((entry, expected) in classes) assertEquals(expected, PhpClassResolver.phpFqnFromUseEntry(entry), entry)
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

    /** As in `TagResolver::TYPE_ALIASES` of Phel 1.0.0. */
    @Test
    fun `a short value tag names the class Phel backs it with`() {
        val classes = mapOf(
            "map" to "\\Phel\\Lang\\Collections\\Map\\PersistentMapInterface",
            "vector" to "\\Phel\\Lang\\Collections\\Vector\\PersistentVectorInterface",
            "set" to "\\Phel\\Lang\\Collections\\HashSet\\PersistentHashSetInterface",
            "list" to "\\Phel\\Lang\\Collections\\LinkedList\\PersistentListInterface",
            "keyword" to "\\Phel\\Lang\\Keyword",
            "symbol" to "\\Phel\\Lang\\Symbol",
            "atom" to "\\Phel\\Lang\\Atom",
        )

        for ((tag, expected) in classes) assertEquals(expected, PhpClassResolver.typeTagFqn(tag, useIndex), tag)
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
}
