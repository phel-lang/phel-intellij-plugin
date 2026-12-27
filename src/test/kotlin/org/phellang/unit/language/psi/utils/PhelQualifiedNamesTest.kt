package org.phellang.unit.language.psi.utils

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.language.psi.utils.PhelQualifiedNames

class PhelQualifiedNamesTest {

    /** `u/` is a name that is still being typed. */
    @Test
    fun `a name and the namespace in front of it`() {
        val expected = mapOf(
            "contains?" to (null to "contains?"),
            "str/join" to ("str" to "join"),
            "core\\str/upper-case" to ("core\\str" to "upper-case"),
            "schema.coercer/coerce" to ("schema.coercer" to "coerce"),
            "/" to (null to "/"),
            "c//" to ("c" to "/"),
            "a/b/c" to ("a" to "b/c"),
            "/symbol" to (null to "/symbol"),
            "u/" to ("u" to "u/"),
        )

        assertEquals(expected, expected.keys.associateWith {
            PhelQualifiedNames.qualifierOf(it) to it.substring(PhelQualifiedNames.nameStart(it))
        })
    }
}
