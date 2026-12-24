package org.phellang.language.psi.analysis

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * What the code around a top-level form can see of it: the names it defines, their parameters, and whether they are
 * private. Two equal outlines mean that a change in between, such as one in the body of a function, concerns no other
 * form.
 */
internal object PhelFormOutline {

    private val SEEN_OUTSIDE = PhelSpecialForms.NAME_DECLARING + setOf("in-ns", "register-tag")

    /** What follows the first vector of these is their body. */
    private val WITH_A_BODY = setOf(
        PhelDefinitionKind.FUNCTION, PhelDefinitionKind.MACRO,
        PhelDefinitionKind.STRUCT, PhelDefinitionKind.RECORD, PhelDefinitionKind.TYPE,
    )

    /** The texts that make up the outline of [form]. Empty when it defines nothing. */
    fun of(form: PhelForm): List<String> {
        // `|` makes a function of the form behind it.
        if (PhelPsiUtils.asSymbol(form)?.let(PhelPipeShortFn::isMarker) == true) return listOf(form.text)

        val definitions = PsiTreeUtil.findChildrenOfAnyType(form, false, PhelList::class.java)
            .filter { PhelFormWalker.headText(it)?.substringAfterLast('/') in SEEN_OUTSIDE }

        return when {
            definitions.isEmpty() -> emptyList()
            definitions.singleOrNull() === form -> outlineOf(definitions.single())
            // Whether a definition inside another form counts can depend on anything around it.
            else -> listOf(form.text)
        }
    }

    private fun outlineOf(definition: PhelList): List<String> {
        val forms = PhelPsiUtils.activeForms(definition)
        val seen = when (PhelDefinitionKind.fromKeyword(PhelFormWalker.headText(definition))) {
            // The last form is the value.
            PhelDefinitionKind.VARIABLE -> if (forms.size > 2) forms.dropLast(1) else forms
            PhelDefinitionKind.TEST, PhelDefinitionKind.BENCHMARK -> forms.take(2)
            in WITH_A_BODY -> forms.indexOfFirst { it is PhelVec }.let { if (it > 0) forms.take(it + 1) else forms }
            else -> forms
        }

        return definition.readerMacros.map { it.text } + seen.map(::withoutBody)
    }

    /** `[x]` for the arity `([x] body)`. */
    private fun withoutBody(form: PhelForm): String = (PhelParameterAnalyzer.parametersOfArity(form) ?: form).text
}
