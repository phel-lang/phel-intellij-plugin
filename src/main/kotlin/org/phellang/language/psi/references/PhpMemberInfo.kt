package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelInteropShorthands.METHOD_MARK
import org.phellang.language.psi.PhelInteropShorthands.STATIC_FIELD_MARK

enum class MemberKind { METHOD, CONSTANT, FIELD }

data class PhpMemberInfo(
    val name: String,
    val kind: MemberKind,
    val isStatic: Boolean,
    val signature: String,
    val element: PsiElement,
) {
    /** What Phel writes behind the `Foo/`, or null for the field of an object, which is only there with the object. */
    val phelName: String?
        get() = when {
            kind == MemberKind.FIELD -> (STATIC_FIELD_MARK + name).takeIf { isStatic }
            isStatic -> name
            else -> METHOD_MARK + name
        }
}
