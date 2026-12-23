package org.phellang.inspection.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelAccess
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.PhelLiteralSyntax
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelSet
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelNamespacedMap
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The keys a map or set literal repeats. Phel compares them as written: a constant, a symbol, or a vector, map or set
 * of those. A key that holds a call may differ at runtime, so it is no duplicate of anything.
 */
internal object PhelDuplicateKeyFinder {

    fun duplicateKeys(map: PhelMap): List<PhelForm> {
        val forms = PhelPsiUtils.activeForms(map)
        if (forms.any(PhelReadForms::mayStandForSeveralForms)) return emptyList()

        return repeated(forms.filterIndexed { index, _ -> index % 2 == 0 }) { constantOf(it, PhelNamespacedMap.namespaceOf(map)) }
    }

    fun duplicateElements(set: PhelSet): List<PhelForm> = repeated(PhelPsiUtils.activeForms(set))

    /** Those of [forms] that repeat an earlier one. */
    fun repeated(forms: List<PhelForm>): List<PhelForm> = repeated(forms, ::constantOf)

    private fun repeated(forms: List<PhelForm>, constant: (PhelForm) -> String?): List<PhelForm> {
        val seen = HashSet<String>()
        return forms.filter { form -> constant(form)?.let { !seen.add(it) } == true }
    }

    private fun constantOf(form: PhelForm): String? = constantOf(form, mapNamespace = null)

    /** A text two forms share only when Phel takes them for the same key, or null for a form it does not compare. */
    private fun constantOf(form: PhelForm, mapNamespace: String?): String? {
        if (form.readerMacros.isNotEmpty() || form.metas.isNotEmpty()) return null

        return when (val node = PhelFormWalker.unwrapped(form).let { it.children.singleOrNull() as? PhelSet ?: it }) {
            is PhelSet -> constantsOf(node)?.sorted()?.joinToString(" ", "#{", "}")
            is PhelVec -> constantsOf(node)?.joinToString(" ", "[", "]")
            is PhelMap -> entriesOf(node)?.sorted()?.joinToString(" ", "{", "}")
            is PhelKeyword -> PhelNamespacedMap.qualified(node.text, mapNamespace)
            is PhelLiteral -> literalConstant(node.text)
            is PhelSymbol, is PhelAccess -> "symbol " + PhelNamespacedMap.qualified(node.text, mapNamespace)
            else -> null
        }
    }

    private fun entriesOf(map: PhelMap): List<String>? {
        val namespace = PhelNamespacedMap.namespaceOf(map)

        return PhelPsiUtils.activeForms(map).chunked(2).map { entry ->
            val key = constantOf(entry.first(), namespace) ?: return null
            val value = constantOf(entry.last()) ?: return null
            "$key $value"
        }
    }

    private fun constantsOf(collection: PsiElement): List<String>? =
        PhelPsiUtils.activeForms(collection).map { constantOf(it) ?: return null }

    private fun literalConstant(text: String): String? = when {
        text.startsWith("##") || text.startsWith("#") -> null
        text.startsWith("\\") -> if (text.length == 2) "\"${text[1]}\"" else text
        else -> PhelLiteralSyntax.integerValue(text)?.toString() ?: text
    }
}
