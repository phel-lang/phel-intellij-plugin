package org.phellang.language.psi.analysis

import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.PsiSearchHelper
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.infrastructure.PhelFileType
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.phelFileChanges
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** The reader tags a project adds to Phel's own with `(register-tag "date" parse-date)`, as in `#date "2026-01-01"`. */
internal object PhelRegisteredTags {

    private const val REGISTER_TAG = "register-tag"

    /** The word index splits a name at its hyphens. */
    private const val INDEXED_WORD = "register"

    private val STRING = Regex("\"([^\"\\\\]+)\"")
    private val KEY: Key<CachedValue<Tags>> = Key.create("phel.registeredTags")
    private val FILE_KEY: Key<CachedValue<List<String?>>> = Key.create("phel.registeredTagsOfFile")

    /** [isComplete] is false when some name is computed, so that any tag may be registered. */
    private class Tags(val names: Set<String>, val isComplete: Boolean)

    /** Whether [tag], without its `#`, is registered, or may be. */
    fun mayHave(project: Project, tag: String): Boolean {
        val tags = CachedValuesManager.getManager(project).getCachedValue(project, KEY, {
            CachedValueProvider.Result.create(collect(project), phelFileChanges(project))
        }, false)

        return !tags.isComplete || tag in tags.names
    }

    private fun collect(project: Project): Tags {
        val names = ArrayList<String?>()
        val phelFiles =
            GlobalSearchScope.getScopeRestrictedByFileTypes(GlobalSearchScope.allScope(project), PhelFileType.INSTANCE)

        PsiSearchHelper.getInstance(project).processAllFilesWithWord(INDEXED_WORD, phelFiles, { file ->
            if (file is PhelFile) names += cachedPerPsi(file, FILE_KEY) { namesIn(file) }
            true
        }, true)

        return Tags(names.filterNotNull().toSet(), isComplete = null !in names)
    }

    /** The registered names in [file], null standing for one that is computed. */
    private fun namesIn(file: PhelFile): List<String?> =
        PsiTreeUtil.findChildrenOfType(file, PhelList::class.java)
            .filter { PhelFormWalker.headText(it)?.substringAfterLast('/') == REGISTER_TAG }
            .map { PhelPsiUtils.activeForms(it).getOrNull(1)?.text?.let(STRING::matchEntire)?.groupValues?.get(1) }
}
