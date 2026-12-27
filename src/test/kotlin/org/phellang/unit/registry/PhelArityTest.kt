package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.registry.PhelArity
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction
import org.phellang.registry.accepts
import org.phellang.registry.describe
import org.phellang.registry.selectFor

class PhelArityTest {

    @Test
    fun `parses fixed-arity signature`() {
        val arity = PhelArity.parseSignature("(foo a b)")
        assertNotNull(arity)
        assertEquals(listOf("a", "b"), arity!!.params)
        assertFalse(arity.variadic)
        assertEquals(2, arity.fixedCount)
    }

    @Test
    fun `parses zero-arg signature`() {
        val arity = PhelArity.parseSignature("(foo)")
        assertNotNull(arity)
        assertEquals(emptyList<String>(), arity!!.params)
        assertFalse(arity.variadic)
        assertEquals(0, arity.fixedCount)
    }

    /** `(defn f [^string s] ...)`: the tag is metadata on the parameter, not a parameter. */
    @Test
    fun `a type tag is no parameter`() {
        val arity = PhelArity.parseSignature("(foo ^string s ^{:tag int} n)")
        assertEquals(listOf("s", "n"), arity!!.params)
        assertEquals(2, arity.fixedCount)
    }

    @Test
    fun `a tagged rest parameter stays variadic`() {
        val arity = PhelArity.parseSignature("(foo a & ^vector more)")
        assertEquals(listOf("a", "more"), arity!!.params)
        assertTrue(arity.variadic)
        assertEquals(1, arity.fixedCount)
    }

    @Test
    fun `parses variadic signature`() {
        val arity = PhelArity.parseSignature("(foo a & rest)")
        assertNotNull(arity)
        assertEquals(listOf("a", "rest"), arity!!.params)
        assertTrue(arity.variadic)
        assertEquals(1, arity.fixedCount)
    }

    @Test
    fun `parses star-suffix variadic signature`() {
        // The registry spells some variadic functions with a trailing `*`.
        val arity = PhelArity.parseSignature("(apply f expr*)")
        assertNotNull(arity)
        assertTrue(arity!!.variadic)
        assertEquals(listOf("f", "expr"), arity.params)
        assertEquals(1, arity.fixedCount)
    }

    @Test
    fun `star-suffix variadic accepts extra args`() {
        val arities = PhelArity.parseAll("(apply f expr*)")
        assertTrue(arities.accepts(2))
        assertTrue(arities.accepts(4))
        assertFalse(arities.accepts(0))
    }

    @Test
    fun `lone star is treated as a fixed param name`() {
        // `*` is a function name: `(* & xs)` is not the star suffix.
        val arity = PhelArity.parseSignature("(* & xs)")
        assertNotNull(arity)
        assertTrue(arity!!.variadic)
        assertEquals(listOf("xs"), arity.params)
        assertEquals(0, arity.fixedCount)
    }

    @Test
    fun `parses multi-arity newline-separated`() {
        val arities = PhelArity.parseAll("(foo a)\n(foo a b)\n(foo a b & xs)")
        assertEquals(3, arities.size)
        assertFalse(arities[0].variadic)
        assertEquals(1, arities[0].params.size)
        assertTrue(arities[2].variadic)
        assertEquals(2, arities[2].fixedCount)
    }

    @Test
    fun `accepts checks fixed and variadic arities`() {
        val arities = listOf(
            PhelArity(listOf("a", "b"), variadic = false),
            PhelArity(listOf("a", "rest"), variadic = true),
        )
        assertTrue(arities.accepts(1))
        assertTrue(arities.accepts(2))
        assertTrue(arities.accepts(5))
        assertFalse(arities.accepts(0))
    }

    @Test
    fun `selectFor returns exact fixed match before variadic`() {
        val arities = listOf(
            PhelArity(listOf("a", "b"), variadic = false),
            PhelArity(listOf("rest"), variadic = true),
        )
        val match = arities.selectFor(2)
        assertNotNull(match)
        assertFalse(match!!.variadic)
        assertEquals(2, match.params.size)
    }

    @Test
    fun `describe summarises arities`() {
        val arities = listOf(
            PhelArity(listOf("a"), variadic = false),
            PhelArity(listOf("a", "rest"), variadic = true),
        )
        assertEquals("1 or 1+", arities.describe())
    }

    @Test
    fun `accepts is permissive on empty arities`() {
        assertTrue(emptyList<PhelArity>().accepts(0))
        assertTrue(emptyList<PhelArity>().accepts(99))
    }

    @Test
    fun `a signature with no call shape has no arities`() {
        assertTrue(PhelArity.parseAll("").isEmpty())
    }

    @Test
    fun `the arities of a function are parsed once and kept`() {
        val get = PhelFunction("core", "get", "(get ds k)\n(get ds k opt)", PhelCompletionPriority.CORE_FUNCTIONS, "")

        assertEquals(2, get.arities.size)
        assertSame(get.arities, get.arities)
    }
}
