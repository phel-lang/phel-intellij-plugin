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
                Method("secret", public = false),
                Method("__construct"),
            ),
        )

        val members = PhpIndexBridge.collectMembers(phpClass)

        assertEquals(listOf("format(\$date, \$zone)", "now()"), members.map { it.signature })
        assertEquals(listOf(false, true), members.map { it.isStatic })
        assertEquals(listOf(MemberKind.METHOD, MemberKind.METHOD), members.map { it.kind })
    }

    @Test
    fun `collects the public constants and fields, and a constant is always static`() {
        val phpClass = PhpClass(
            fields = listOf(
                Field("ATOM", constant = true), Field("zone"), Field("count", static = true), Field("secret", public = false),
            ),
        )

        val members = PhpIndexBridge.collectMembers(phpClass)

        assertEquals(listOf(MemberKind.CONSTANT, MemberKind.FIELD, MemberKind.FIELD), members.map { it.kind })
        assertEquals(listOf(true, false, true), members.map { it.isStatic })
        assertEquals(listOf("ATOM", null, "\$count"), members.map { it.phelName })
    }

    @Test
    fun `a method of an object has a dot in Phel`() {
        val members = PhpIndexBridge.collectMembers(PhpClass(methods = listOf(Method("format"), Method("now", static = true))))

        assertEquals(listOf(".format", "now"), members.map { it.phelName })
    }

    @Test
    fun `offers a method whose modifier and parameters cannot be read`() {
        val members = PhpIndexBridge.collectMembers(PhpClass(methods = listOf(NameOnly("format"))))

        assertEquals(listOf("format(...)"), members.map { it.signature })
    }

    @Test
    fun `finds the methods, the constants and the fields of a name as Phel tells them apart`() {
        val method = Method("size")
        val constant = Field("size", constant = true)
        val field = Field("size", static = true)
        val phpClass = PhpClass(methods = listOf(method, Method("now")), fields = listOf(constant, field))

        assertEquals(listOf<PsiElement>(method, constant), PhpIndexBridge.findMemberInClass(phpClass, "size"))
        assertEquals(listOf<PsiElement>(field), PhpIndexBridge.findMemberInClass(phpClass, "\$size"))
        assertEquals(listOf<PsiElement>(method), PhpIndexBridge.findMemberInClass(phpClass, ".size"))
        assertEquals(emptyList<PsiElement>(), PhpIndexBridge.findMemberInClass(phpClass, "\$now"))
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

    open class Member(name: String, private val static: Boolean, private val public: Boolean) : NameOnly(name) {
        fun getModifier(): Modifier = Modifier(static, public)
    }

    class Method(
        name: String,
        static: Boolean = false,
        public: Boolean = true,
        private val parameters: Array<Parameter> = emptyArray(),
    ) : Member(name, static, public) {
        fun getParameters(): Array<Parameter> = parameters
    }

    class Field(
        name: String,
        private val constant: Boolean = false,
        static: Boolean = false,
        public: Boolean = true,
    ) : Member(name, static, public) {
        fun isConstant(): Boolean = constant
    }

    class Parameter(private val phpName: String) {
        fun getName(): String = phpName
    }

    class Modifier(private val static: Boolean, private val public: Boolean) {
        fun isStatic(): Boolean = static
        fun isPublic(): Boolean = public
    }
}
