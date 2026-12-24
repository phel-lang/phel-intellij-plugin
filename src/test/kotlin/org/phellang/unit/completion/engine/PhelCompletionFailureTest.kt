package org.phellang.unit.completion.engine

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.util.ProcessingContext
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.phellang.completion.engine.PhelMainCompletionProvider
import org.phellang.completion.engine.PhelNsKeywordCompletionProvider

/** The IDE reports what a provider throws, so a provider must not keep it to itself. */
class PhelCompletionFailureTest {

    @Test
    fun `a failure in the main completion reaches the IDE`() = assertFailureEscapes(PhelMainCompletionProvider())

    @Test
    fun `a failure in the ns keyword completion reaches the IDE`() =
        assertFailureEscapes(PhelNsKeywordCompletionProvider())

    private fun assertFailureEscapes(provider: CompletionProvider<CompletionParameters>) {
        val failure = IllegalStateException("broken")
        val parameters = mock(CompletionParameters::class.java)
        `when`(parameters.position).thenThrow(failure)

        val thrown = assertThrows(IllegalStateException::class.java) {
            provider.addCompletionVariants(parameters, ProcessingContext(), mock(CompletionResultSet::class.java))
        }

        assertSame(failure, thrown)
    }
}
