package org.phellang.inspection.quickfixes

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Creates a `defn` for a name that is called but does not exist. It goes above the calling form: Phel resolves a
 * symbol against what the file has defined so far, and fails with `PHEL001` for a definition further down.
 */
class PhelCreateFunctionQuickFix(private val functionName: String) : LocalQuickFix {

    override fun getFamilyName(): String = "Create function"

    override fun getName(): String = "Create function '$functionName'"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val symbol = descriptor.psiElement ?: return
        val call = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return
        val anchor = topLevelFormContaining(call) ?: return

        val document = symbol.containingFile.fileDocument

        val definition = "(defn $functionName [${parameterNames(call).joinToString(" ")}]\n  )\n\n"
        document.insertString(anchor.textRange.startOffset, definition)

        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    /** The top-level form [call] is in, or [call] itself. */
    private fun topLevelFormContaining(call: PhelList): PsiElement? {
        var current: PsiElement = call

        while (true) {
            val parent = current.parent ?: return null
            if (parent is PhelFile) return current
            current = parent
        }
    }

    /** The arguments' own names, so `(greet user 1)` gives `[user arg2]`. */
    private fun parameterNames(call: PhelList): List<String> {
        val arguments = PhelPsiUtils.activeForms(call).drop(1)
        val names = mutableListOf<String>()

        arguments.forEachIndexed { index, argument ->
            // Only a bare symbol: asSymbol also reads through a prefix, as in `'n`.
            val candidate = PhelPsiUtils.asSymbol(argument)
                ?.takeIf { it.textRange == argument.textRange }
                ?.text

            names += candidate?.takeIf { it.isValidName() && it !in names } ?: "arg${index + 1}"
        }

        return names
    }

    /** `&` marks a rest parameter, and `%` and `$` start the arguments of a short function. */
    private fun String.isValidName(): Boolean =
        isNotBlank() && !startsWith("&") && !startsWith("%") && !startsWith("$") && !contains("/")
}
