package org.phellang.annotator.highlighters

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.annotator.infrastructure.PhelAnnotationUtils
import org.phellang.annotator.validators.PhelImportValidator
import org.phellang.annotator.validators.PhelReferSymbolValidator
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelReadForms

object PhelRequireHighlighter {
    /** Reports what is wrong with a name in a `(:require ...)`. False when [symbol] is no such name. */
    fun annotateRequireNamespace(symbol: PhelSymbol, holder: AnnotationHolder): Boolean {
        if (annotateReferSymbol(symbol, holder)) {
            return true
        }

        if (!isNamespaceInRequireForm(symbol)) {
            return false
        }

        // Another platform has namespaces of its own.
        if (PhelReadForms.isRead(symbol)) {
            PhelImportValidator.validateImport(symbol).forEach { problem ->
                PhelAnnotationUtils.report(holder, symbol, problem)
            }
        }

        return true
    }

    private fun annotateReferSymbol(symbol: PhelSymbol, holder: AnnotationHolder): Boolean {
        if (!PhelReferSymbolValidator.isInsideReferVector(symbol)) {
            return false
        }

        PhelReferSymbolValidator.validateReferSymbol(symbol).forEach { problem ->
            PhelAnnotationUtils.report(holder, symbol, problem)
        }

        return true
    }

    private fun isNamespaceInRequireForm(symbol: PhelSymbol): Boolean {
        val text = symbol.text

        // `app.util`, or `app\util` as older Phel writes it.
        if (!text.contains('.') && !text.contains('\\')) {
            return false
        }

        val parentList = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false

        val firstChild = parentList.children.firstOrNull()

        return firstChild is PhelKeyword && firstChild.text == ":require"
    }
}
