package org.phellang.annotator

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.psi.PsiElement
import org.phellang.annotator.analyzers.PhelCommentAnalyzer
import org.phellang.annotator.highlighters.PhelRequireHighlighter
import org.phellang.annotator.highlighters.PhelSymbolHighlighter
import org.phellang.annotator.infrastructure.PhelAnnotationUtils
import org.phellang.core.highlighting.PhelAnnotationConstants.ANONYMOUS_FUNCTION
import org.phellang.core.highlighting.PhelAnnotationConstants.COMMENTED_OUT_FORM
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelSymbol

class PhelAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        // *Inspect Code* asks too, but changes nothing in the editor.
        if (!holder.isBatchMode) PhelChangeLocalityDetector.noteHighlighting(element)

        val discarded = PhelCommentAnalyzer.discardedFormAround(element)
        if (discarded != null) {
            // One highlight covers everything in the form.
            if (discarded === element) PhelAnnotationUtils.createAnnotation(holder, element, COMMENTED_OUT_FORM)
            return
        }

        // Everything else has its colour from the lexer. The ancestor walk of isInsideAnonFunction runs per branch, not
        // for every whitespace, literal or list.
        when (element) {
            is PhelSymbol -> {
                // The short function has one colour for all of it, but the names in it are checked.
                if (PhelCommentAnalyzer.isInsideAnonFunction(element)) return PhelSymbolHighlighter.reportProblems(element, holder)
                if (PhelRequireHighlighter.annotateRequireNamespace(element, holder)) {
                    return
                }
                PhelSymbolHighlighter.annotateSymbol(element, holder)
            }

            is PhelHashFn -> {
                if (PhelCommentAnalyzer.isInsideAnonFunction(element)) return
                PhelAnnotationUtils.createAnnotation(holder, element, ANONYMOUS_FUNCTION)
            }
        }
    }
}
