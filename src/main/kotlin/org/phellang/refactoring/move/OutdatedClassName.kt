package org.phellang.refactoring.move

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.phellang.language.psi.references.PhpClassReference

/** A full name in Phel code that [phpClass] had before it was moved. */
internal class OutdatedClassName(private val reference: PhpClassReference, private val phpClass: PsiElement) {
    val file: PsiFile get() = reference.element.containingFile

    fun update() {
        reference.bindToElement(phpClass)
    }
}
