package org.phellang.language.psi.references

import com.intellij.psi.PsiElement

/**
 * Member kinds surfaced from a PHP class. Private/protected members are excluded from completion
 * and resolution, since Phel can only call what is public from outside the class.
 */
enum class MemberKind { METHOD, CONSTANT, FIELD }

data class PhpMemberInfo(
    val name: String,
    val kind: MemberKind,
    val isStatic: Boolean,
    val signature: String,
    val element: PsiElement,
)
