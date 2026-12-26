package org.phellang.unit.refactoring

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.phellang.language.psi.PhelSymbol
import org.phellang.refactoring.PhelRefactoringSupportProvider

class PhelRefactoringSupportProviderTest {

    private val provider = PhelRefactoringSupportProvider()

    /** `PhelInplaceRenameHandler` renames them. With a second handler for one name the platform drops one of the two. */
    @Test
    fun `the inplace rename of the platform leaves symbols alone`() {
        val symbol = mock(PhelSymbol::class.java)

        assertFalse(provider.isInplaceRenameAvailable(symbol, null))
        assertFalse(provider.isMemberInplaceRenameAvailable(symbol, null))
    }
}
