package org.phellang.inspection.deprecated

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElementVisitor
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer.PairOrder
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Flags map destructuring pairs written key-first, `{:name n}`, which Phel 0.51.0 deprecated in favour of the
 * Clojure order, `{n :name}` (phel-lang #3115). An ordinary map literal is no pattern, and neither is the `:or` map.
 *
 * The two cases of `MapBindingDeconstructor::resolveNormalPair`:
 *
 * - `{:kw local}`, `{0 local}`, `{"str" local}`: only the value can be bound to, so the fix swaps the two.
 * - `{k v}`: both can be bound to, and the compiler evaluates `k` as the lookup key. There is no fix, as a swap
 *   would change which side is looked up.
 *
 * `PhelInvalidFormInspection` reports a pair that binds on neither side, such as `{:a :b}`.
 */
class PhelKeyFirstDestructuringInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitList(list: PhelList) {
                val maps = patternsDeclaredBy(list).flatMap(PhelDestructuringAnalyzer::mapPatterns)
                if (maps.isEmpty() || PhelFormWalker.isQuotedData(list)) return

                for (map in maps) reportKeyFirstPairs(map, holder)
            }
        }
    }

    private fun patternsDeclaredBy(list: PhelList): List<PhelForm> {
        val forms = PhelPsiUtils.activeForms(list)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text ?: return emptyList()

        return when (head) {
            in PhelSpecialForms.LET_LIKE -> {
                val vector = forms.getOrNull(1) as? PhelVec ?: return emptyList()
                PhelDestructuringAnalyzer.letPatterns(vector)
            }

            else -> if (!PhelParameterAnalyzer.declaresParameters(list)) emptyList()
            else PhelParameterAnalyzer.parameterVectorsOf(list).flatMap(PhelDestructuringAnalyzer::parameterPatterns)
        }
    }

    private fun reportKeyFirstPairs(map: PhelMap, holder: ProblemsHolder) {
        for (pair in PhelDestructuringAnalyzer.pairsOf(map)) {
            when (pair.order) {
                PairOrder.KEY_FIRST -> holder.registerProblem(
                    pair.left,
                    "Key-first map destructuring pair {${pair.left.text} ${pair.right.text}} is deprecated since Phel 0.51; " +
                            "write it binding-first, as {${pair.right.text} ${pair.left.text}}",
                    ProblemHighlightType.LIKE_DEPRECATED,
                    SwapToBindingFirstQuickFix(),
                )

                PairOrder.AMBIGUOUS -> holder.registerProblem(
                    pair.left,
                    "Ambiguous map destructuring pair {${pair.left.text} ${pair.right.text}}: both sides are binding forms, " +
                            "so Phel reads it key-first and evaluates '${pair.left.text}' as the lookup key; " +
                            "write the key as a keyword or a string to make the order unambiguous",
                    ProblemHighlightType.WEAK_WARNING,
                )

                PairOrder.BINDING_FIRST, PairOrder.UNBINDABLE -> Unit
            }
        }
    }

    /** `{:name n}` becomes `{n :name}`, with the whitespace between them kept. The problem is on the key. */
    private class SwapToBindingFirstQuickFix : LocalQuickFix {
        override fun getFamilyName(): String = "Swap to binding-first destructuring"

        override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
            val key = descriptor.psiElement as? PhelForm ?: return
            val map = key.parent as? PhelMap ?: return

            val entries = PhelPsiUtils.activeForms(map)
            val index = entries.indexOfFirst { it === key }
            val value = entries.getOrNull(index + 1) ?: return

            val docManager = PsiDocumentManager.getInstance(project)
            val document = map.containingFile.fileDocument

            val keyRange = key.textRange
            val valueRange = value.textRange
            val separator = document.getText(TextRange(keyRange.endOffset, valueRange.startOffset))

            document.replaceString(keyRange.startOffset, valueRange.endOffset, value.text + separator + key.text)
            docManager.commitDocument(document)
        }
    }
}
