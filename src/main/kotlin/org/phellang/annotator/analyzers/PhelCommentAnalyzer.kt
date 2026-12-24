package org.phellang.annotator.analyzers

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import org.phellang.language.psi.*
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

object PhelCommentAnalyzer {
    private const val FORM_COMMENT_MARKER = "#_"

    private const val ANON_FN_MARKER = "#("

    private val MARKERS_KEY: Key<CachedValue<Markers>> = Key.create("phel.markers")

    /** Most files have neither, which spares every element the walk through its ancestors. */
    private class Markers(text: String) {
        val hasFormComment = FORM_COMMENT_MARKER in text
        val hasAnonFunction = ANON_FN_MARKER in text
    }

    /** The form that `#_` discards and that [element] is or stands in, or null. */
    fun discardedFormAround(element: PsiElement): PhelForm? {
        if (!markersIn(element.containingFile).hasFormComment) return null

        return PhelPsiUtils.discardedFormAround(element)
    }

    fun isInsideAnonFunction(element: PsiElement): Boolean {
        val file = element.containingFile
        if (file != null && !markersIn(file).hasAnonFunction) return false

        var current = element.parent
        while (current != null) {
            if (current is PhelHashFn) {
                return true
            }
            current = current.parent
        }
        return false
    }

    private fun markersIn(file: PsiFile): Markers = cachedPerPsi(file, MARKERS_KEY) { Markers(file.text) }
}
