package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.registry.PhelArity
import org.phellang.registry.PhelFunctionRegistry
import org.phellang.registry.selectFor

class PhelSpecialFormsTest {

    @Nested
    inner class VariadicHeads {

        /** `use` is a registry entry with a signature, but a compile-time form and not a call. */
        @Test
        fun `use is skipped even though the registry resolves it to a positional signature`() {
            val useFunction = PhelFunctionRegistry.getFunction("use")
            assertNotNull(useFunction, "`use` is expected to be a registry entry; the bug depends on it")

            val arities = PhelArity.parseAll(useFunction!!.signature)
            val arity = arities.selectFor(2)
            assertNotNull(arity, "`(use ClassName & options)` should resolve for a 2-argument call")

            assertTrue(
                arity!!.params.isNotEmpty(),
                "`use` resolves to named parameters (${arity.params}), which is why it must be skipped",
            )

            assertTrue(
                "use" in PhelSpecialForms.VARIADIC_HEADS,
                "`use` must be skipped, or parameter hints reappear inside (use \\DateTimeImmutable :as Date)",
            )
        }

        @Test
        fun `covers the heads the parameter-hint copy had drifted away from`() {
            val previouslyMissing = listOf(".", "..", "import", "require", "set!", "use")

            previouslyMissing.forEach { head ->
                assertTrue(
                    head in PhelSpecialForms.VARIADIC_HEADS,
                    "'$head' must stay in the shared set; the hint provider's old copy lacked it",
                )
            }
        }

        @Test
        fun `covers special forms, binding forms, threading macros and test macros`() {
            val heads = listOf(
                "if", "when", "do", "quote", "var", "ns", "throw",
                "let", "loop", "binding", "for", "foreach", "dofor",
                "fn", "defn", "defn-", "def", "defmacro",
                "->", "->>", "as->", "some->", "doto",
                "deftest", "is", "are", "testing",
            )

            heads.forEach { head ->
                assertTrue(head in PhelSpecialForms.VARIADIC_HEADS, "'$head' should be a variadic head")
            }
        }

        @Test
        fun `every binding form is also a variadic head`() {
            PhelSpecialForms.LET_LIKE.forEach { head ->
                assertTrue(
                    head in PhelSpecialForms.VARIADIC_HEADS,
                    "'$head' introduces a binding vector, so it can never be read positionally",
                )
            }
        }

        @Test
        fun `every threading macro is also a variadic head`() {
            PhelSpecialForms.THREADING.forEach { head ->
                assertTrue(
                    head in PhelSpecialForms.VARIADIC_HEADS,
                    "'$head' shifts its arguments at expansion, so it can never be read positionally",
                )
            }
        }
    }

    @Nested
    inner class Threading {

        @Test
        fun `covers every threading macro, including the conditional pair`() {
            val expected = setOf("->", "->>", "as->", "some->", "some->>", "cond->", "cond->>", "doto")

            assertEquals(expected, PhelSpecialForms.THREADING)
        }

        @Test
        fun `the conditional threading macros are real registry entries`() {
            listOf("cond->", "cond->>").forEach { name ->
                assertNotNull(
                    PhelFunctionRegistry.getFunction(name),
                    "'$name' is expected to resolve, which is why omitting it produced hints",
                )
            }
        }

        @Test
        fun `does not swallow ordinary functions`() {
            val ordinary = listOf("map", "filter", "reduce", "str/join", "json/encode", "print")

            ordinary.forEach { name ->
                assertFalse(
                    name in PhelSpecialForms.VARIADIC_HEADS,
                    "'$name' is an ordinary function and must still be hinted and arity-checked",
                )
            }
        }
    }

    @Nested
    inner class LetLike {

        @Test
        fun `contains the forms whose second element is a binding vector`() {
            val expected = setOf(
                "let", "if-let", "when-let", "if-some", "when-some", "when-first",
                "loop", "for", "foreach", "binding", "dofor", "doseq",
            )

            assertTrue(
                PhelSpecialForms.LET_LIKE.containsAll(expected),
                "LET_LIKE should cover every binding-vector form, found ${PhelSpecialForms.LET_LIKE}",
            )
        }

        /** The registry signature decides membership: `when-first` takes `bindings`, as `when-let` does. */
        @Test
        fun `treats when-first like when-let, whose signature it shares`() {
            val whenFirst = PhelFunctionRegistry.getFunction("when-first")
            assertNotNull(whenFirst, "`when-first` is expected to be a registry entry")
            assertEquals("(when-first bindings & body)", whenFirst!!.signature)

            assertEquals(
                "when-let" in PhelSpecialForms.LET_LIKE,
                "when-first" in PhelSpecialForms.LET_LIKE,
            )
        }

        @Test
        fun `treats the -some forms exactly like their -let counterparts`() {
            assertEquals(
                "if-let" in PhelSpecialForms.LET_LIKE,
                "if-some" in PhelSpecialForms.LET_LIKE,
            )
            assertEquals(
                "when-let" in PhelSpecialForms.LET_LIKE,
                "when-some" in PhelSpecialForms.LET_LIKE,
            )
        }

        @Test
        fun `excludes catch whose second element is an exception class`() {
            assertFalse("catch" in PhelSpecialForms.LET_LIKE, "`catch` binds no [name value] vector")
        }
    }

    @Nested
    inner class FunctionDefining {

        @Test
        fun `contains the fn and defn family`() {
            val expected = setOf("fn", "defn", "defn-", "defmacro", "defmacro-")

            assertTrue(
                PhelSpecialForms.FUNCTION_DEFINING.containsAll(expected),
                "FUNCTION_DEFINING should cover the whole fn/defn family",
            )
        }

        @Test
        fun `every function-defining form is also a variadic head`() {
            PhelSpecialForms.FUNCTION_DEFINING.forEach { head ->
                assertTrue(
                    head in PhelSpecialForms.VARIADIC_HEADS,
                    "'$head' introduces a parameter vector, so it can never be read positionally",
                )
            }
        }
    }
}
