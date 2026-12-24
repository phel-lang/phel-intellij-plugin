package org.phellang.inspection.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelDefinitionPrivacy
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelTopLevelForm
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** Finds the private definitions that nothing mentions in their namespace, which alone can use them. */
internal object PhelUnusedPrivateDefinitionFinder {

    private val MENTIONED_NAMES_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.unusedPrivate.mentionedNames")

    /** The names of the unused private definitions in [file]. */
    fun unusedPrivateDefinitionsIn(file: PhelFile): List<PhelSymbol> {
        val definitions = PhelFormWalker.topLevelCalls(file).mapNotNull(::privateNameDefinedBy)
        if (definitions.isEmpty()) return emptyList()

        val names = definitions.mapTo(HashSet()) { it.text }
        val mentions = mentionsIn(file).filter { it.text in names }.groupBy { it.text }
        // A recursive call counts as a use, so a function that only calls itself is not reported.
        val unusedHere = definitions.filter { name -> mentions[name.text].orEmpty().all { it === name } }
        if (unusedHere.isEmpty()) return emptyList()

        val otherFiles = otherFilesOfTheNamespace(file)
        return unusedHere.filter { name -> otherFiles.none { name.text in mentionedNamesIn(it) } }
    }

    private fun privateNameDefinedBy(call: PhelList): PhelSymbol? {
        val forms = PhelPsiUtils.activeForms(call)
        if (forms.size < 2) return null

        val keyword = PhelPsiUtils.asSymbol(forms[0])?.text
        if (keyword == null || keyword !in PhelSpecialForms.DEFINITION_FORMS) return null
        if (!PhelDefinitionPrivacy.isPrivate(forms)) return null

        return PhelPsiUtils.asSymbol(forms[1])
    }

    /** Each file of `phel.core` under `core/` opens with `(in-ns phel.core)`, for example. */
    private fun otherFilesOfTheNamespace(file: PhelFile): List<PhelFile> {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return emptyList()

        return PhelNamespaceFiles.filesOf(file.project, namespace).filter { it != file }
    }

    /** Kept, since an edit changes one file of a namespace and not the others. */
    private fun mentionedNamesIn(file: PhelFile): Set<String> =
        cachedPerPsi(file, MENTIONED_NAMES_KEY) { mentionsIn(file).mapTo(HashSet()) { it.text } }

    /** The symbols in [file] that can mean a definition. A type tag does not: `^vector` names a type. */
    private fun mentionsIn(file: PhelFile): Sequence<PhelSymbol> =
        PhelTopLevelForm.allIn(file).asSequence().flatMap(PhelTopLevelForm::symbols).filterNot(PhelTypeTags::isTypeTag)
}
