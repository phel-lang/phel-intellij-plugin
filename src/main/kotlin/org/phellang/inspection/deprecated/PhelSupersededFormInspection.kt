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
import org.phellang.language.psi.analysis.PhelFormWalker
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
 * A fix that mangles a working call is worse than none, and most replacements here re-nest the
 * call's arguments. So the interop forms have one only where [PhelPhpInteropRewrite] can tell what the
 * call means, and `set-var` has none: its replacement depends on what the call is for. Without a fix,
 * the message names the replacement.
 *
 * Phel 1.0 also stopped reading a class member behind `php/`: `php/PDO::ATTR_ERRMODE` is a `PHEL007`.
 *
 * Sources: phel-lang ADR 0018 and `docs/errors/analyzer.md`, and phel-lang #2859 / #2877 / #2888.
 */
class PhelSupersededFormInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitSymbol(symbol: PhelSymbol) {
                val text = symbol.text ?: return
                if (PhelPhpInteropRewrite.isClassMember(symbol)) return reportClassMember(symbol)
                val superseded = PhelSpecialForms.SUPERSEDED[text] ?: return

                // A local binding or a definition that happens to share the name is not the form.
                if (PhelSymbolAnalyzer.isLocalBindingOrReference(symbol)) return
                if (PhelSymbolAnalyzer.isDefinition(symbol)) return
                // The compiler takes the name as data, as in `(special-symbol? 'php/new)`.
                if (PhelFormWalker.isQuotedData(symbol)) return

                val removed = "[PHEL012] '$text' was removed as source in Phel 0.52"
                val edits = PhelPhpInteropRewrite.editsFor(symbol)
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
                        RespellInteropQuickFix(PhelPhpInteropRewrite.preview(symbol, edits)),
                    )
                }
            }

            private fun reportClassMember(symbol: PhelSymbol) {
                val spelling = PhelPhpInteropRewrite.classMemberSpelling(symbol)
                holder.registerProblem(
                    symbol,
                    "[PHEL007] '${symbol.text}' is not accepted since Phel 1.0: php/ does not reach class members",
                    ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                    *listOfNotNull(spelling?.let { RespellClassMemberQuickFix(it) }).toTypedArray(),
                )
            }
        }
    }

    private class RespellInteropQuickFix(private val replacement: String) : LocalQuickFix {

        override fun getFamilyName(): String = "Replace removed interop form"

        override fun getName(): String =
            "Replace with '${StringUtil.shortenTextWithEllipsis(replacement.replace(WHITESPACE, " "), MAX_SHOWN, 0)}'"

        override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
            val head = descriptor.psiElement as? PhelSymbol ?: return
            val edits = PhelPhpInteropRewrite.editsFor(head) ?: return
            val documentManager = PsiDocumentManager.getInstance(project)
            // PsiDocumentManager.getDocument returns null for the copy of the file a preview is made on.
            val document = head.containingFile.fileDocument

            documentManager.doPostponedOperationsAndUnblockDocument(document)
            for ((range, text) in edits.asReversed()) {
                document.replaceString(range.startOffset, range.endOffset, text)
            }
            documentManager.commitDocument(document)
        }
    }

    private class RespellClassMemberQuickFix(private val spelling: String) : LocalQuickFix {

        override fun getFamilyName(): String = "Replace removed interop form"

        override fun getName(): String = "Replace with '$spelling'"

        override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
            val range = descriptor.psiElement.textRange
            val document = descriptor.psiElement.containingFile.fileDocument
            document.replaceString(range.startOffset, range.endOffset, spelling)
            PsiDocumentManager.getInstance(project).commitDocument(document)
        }
    }

    private companion object {
        const val MAX_SHOWN = 60
        val WHITESPACE = Regex("\\s+")
    }
}
