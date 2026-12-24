package org.phellang.unit.inspection.deprecated

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.phellang.inspection.deprecated.PhelDeprecatedFunctionQuickFix

class PhelDeprecatedFunctionQuickFixTest {

    @Nested
    inner class FamilyName {

        @Test
        fun `should return consistent family name`() {
            val quickFix = PhelDeprecatedFunctionQuickFix("assoc")

            assertEquals("Replace with suggested alternative", quickFix.familyName)
        }

        @Test
        fun `family name should be same for different replacements`() {
            val quickFix1 = PhelDeprecatedFunctionQuickFix("assoc")
            val quickFix2 = PhelDeprecatedFunctionQuickFix("string/contains?")

            assertEquals(quickFix1.familyName, quickFix2.familyName)
        }
    }

    @Nested
    inner class Name {

        @Test
        fun `should name the replacement`() {
            assertEquals("Replace with 'assoc'", PhelDeprecatedFunctionQuickFix("assoc").name)
            assertEquals("Replace with 'string/contains?'", PhelDeprecatedFunctionQuickFix("string/contains?").name)
        }
    }
}
