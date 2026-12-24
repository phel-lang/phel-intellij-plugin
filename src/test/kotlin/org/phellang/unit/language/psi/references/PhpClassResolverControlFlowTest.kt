package org.phellang.unit.language.psi.references

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.project.IndexNotReadyException
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.phellang.language.psi.references.PhpIndexBridge
import java.io.IOException
import java.lang.reflect.InvocationTargetException

/**
 * `Method.invoke` wraps what the callee threw in an [InvocationTargetException], so a
 * [ProcessCanceledException] from a PHP stub-index query must be unwrapped and rethrown.
 */
class PhpClassResolverControlFlowTest {

    @Test
    fun `rethrows a ProcessCanceledException hidden inside an InvocationTargetException`() {
        val pce = ProcessCanceledException()

        val thrown = assertThrows(ProcessCanceledException::class.java) {
            PhpIndexBridge.rethrowIfPlatformControlFlow(InvocationTargetException(pce))
        }

        // The platform needs the PCE itself, not a wrapper.
        assertSame(pce, thrown)
    }

    @Test
    fun `rethrows an IndexNotReadyException hidden inside an InvocationTargetException`() {
        // Rethrown so the platform resolves again after indexing. A mock: `IndexNotReadyException.create()` needs an
        // Application, which exists only if an earlier test booted the platform.
        val indexNotReady = mock(IndexNotReadyException::class.java)

        assertThrows(IndexNotReadyException::class.java) {
            PhpIndexBridge.rethrowIfPlatformControlFlow(InvocationTargetException(indexNotReady))
        }
    }

    @Test
    fun `rethrows a bare ProcessCanceledException that was not wrapped`() {
        assertThrows(ProcessCanceledException::class.java) {
            PhpIndexBridge.rethrowIfPlatformControlFlow(ProcessCanceledException())
        }
    }

    @Test
    fun `rethrows an Error rather than absorbing it`() {
        assertThrows(StackOverflowError::class.java) {
            PhpIndexBridge.rethrowIfPlatformControlFlow(InvocationTargetException(StackOverflowError()))
        }
    }

    @Test
    fun `lets a genuine reflection failure through to the caller's fallback`() {
        // A PHP plugin API of another shape must not be rethrown: the resolver then finds no target.
        assertDoesNotThrow {
            PhpIndexBridge.rethrowIfPlatformControlFlow(NoSuchMethodException("getAnyByFQN"))
        }
        assertDoesNotThrow {
            PhpIndexBridge.rethrowIfPlatformControlFlow(InvocationTargetException(IOException("boom")))
        }
    }
}
