package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.registry.SymbolType

/** [SymbolType] and [PhelDefinitionKind] list the same kinds, except those that are not indexed on purpose. */
class PhelDefinitionFormCoverageTest {

    /** Forward references, and test and benchmark entry points are declarations, but not indexable symbols. */
    private val notIndexed = setOf("declare", "deftest", "defspec", "defbench")

    @Test
    fun `every definition form has a symbol type or a stated reason not to`() {
        val missing = PhelSpecialForms.DEFINITION_FORMS - SymbolType.definingKeywords - notIndexed

        assertTrue(
            missing.isEmpty(),
            "These forms declare a name but are not indexed: $missing. Add them to SymbolType, or " +
                    "to this test's `notIndexed` set with a reason.",
        )
    }

    @Test
    fun `no symbol type claims a keyword the canonical set does not know`() {
        val unknown = SymbolType.definingKeywords - PhelSpecialForms.DEFINITION_FORMS

        assertTrue(unknown.isEmpty(), "SymbolType indexes forms absent from DEFINITION_FORMS: $unknown")
    }

    @Test
    fun `a primary keyword is one the type actually claims`() {
        for (type in SymbolType.entries) {
            assertTrue(
                type.primaryKeyword in type.keywords,
                "${type.name}'s primary keyword `${type.primaryKeyword}` is not among its keywords",
            )
        }
    }
}
