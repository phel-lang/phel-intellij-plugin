package org.phellang.inspection.deprecated

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import org.phellang.registry.DeprecationInfo
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer

class PhelDeprecatedFunctionInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitSymbol(symbol: PhelSymbol) {
                // Asked first: it is a look-up, and hardly any function is deprecated.
                val deprecation = PhelStandardLibraryFunctions.namedBy(symbol)?.deprecation ?: return

                // A parameter or a let binding may have the name of a core function.
                if (PhelSymbolAnalyzer.isLocalBindingOrReference(symbol)) return
                if (PhelSymbolAnalyzer.isDefinition(symbol)) return
                if (PhelFormWalker.isQuotedData(symbol)) return

                registerProblem(holder, symbol, symbol.text, deprecation)
            }
        }
    }

    private fun registerProblem(
        holder: ProblemsHolder, symbol: PhelSymbol, functionName: String, deprecation: DeprecationInfo
    ) {
        val message = DeprecationMessageBuilder.build(functionName, deprecation)
        val replacement = deprecation.replacement

        if (replacement != null) {
            holder.registerProblem(
                symbol, message, ProblemHighlightType.LIKE_DEPRECATED, PhelDeprecatedFunctionQuickFix(replacement)
            )
        } else {
            holder.registerProblem(
                symbol, message, ProblemHighlightType.LIKE_DEPRECATED
            )
        }
    }
}
