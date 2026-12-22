package org.phellang.inspection.deprecated

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElementVisitor
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer

/**
 * Flags the source forms Phel v0.52.0 removed, mirroring the compiler's own `PHEL012` error in
 * the IDE. v0.50.0 deprecated all four; v0.52.0 stopped accepting them, so a file holding one no
 * longer compiles and the report is no longer conditional on `--warn-deprecations`.
 *
 * One rule drives the interop entries: `php/` means host access, and is never a second spelling
 * for something Phel already says the Clojure way. The three interop forms in
 * [PhelSpecialForms.SUPERSEDED] each have a Clojure-style spelling that is now the only spelling;
 * they remain as the compilation target the shorthand expands to, which is why they still appear in
 * the registry. Completion no longer offers them (#350).
 *
 * The rest of the `php/` family is deliberately absent: `php/aget`, `php/aset`, `php/apush`,
 * `php/aunset`, `php/oset`, `php/ref` and `php/callable` each reach a PHP capability Phel has no
 * other word for, so they are current, not superseded.
 *
 * Every replacement here reorders or re-nests the call's arguments, and a fix that mangles a working
 * call is worse than none. So only `php/->` has one, and only where [PhelPhpArrowRewrite] can tell
 * what the call means. Everywhere else the message names the replacement.
 *
 * Sources: phel-lang ADR 0018 and `docs/errors/analyzer.md`, and phel-lang #2859 / #2877 / #2888.
 */
class PhelSupersededFormInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitSymbol(symbol: PhelSymbol) {
                val text = symbol.text ?: return
                val superseded = PhelSpecialForms.SUPERSEDED[text] ?: return

                // A local binding or a definition that happens to share the name is not the form.
                if (PhelSymbolAnalyzer.isLocalBindingOrReference(symbol)) return
                if (PhelSymbolAnalyzer.isDefinition(symbol)) return

                val removed = "[PHEL012] '$text' was removed as source in Phel 0.52"
                val edits = if (text == PHP_ARROW) PhelPhpArrowRewrite.editsFor(symbol) else null
                if (edits == null) {
                    holder.registerProblem(
                        symbol,
                        "$removed; write $superseded instead",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                    )
                } else {
                    holder.registerProblem(
                        symbol,
                        removed,
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                        ReplacePhpArrowQuickFix(PhelPhpArrowRewrite.preview(symbol, edits)),
                    )
                }
            }
        }
    }

    private class ReplacePhpArrowQuickFix(private val replacement: String) : LocalQuickFix {

        override fun getFamilyName(): String = "Replace 'php/->' with '.method' or '.-field'"

        override fun getName(): String =
            "Replace with '${StringUtil.shortenTextWithEllipsis(replacement.replace(WHITESPACE, " "), MAX_SHOWN, 0)}'"

        override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
            val arrow = descriptor.psiElement as? PhelSymbol ?: return
            val edits = PhelPhpArrowRewrite.editsFor(arrow) ?: return
            val documentManager = PsiDocumentManager.getInstance(project)
            // PsiDocumentManager.getDocument returns null for the copy of the file a preview is made on.
            val document = arrow.containingFile.fileDocument

            documentManager.doPostponedOperationsAndUnblockDocument(document)
            for ((range, text) in edits.asReversed()) {
                document.replaceString(range.startOffset, range.endOffset, text)
            }
            documentManager.commitDocument(document)
        }
    }

    private companion object {
        const val PHP_ARROW = "php/->"
        const val MAX_SHOWN = 60
        val WHITESPACE = Regex("\\s+")
    }
}
