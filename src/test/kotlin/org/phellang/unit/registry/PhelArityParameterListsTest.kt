package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.registry.PhelArity

class PhelArityParameterListsTest {

    @Test
    fun `gives one arity for each parameter list`() {
        val arities = PhelArity.fromParameterLists(listOf(emptyList(), listOf("a", "&", "more")))

        assertEquals(
            listOf(PhelArity(emptyList(), variadic = false), PhelArity(listOf("a", "more"), variadic = true)),
            arities,
        )
    }

    @Test
    fun `gives no arity when no parameter list is written`() {
        assertEquals(emptyList<PhelArity>(), PhelArity.fromParameterLists(emptyList()))
    }

    @Test
    fun `drops the tags of a parameter`() {
        val arities = PhelArity.fromParameterLists(listOf(listOf("^string s", "^{:tag int} n")))

        assertEquals(listOf("s", "n"), arities.single().params)
    }

    /** Only the registry's own signatures use a trailing star for "zero or more". */
    @Test
    fun `a parameter name may end in a star`() {
        val lists = PhelArity.fromParameterLists(listOf(listOf("a", "b*")))

        assertEquals(listOf(PhelArity(listOf("a", "b*"), variadic = false)), lists)
        assertEquals(listOf(PhelArity(listOf("f", "expr"), variadic = true)), PhelArity.parseAll("(apply f expr*)"))
    }

    @Test
    fun `keeps one parameter for a form with an unmatched bracket`() {
        val arities = PhelArity.fromParameterLists(listOf(listOf("{:or {a \")\"} :keys [a]}", "b")))

        assertEquals(2, arities.single().params.size)
    }
}
