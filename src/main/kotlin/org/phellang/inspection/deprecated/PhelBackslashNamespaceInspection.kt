package org.phellang.inspection.deprecated

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElementVisitor
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelFormWalker

/**
 * Flags a `\` between the parts of a name: `phel\string`, `(:use Foo\Bar)`, `\Foo\Bar/baz`. Phel separates
 * them with dots, and warns about each backslash since 0.50. It accepts them until 2.0.
 *
 * The one in front of a name, as in `\DateTime`, is no separator, and stays valid.
 */
class PhelBackslashNamespaceInspection : LocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitSymbol(symbol: PhelSymbol) {
                val text = symbol.text ?: return
                if (!text.removePrefix("\\").contains('\\')) return
                if (PhelInteropShorthands.isPhpQualified(text) || PhelTypeTags.isTypeTag(symbol)) return
                if (PhelFormWalker.isQuotedData(symbol)) return

                holder.registerProblem(
                    symbol,
                    "Backslash namespace separator is deprecated since Phel 0.35; use '.' instead",
                    ProblemHighlightType.LIKE_DEPRECATED,
                    *listOfNotNull(ConvertToDotSeparatorQuickFix().takeIf { keepsItsMeaning(symbol) }).toTypedArray(),
                )
            }
        }
    }

    /** `\vendor\Foo` is a class, and `vendor.Foo` a Phel namespace anywhere but in `(:use vendor.Foo)`. */
    private fun keepsItsMeaning(symbol: PhelSymbol): Boolean {
        val text = symbol.text
        return !text.startsWith("\\") || text[1] in 'A'..'Z' || PhelNamespaceUtils.isUseClassSymbol(symbol)
    }

    private class ConvertToDotSeparatorQuickFix : LocalQuickFix {
        override fun getFamilyName(): String = "Convert to dot-separated name"

        // Runs in the platform's write action: a failed document edit rolls back and is
        // reported. Catching it here made the quick fix a silent no-op.
        override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
            val symbol = descriptor.psiElement as? PhelSymbol ?: return
            val replacement = symbol.text.removePrefix("\\").replace('\\', '.')
            val document = symbol.containingFile.fileDocument
            val range = symbol.textRange

            document.replaceString(range.startOffset, range.endOffset, replacement)
            PsiDocumentManager.getInstance(project).commitDocument(document)
        }
    }
}
