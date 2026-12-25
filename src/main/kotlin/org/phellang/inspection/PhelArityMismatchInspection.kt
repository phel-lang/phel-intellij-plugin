package org.phellang.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import org.phellang.indexing.PhelArityResolver
import org.phellang.registry.accepts
import org.phellang.registry.describe
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelPipeShortFn
import org.phellang.language.psi.analysis.PhelReadForms

/** Warns when a call passes the wrong number of arguments to a known function. */
class PhelArityMismatchInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitList(o: PhelList) {
                val forms = PhelPsiUtils.activeForms(o)
                if (forms.isEmpty()) return

                val head = PhelPsiUtils.asSymbol(forms[0]) ?: return
                val name = head.text
                if (PhelArityCallSite.shouldSkip(o, head, name)) return

                val arities = PhelArityCallSite.specialFormArities(name) ?: PhelArityResolver.resolve(head) ?: return

                // A removed `|(...)` short function is one argument, not its `|` and its list.
                val argCount = PhelPipeShortFn.withoutMarkers(forms).size - 1
                if (!arities.accepts(argCount) && PhelReadForms.canBeCounted(o)) {
                    holder.registerProblem(
                        head,
                        "Wrong number of args ($argCount) passed to '$name'. Expected: ${arities.describe()}.",
                        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                    )
                }
            }
        }
    }
}
