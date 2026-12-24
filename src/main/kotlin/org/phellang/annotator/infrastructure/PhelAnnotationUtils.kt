package org.phellang.annotator.infrastructure

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import org.phellang.annotator.validators.PhelValidationProblem

object PhelAnnotationUtils {
    fun createAnnotation(holder: AnnotationHolder, element: PsiElement, textAttributes: TextAttributesKey) {
        createAnnotation(holder, element.textRange, textAttributes)
    }

    private fun createAnnotation(holder: AnnotationHolder, range: TextRange, textAttributes: TextAttributesKey) {
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION).range(range).textAttributes(textAttributes).create()
    }

    /** Renders whatever a validator reported: a warning, and a fix when one applies. */
    fun report(holder: AnnotationHolder, element: PsiElement, problem: PhelValidationProblem) {
        val annotation = holder.newAnnotation(HighlightSeverity.WARNING, problem.message).range(element.textRange)
        problem.quickFix?.let { annotation.withFix(it) }
        annotation.create()
    }

    fun shouldAnnotate(element: PsiElement?): Boolean {
        return element != null && element.textRange != null && element.textRange.length > 0
    }

    fun isValidText(text: String?): Boolean {
        return !text.isNullOrBlank()
    }
}
