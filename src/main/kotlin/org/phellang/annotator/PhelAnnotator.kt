package org.phellang.annotator

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.psi.PsiElement
import org.phellang.core.highlighting.PhelAnnotationConstants.COMMENTED_OUT_FORM
import org.phellang.annotator.analyzers.PhelCommentAnalyzer
import org.phellang.annotator.highlighters.PhelElementHighlighter
import org.phellang.annotator.highlighters.PhelRequireHighlighter
import org.phellang.annotator.highlighters.PhelSymbolHighlighter
import org.phellang.annotator.infrastructure.PhelAnnotationUtils
import org.phellang.language.psi.*

class PhelAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        // *Inspect Code* asks too, but changes nothing in the editor.
        if (!holder.isBatchMode) PhelChangeLocalityDetector.noteHighlighting(element)

        if (PhelCommentAnalyzer.isCommentedOutByFormComment(element)) {
            PhelAnnotationUtils.createAnnotation(holder, element, COMMENTED_OUT_FORM)
            return
        }

        // The ancestor walk of isInsideAnonFunction runs per branch, not for every whitespace, literal or list.
        when (element) {
            is PhelKeyword -> {
                if (PhelCommentAnalyzer.isInsideAnonFunction(element)) return
                PhelElementHighlighter.annotateKeyword(element, holder)
            }

            is PhelSymbol -> {
                if (PhelCommentAnalyzer.isInsideAnonFunction(element)) return
                val text = element.text
                if (PhelRequireHighlighter.annotateRequireNamespace(element, holder)) {
                    return
                }
                PhelSymbolHighlighter.annotateSymbol(element, text, holder)
            }

            is PhelHashFn -> {
                if (PhelCommentAnalyzer.isInsideAnonFunction(element)) return
                PhelElementHighlighter.annotateAnonymousFunction(element, holder)
            }
        }
    }
}
