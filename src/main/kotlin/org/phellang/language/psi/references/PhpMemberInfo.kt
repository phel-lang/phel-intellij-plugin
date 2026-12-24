package org.phellang.language.psi.references

import com.intellij.psi.PsiElement

enum class MemberKind { METHOD, CONSTANT, FIELD }

data class PhpMemberInfo(
    val name: String,
    val kind: MemberKind,
    val isStatic: Boolean,
    val signature: String,
    val element: PsiElement,
)
