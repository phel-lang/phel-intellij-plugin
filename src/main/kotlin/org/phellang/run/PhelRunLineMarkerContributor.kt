package org.phellang.run

import com.intellij.execution.lineMarker.ExecutorAction
import com.intellij.execution.lineMarker.RunLineMarkerContributor
import com.intellij.icons.AllIcons
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.run.test.PhelTestDetection

/** A Run icon on a file's `ns` and on each `deftest`. None on a `defn`: `phel run` takes a file, not a function. */
class PhelRunLineMarkerContributor : RunLineMarkerContributor() {

    override fun getInfo(element: PsiElement): Info? {
        // Runs for every element of the file, and a marker belongs on a leaf.
        if (element.firstChild != null) return null

        return namespaceInfo(element) ?: testInfo(element)
    }

    private fun namespaceInfo(element: PsiElement): Info? {
        if (element.text != NS_KEYWORD) return null

        val file = element.containingFile as? PhelFile ?: return null
        val declaration = PhelNamespaceForm.findNamespaceDeclaration(file) ?: return null
        val head = PhelPsiUtils.asSymbol(declaration.forms.firstOrNull()) ?: return null
        if (!PsiTreeUtil.isAncestor(head, element, false)) return null

        return info("Run ${file.name}")
    }

    private fun testInfo(element: PsiElement): Info? {
        val name = PhelTestDetection.deftestHeadedBy(element) ?: return null

        return info("Run $name")
    }

    private fun info(tooltip: String): Info =
        Info(AllIcons.RunConfigurations.TestState.Run, ExecutorAction.getActions(0), { tooltip })

    private companion object {
        const val NS_KEYWORD = "ns"
    }
}
