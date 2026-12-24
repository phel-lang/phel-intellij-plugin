package org.phellang.language.psi

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SyntaxTraverser
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelFormReader
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi
import java.util.Optional

/** The `(ns ...)` form of one file, read from that file alone, never from another file of its namespace. */
object PhelNamespaceForm {
    private val NS_DECLARATION_KEY: Key<CachedValue<Optional<PhelList>>> = Key.create("phel.namespace.declaration")
    private val REQUIRE_FORMS_KEY: Key<CachedValue<List<PhelList>>> = Key.create("phel.namespace.requireForms")
    private val USE_FORMS_KEY: Key<CachedValue<List<PhelList>>> = Key.create("phel.namespace.useForms")
    private val DECLARED_NAMESPACE_KEY: Key<CachedValue<Optional<String>>> = Key.create("phel.declaredNamespace")

    private const val NS = "ns"
    private const val IN_NS = "in-ns"
    private val QUOTES = setOf("'", "`")

    fun findNamespaceDeclaration(file: PhelFile): PhelList? {
        return cachedPerPsi(file, NS_DECLARATION_KEY) {
            Optional.ofNullable(computeNamespaceDeclaration(file))
        }.orElse(null)
    }

    /** A list inside another one is none: it belongs to a macro's template, for example. */
    private fun computeNamespaceDeclaration(file: PhelFile): PhelList? =
        SyntaxTraverser.psiTraverser(file).expand { it !is PhelList }
            .filter(PhelList::class.java)
            .firstOrNull(::declaresNamespace)

    /** False for a quoted or `#_`-discarded list. */
    private fun declaresNamespace(list: PhelList): Boolean =
        PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(list).firstOrNull())?.text == NS &&
                !isQuoted(list) &&
                !PhelPsiUtils.isDiscardedByFormComment(list)

    /** Quoted itself, or in a quoted vector or map. */
    private fun isQuoted(list: PhelList): Boolean = generateSequence<PsiElement>(list) { it.parent }
        .takeWhile { it !is PsiFile }
        .filterIsInstance<PhelForm>()
        .any { form -> form.readerMacros.any { it.text in QUOTES } }

    fun findRequireForms(nsDeclaration: PhelList): List<PhelList> {
        return cachedPerPsi(nsDeclaration, REQUIRE_FORMS_KEY) {
            findNsClauseForms(nsDeclaration, ":require")
        }
    }

    /** The `(:use ...)` clauses, which import PHP classes: `(:use Doctrine.ORM.EntityManager)`. */
    fun findUseForms(nsDeclaration: PhelList): List<PhelList> {
        return cachedPerPsi(nsDeclaration, USE_FORMS_KEY) {
            findNsClauseForms(nsDeclaration, ":use")
        }
    }

    /** The `(:refer-clojure ...)` clauses, which say what of `phel.core` the file can name. */
    fun findReferClojureForms(nsDeclaration: PhelList): List<PhelList> = findNsClauseForms(nsDeclaration, ":refer-clojure")

    private fun findNsClauseForms(nsDeclaration: PhelList, clauseKeyword: String): List<PhelList> {
        // A `#_`-discarded clause is no clause.
        return PsiTreeUtil.findChildrenOfType(nsDeclaration, PhelList::class.java).filter { list ->
            if (PhelPsiUtils.isDiscardedByFormComment(list)) return@filter false

            val forms = list.forms
            if (forms.isEmpty()) return@filter false

            PhelPsiUtils.asKeyword(forms[0])?.text == clauseKeyword
        }
    }

    fun extractNamespaceFromDeclaration(nsDeclaration: PhelList): String? {
        return PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(nsDeclaration).getOrNull(1))?.text
    }

    fun extractNamespaceFromFile(file: PhelFile): String? {
        val nsDeclaration = findNamespaceDeclaration(file) ?: return null
        return extractNamespaceFromDeclaration(nsDeclaration)
    }

    /** The namespace of [file] as its `(ns X)` spells it, else as [declaredNamespace] does. */
    fun fileNamespace(file: PhelFile): String? =
        extractNamespaceFromFile(file) ?: declaredNamespace(file)

    /**
     * The namespace of [file], with dots, or null: the name in its first top-level `(ns X)` or `(in-ns X)`.
     *
     * Several files can share one: each file of `phel.core` under `core/` opens with `(in-ns phel.core)`.
     */
    fun declaredNamespace(file: PhelFile): String? =
        cachedPerPsi(file, DECLARED_NAMESPACE_KEY) { Optional.ofNullable(computeDeclaredNamespace(file)) }.orElse(null)

    /** The compiler runs no quoted or `#_`-discarded form, so the `(ns ~n)` of a macro template declares nothing. */
    private fun computeDeclaredNamespace(file: PhelFile): String? {
        val declared = PhelPsiUtils.activeForms(file)
            .filterIsInstance<PhelList>()
            .filterNot(::isQuoted)
            .firstNotNullOfOrNull(::namespaceDeclaredBy)
            ?: return null

        return PhelNamespaceNames.normalizeNamespace(declared)
    }

    /**
     * `X` for `(ns X ...)`, `(in-ns X)` and `(in-ns "X")`, else null.
     * `(ns (:require a.b))`, as it is while the name is not typed yet, declares nothing.
     */
    private fun namespaceDeclaredBy(list: PhelList): String? {
        val forms = PhelPsiUtils.activeForms(list)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text
        if (head != NS && head != IN_NS) return null

        val nameForm = forms.getOrNull(1) ?: return null
        if (head == IN_NS) PhelFormReader.stringLiteralOf(nameForm)?.let { return it }
        if (nameForm is PhelList || nameForm is PhelVec || nameForm is PhelMap || nameForm is PhelKeyword) return null

        return PhelPsiUtils.asSymbol(nameForm)?.text
    }
}
