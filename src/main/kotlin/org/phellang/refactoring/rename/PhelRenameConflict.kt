package org.phellang.refactoring.rename

import com.intellij.psi.PsiElement
import com.intellij.refactoring.util.CommonRefactoringUtil

/**
 * A [place] that would break, or mean something else, after a rename.
 *
 * The [reason] is HTML and starts with a word: the dialog shows a tag that no space precedes as it is written.
 */
internal class PhelRenameConflict(val place: PsiElement, val reason: String)

internal fun emphasized(name: String): String = CommonRefactoringUtil.htmlEmphasize(name)
