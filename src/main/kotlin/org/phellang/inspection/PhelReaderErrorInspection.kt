package org.phellang.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.inspection.analysis.PhelDuplicateKeyFinder
import org.phellang.inspection.analysis.PhelReaderTagFinder
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.PhelLiteralSyntax
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelReaderMacro
import org.phellang.language.psi.PhelRegexSyntax
import org.phellang.language.psi.PhelSet
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.discardsAForm

/**
 * Reports source Phel's reader rejects although its brackets match, so nothing in the file compiles. Phel 1.0 made
 * most of these errors (phel-lang #3524, #3607, #3709, #3802, #3998).
 *
 * In what the reader skips (a form after `#_`, or the branch of a reader conditional for another language) only a
 * broken literal and a `#_` without a form are such errors: Phel checks them before.
 */
class PhelReaderErrorInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitComment(comment: PsiComment) {
                if (comment.node.elementType == PhelTypes.FORM_COMMENT && !discardsAForm(comment)) {
                    report(comment, MISSING_FORM, "Expected a form after #_")
                }
            }

            override fun visitKeyword(keyword: PhelKeyword) {
                report(keyword.lastChild, BROKEN_LITERAL, PhelLiteralSyntax.keywordProblem(keyword.lastChild.text))
                reportMetadataOn(keyword)
            }

            override fun visitLiteral(literal: PhelLiteral) {
                report(literal.lastChild, BROKEN_LITERAL, problemWith(literal.lastChild))
                reportMetadataOn(literal)
            }

            override fun visitMap(map: PhelMap) {
                val forms = PhelPsiUtils.activeForms(map)
                if (forms.size % 2 != 0 && forms.none(PhelReadForms::holdsReaderConditional) && PhelReadForms.hasMatchingBrackets(map)) {
                    report(forms.last(), "PHEL210", "A map needs a value for every key")
                }
                reportDuplicates(PhelDuplicateKeyFinder.duplicateKeys(map))
            }

            override fun visitSet(set: PhelSet) = reportDuplicates(PhelDuplicateKeyFinder.duplicateElements(set))

            override fun visitHashFn(function: PhelHashFn) {
                if (PsiTreeUtil.getParentOfType(function, PhelHashFn::class.java) == null) return
                report(function.firstChild, "PHEL210", "#(...) cannot be nested; write the inner function with fn")
            }

            override fun visitSymbol(symbol: PhelSymbol) {
                val index = PLACEHOLDER.matchEntire(symbol.text)?.groupValues?.get(1) ?: return
                if (PsiTreeUtil.getParentOfType(symbol, PhelHashFn::class.java) == null) return
                if (index.trimStart('0').length > 3 || index.toInt() > MAX_PLACEHOLDER) {
                    report(symbol, "PHEL210", "#(...) takes at most $MAX_PLACEHOLDER arguments")
                }
            }

            override fun visitReaderMacro(marker: PhelReaderMacro) {
                PhelReaderTagFinder.problemWith(marker)?.let { problem ->
                    val severity = if (problem.isCertain) ProblemHighlightType.GENERIC_ERROR_OR_WARNING else ProblemHighlightType.WARNING
                    report(marker, "PHEL210", problem.message, severity)
                }
                if (marker.text != UNQUOTE && marker.text != UNQUOTE_SPLICING) return

                if (PhelReadForms.quasiquoteDepth(marker) <= 0) {
                    report(marker, "PHEL210", "${marker.text} is not valid outside quasiquote")
                } else if (marker.text == UNQUOTE_SPLICING && prefixBefore(marker)?.text == QUASIQUOTE) {
                    report(marker, "PHEL202", "~@ is only valid inside a collection within a quasiquote")
                }
            }

            private fun reportMetadataOn(form: PhelForm) {
                val metadata = form.metas.lastOrNull() ?: return
                if (form.readerMacros.any { it.textOffset > metadata.textOffset }) return

                val value = form.lastChild
                report(value, "PHEL210", "Metadata cannot be applied to ${value.text}; only a symbol, a collection or a function takes it")
            }

            private fun reportDuplicates(keys: List<PhelForm>) {
                for (key in keys) report(key, "PHEL203", "Duplicate key: ${key.text}")
            }

            private fun report(
                element: PsiElement,
                code: String,
                problem: String?,
                severity: ProblemHighlightType = ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
            ) {
                if (problem == null || code !in CHECKED_IN_SKIPPED_CODE && !PhelReadForms.isRead(element)) return
                holder.registerProblem(element, "[$code] $problem", severity)
            }
        }
    }

    private fun problemWith(literal: PsiElement): String? = when (literal.node.elementType) {
        PhelTypes.NUMBER, PhelTypes.RATIO, PhelTypes.HEXNUM, PhelTypes.BINNUM, PhelTypes.OCTNUM, PhelTypes.RADIXNUM ->
            PhelLiteralSyntax.numberProblem(literal.text)

        PhelTypes.STRING -> PhelLiteralSyntax.stringProblem(literal.text)
        PhelTypes.CHAR -> PhelLiteralSyntax.characterProblem(literal.text)
        PhelTypes.REGEX_LITERAL -> PhelRegexSyntax.problemIn(literal.text)?.let { "Invalid regex: $it" }
        else -> null
    }

    private fun prefixBefore(marker: PhelReaderMacro): PhelReaderMacro? =
        (marker.parent as? PhelForm)?.readerMacros?.lastOrNull { it.textOffset < marker.textOffset }

    private companion object {
        const val MISSING_FORM = "PHEL110"
        const val BROKEN_LITERAL = "PHEL120"
        val CHECKED_IN_SKIPPED_CODE = setOf(MISSING_FORM, BROKEN_LITERAL)
        const val QUASIQUOTE = "`"
        const val UNQUOTE = "~"
        const val UNQUOTE_SPLICING = "~@"
        const val MAX_PLACEHOLDER = 255
        val PLACEHOLDER = Regex("%(\\d+)")
    }
}
