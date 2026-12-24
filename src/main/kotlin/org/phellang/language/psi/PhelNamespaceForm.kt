package org.phellang.language.psi

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.files.PhelFile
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
        // Resolved once per file: highlighting and reference resolution look up the (ns ...)
        // form repeatedly (per qualified symbol), and each lookup otherwise scans the tree.
        return cachedPerPsi(file, NS_DECLARATION_KEY) {
            Optional.ofNullable(computeNamespaceDeclaration(file))
        }.orElse(null)
    }

    private fun computeNamespaceDeclaration(file: PhelFile): PhelList? =
        PsiTreeUtil.findChildrenOfType(file, PhelList::class.java)
            .firstOrNull { list -> PhelPsiUtils.asSymbol(list.forms.firstOrNull())?.text == NS && isRunByTheFile(list) }

    /** False for a list inside another one, such as a macro's template, and for a quoted or `#_`-discarded one. */
    private fun isRunByTheFile(list: PhelList): Boolean =
        PsiTreeUtil.getParentOfType(list, PhelList::class.java) == null &&
                !isQuoted(list) &&
                !PhelPsiUtils.isDiscardedByFormComment(list)

    /** Quoted itself, or in a quoted vector or map. */
    private fun isQuoted(list: PhelList): Boolean = generateSequence<PsiElement>(list) { it.parent }
        .takeWhile { it !is PsiFile }
        .filterIsInstance<PhelForm>()
        .any { form -> form.readerMacros.any { it.text in QUOTES } }

    fun findRequireForms(nsDeclaration: PhelList): List<PhelList> {
        // Cached on the (cached, per-file) ns element: the validators look these up once per
        // qualified symbol, each otherwise re-walking the ns form's child lists.
        return cachedPerPsi(nsDeclaration, REQUIRE_FORMS_KEY) {
            findNsClauseForms(nsDeclaration, ":require")
        }
    }

    /**
     * Finds `(:use ...)` clauses inside an `(ns ...)` declaration. Phel's `:use`
     * brings PHP classes (not Phel namespaces) into scope under a short name, e.g.
     * `(:use Doctrine.ORM.EntityManager)` enables `EntityManager/create`, `(EntityManager. ...)`, etc.
     */
    fun findUseForms(nsDeclaration: PhelList): List<PhelList> {
        return cachedPerPsi(nsDeclaration, USE_FORMS_KEY) {
            findNsClauseForms(nsDeclaration, ":use")
        }
    }

    /** The `(:refer-clojure ...)` clauses of an `(ns ...)` declaration, which say what of `phel.core` it can name. */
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
        val forms = nsDeclaration.forms
        if (forms.size < 2) return null

        val namespaceSymbol = PhelPsiUtils.asSymbol(forms[1])
        return namespaceSymbol?.text
    }

    fun extractNamespaceFromFile(file: PhelFile): String? {
        val nsDeclaration = findNamespaceDeclaration(file) ?: return null
        return extractNamespaceFromDeclaration(nsDeclaration)
    }

    /**
     * The namespace [file]'s definitions belong to: the name in its `(ns X)`, as written, else the one
     * its `(in-ns X)` joins. That is how one namespace spans several files, as `phel.core` does over
     * the files under `core/`.
     */
    fun fileNamespace(file: PhelFile): String? =
        extractNamespaceFromFile(file) ?: declaredNamespace(file)

    /**
     * The namespace [file] belongs to, normalized to dots: the name in its first top-level `(ns X)` or
     * `(in-ns X)`, else null.
     *
     * `in-ns` is how one namespace spans several files (`phel.core` opens each bucket file under `core/` with
     * `(in-ns phel.core)`), so such a file joins the namespace it names.
     */
    fun declaredNamespace(file: PhelFile): String? =
        cachedPerPsi(file, DECLARED_NAMESPACE_KEY) { Optional.ofNullable(computeDeclaredNamespace(file)) }.orElse(null)

    /**
     * The name in the first top-level `(ns X)` or `(in-ns X)` that is neither quoted nor `#_`-discarded, as
     * the compiler reads it: a `(ns ~n)` in a macro template or a discarded `#_(ns old)` is not this file's.
     */
    private fun computeDeclaredNamespace(file: PhelFile): String? {
        val declared = PhelPsiUtils.activeForms(file)
            .filterIsInstance<PhelList>()
            .filterNot(::isQuoted)
            .firstNotNullOfOrNull(::namespaceDeclaredBy)
            ?: return null

        return PhelNamespaceNames.normalizeNamespace(declared)
    }

    /**
     * `X` for `(ns X ...)`, `(in-ns X)` or `(in-ns "X")`, else null. A name that is a list, vector,
     * map or keyword is no name: `(ns (:require a.b))`, typed before the name, declares nothing.
     */
    private fun namespaceDeclaredBy(list: PhelList): String? {
        val forms = PhelPsiUtils.activeForms(list)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text
        if (head != NS && head != IN_NS) return null

        val nameForm = forms.getOrNull(1) ?: return null
        if (head == IN_NS) stringLiteralOf(nameForm)?.let { return it }
        if (nameForm is PhelList || nameForm is PhelVec || nameForm is PhelMap || nameForm is PhelKeyword) return null

        return PhelPsiUtils.asSymbol(nameForm)?.text
    }

    /** The contents of a double-quoted string literal, otherwise null. */
    private fun stringLiteralOf(form: PhelForm): String? {
        val text = (form as? PhelLiteral)?.text ?: return null
        if (text.length < 2 || !text.startsWith("\"") || !text.endsWith("\"")) return null

        return text.substring(1, text.length - 1)
    }
}
