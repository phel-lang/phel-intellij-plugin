package org.phellang.unit.language.psi.references

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.FakePsiElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.phellang.language.psi.references.MemberKind
import org.phellang.language.psi.references.PhpIndexBridge

/** The reflective calls to the PHP plugin, against classes of the same shape as the plugin's own. */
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

    @Test
    fun `a cancellation inside the method passes through`() {
        val thrown = assertThrows(ProcessCanceledException::class.java) { PhpIndexBridge.call(Target(), "cancels") }

        assertSame(cancellation, thrown)
    }

    @Test
    fun `collects the public methods with their signatures, without the constructor`() {
        val phpClass = PhpClass(
            methods = listOf(
                Method("format", parameters = arrayOf(Parameter("date"), Parameter("zone"))),
                Method("now", static = true),
                Method("secret", access = Access.PRIVATE),
                Method("__construct"),
            ),
        )

        val members = PhpIndexBridge.collectMembers(phpClass)

        assertEquals(listOf("format(\$date, \$zone)", "now()"), members.map { it.signature })
        assertEquals(listOf(false, true), members.map { it.isStatic })
        assertEquals(listOf(MemberKind.METHOD, MemberKind.METHOD), members.map { it.kind })
    }

    @Test
    fun `collects constants and fields, and only a constant is static without being asked`() {
        val phpClass = PhpClass(fields = listOf(Field("ATOM", constant = true), Field("zone", constant = false)))

        val members = PhpIndexBridge.collectMembers(phpClass)

        assertEquals(listOf(MemberKind.CONSTANT, MemberKind.FIELD), members.map { it.kind })
        assertEquals(listOf(true, false), members.map { it.isStatic })
    }

    @Test
    fun `offers a method whose modifier and parameters cannot be read`() {
        val members = PhpIndexBridge.collectMembers(PhpClass(methods = listOf(NameOnly("format"))))

        assertEquals(listOf("format(...)"), members.map { it.signature })
    }

    @Test
    fun `finds the methods and the fields of a name`() {
        val method = Method("format")
        val field = Field("format", constant = false)
        val phpClass = PhpClass(methods = listOf(method, Method("now")), fields = listOf(field))

        assertEquals(listOf<PsiElement>(method, field), PhpIndexBridge.findMemberInClass(phpClass, "format"))
    }

    @Test
    fun `a class that cannot list its members has none`() {
        assertEquals(emptyList<PsiElement>(), PhpIndexBridge.findMemberInClass(NameOnly("Broken"), "format"))
    }

    inner class Target {
        fun answers(): String = "answer"
        fun fails(): String = throw IllegalStateException("broken")
        fun cancels(): String = throw cancellation
    }

    open class NameOnly(private val phpName: String) : FakePsiElement() {
        override fun getName(): String = phpName
        override fun getParent(): PsiElement? = null
    }

    class PhpClass(
        private val methods: List<PsiElement> = emptyList(),
        private val fields: List<PsiElement> = emptyList(),
    ) : NameOnly("DateTime") {
        fun getMethods(): Collection<PsiElement> = methods
        fun getFields(): Collection<PsiElement> = fields
    }

    class Method(
        name: String,
        private val static: Boolean = false,
        private val access: Access = Access.PUBLIC,
        private val parameters: Array<Parameter> = emptyArray(),
    ) : NameOnly(name) {
        fun isStatic(): Boolean = static
        fun getModifier(): Modifier = Modifier(access)
        fun getParameters(): Array<Parameter> = parameters
    }

    /** Has no `isStatic`, which a constant does not need to be static. */
    class Field(name: String, private val constant: Boolean) : NameOnly(name) {
        fun isConstant(): Boolean = constant
        fun getModifier(): Modifier = Modifier(Access.PUBLIC)
    }

    class Parameter(private val phpName: String) {
        fun getName(): String = phpName
    }

    class Modifier(private val access: Access) {
        fun getAccess(): Access = access
    }

    enum class Access { PUBLIC, PRIVATE }
}
