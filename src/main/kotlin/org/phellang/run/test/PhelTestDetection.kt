package org.phellang.run.test

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Finds `deftest` forms and test files. A test file is one whose `ns` requires `phel\test`, wherever it lies: the test
 * directories are set in `phel-config.php`, which only PHP can evaluate.
 */
object PhelTestDetection {

    fun isTestFile(file: PhelFile): Boolean {
        val declaration = PhelNamespaceForm.findNamespaceDeclaration(file) ?: return false
        return PhelNamespaceUtils.isNamespaceRequired(declaration, TEST_NAMESPACE)
    }

    /** The test [list] defines, or null when it is not a `deftest`. */
    fun deftestName(list: PhelList): String? {
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return null

        val head = PhelPsiUtils.asSymbol(forms[0])?.text ?: return null
        if (!isDeftest(head)) return null

        return PhelPsiUtils.asSymbol(forms[1])?.text
    }

    /** The name of the test whose head is [element], or null. Runs for every leaf, so the cheap checks come first. */
    fun deftestHeadedBy(element: PsiElement): String? {
        val text = element.text
        if (text != DEFTEST && !text.endsWith(ALIASED_DEFTEST)) return null

        val file = element.containingFile as? PhelFile ?: return null
        if (!isTestFile(file)) return null

        val list = PsiTreeUtil.getParentOfType(element, PhelList::class.java) ?: return null
        if (list.parent !== file) return null

        val name = deftestName(list) ?: return null
        val head = PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(list).firstOrNull()) ?: return null
        if (!PsiTreeUtil.isAncestor(head, element, false)) return null

        return name
    }

    /** The test [element] sits inside, however deep, or null when it is not within one. */
    fun enclosingDeftestName(element: PsiElement): String? {
        var list = PsiTreeUtil.getParentOfType(element, PhelList::class.java)
        while (list != null) {
            if (list.parent is PhelFile) return deftestName(list)
            list = PsiTreeUtil.getParentOfType(list, PhelList::class.java)
        }

        return null
    }

    /** `deftest` when referred, `t/deftest` when the require was aliased with `:as`. */
    private fun isDeftest(head: String): Boolean = head == DEFTEST || head.endsWith(ALIASED_DEFTEST)

    private const val DEFTEST = "deftest"

    private const val ALIASED_DEFTEST = "/$DEFTEST"

    private const val TEST_NAMESPACE = "phel\\test"
}
