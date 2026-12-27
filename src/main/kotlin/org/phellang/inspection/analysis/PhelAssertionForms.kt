package org.phellang.inspection.analysis

import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.filesSpelling
import org.phellang.language.psi.files.phelFileChanges
import org.phellang.language.psi.files.phelFiles
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/**
 * The forms that `is` of `phel.test` reads as an assertion, such as `(is (thrown? ...))`. It goes by the name alone and
 * never resolves it, so a file does not have to refer it.
 */
internal object PhelAssertionForms {

    private val SHIPPED = setOf("thrown?", "thrown-with-msg?", "output?")

    /** A project adds its own with `(defmethod phel.test/assert-expr 'my-form [message form] ...)`. */
    private const val ASSERT_EXPR = "assert-expr"
    private const val DEFMETHOD = "defmethod"

    private val KEY: Key<CachedValue<Set<String>>> = Key.create("phel.assertions")
    private val FILE_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.assertionsOfFile")

    fun isNameOfOne(symbol: PhelSymbol): Boolean {
        val form = symbol.parent as? PhelList ?: return false
        if (PhelFormWalker.headSymbol(form) !== symbol || !isAsserted(form)) return false

        return symbol.text in SHIPPED || symbol.text in addedBy(symbol.project)
    }

    /** The first argument of an `is`, or the template of an `are`, which becomes one for each row. */
    private fun isAsserted(form: PhelList): Boolean {
        val call = form.parent
        if (call !is PhelList && call !is PhelHashFn) return false

        val position = when (PhelFormWalker.headName(call)) {
            "is" -> 1
            "are" -> 2
            else -> return false
        }

        return PhelPsiUtils.activeForms(call).getOrNull(position) === form
    }

    private fun addedBy(project: Project): Set<String> =
        CachedValuesManager.getManager(project).getCachedValue(project, KEY, {
            val files = phelFiles(project, GlobalSearchScope.projectScope(project))
            val names = filesSpelling(project, files, ASSERT_EXPR).flatMapTo(HashSet(), ::addedIn)

            CachedValueProvider.Result.create(names, phelFileChanges(project))
        }, false)

    private fun addedIn(file: PhelFile): Set<String> = cachedPerPsi(file, FILE_KEY) {
        PhelFormWalker.topLevelCalls(file)
            .filter { PhelFormWalker.headText(it) == DEFMETHOD }
            .map(PhelPsiUtils::activeForms)
            .filter { PhelPsiUtils.asSymbol(it.getOrNull(1))?.let(PhelPsiUtils::getName) == ASSERT_EXPR }
            .mapNotNullTo(HashSet()) { PhelPsiUtils.asSymbol(it.getOrNull(2))?.text }
    }
}
