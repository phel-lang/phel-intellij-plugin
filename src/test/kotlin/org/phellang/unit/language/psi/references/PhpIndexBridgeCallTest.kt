package org.phellang.unit.language.psi.references

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.FakePsiElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.phellang.language.psi.references.PhpIndexBridge

/** What the real PHP plugin never shows a test: a call that fails, and methods that are gone or have changed. */
class PhpIndexBridgeCallTest {

    private val cancellation = ProcessCanceledException()

    @Test
    fun `answers what the method returns`() {
        assertEquals("answer", PhpIndexBridge.call(Target(), "answers"))
    }

    @Test
    fun `a method that throws answers nothing`() {
        assertNull(PhpIndexBridge.call(Target(), "fails"))
    }

    @Test
    fun `a missing method answers nothing`() {
        assertNull(PhpIndexBridge.call(Target(), "isNotThere"))
    }

    /** Reflection wraps both, and the platform needs the cancellation itself. */
    @Test
    fun `a cancellation and an error inside the method pass through`() {
        val thrown = assertThrows(ProcessCanceledException::class.java) { PhpIndexBridge.call(Target(), "cancels") }

        assertSame(cancellation, thrown)
        assertThrows(StackOverflowError::class.java) { PhpIndexBridge.call(Target(), "overflows") }
    }

    @Test
    fun `offers a method whose modifier and parameters cannot be read`() {
        val members = PhpIndexBridge.collectMembers(PhpClass(methods = listOf(NameOnly("format"))))

        assertEquals(listOf("format(...)"), members.map { it.signature })
    }

    @Test
    fun `a class that cannot list its members has none`() {
        assertEquals(emptyList<PsiElement>(), PhpIndexBridge.findMemberInClass(NameOnly("Broken"), "format"))
    }

    inner class Target {
        fun answers(): String = "answer"
        fun fails(): String = throw IllegalStateException("broken")
        fun cancels(): String = throw cancellation
        fun overflows(): String = throw StackOverflowError()
    }

    open class NameOnly(private val phpName: String) : FakePsiElement() {
        override fun getName(): String = phpName
        override fun getParent(): PsiElement? = null
    }

    class PhpClass(private val methods: List<PsiElement>) : NameOnly("DateTime") {
        fun getMethods(): Collection<PsiElement> = methods
    }
}
