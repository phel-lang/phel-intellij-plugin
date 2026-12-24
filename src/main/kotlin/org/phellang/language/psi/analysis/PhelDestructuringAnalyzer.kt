package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelAccess
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The names that a binding pattern introduces, read as the compiler's `Deconstructor` classes do. Patterns nest:
 *
 * ```
 * (let [[a b & rest] xs
 *       {n :name {:keys [city]} :address :or {n "?"} :as user} m] ...)
 * (defn f [[x y] {:strs [id]}] ...)
 * ```
 *
 * A map pattern is read pair by pair (`MapBindingDeconstructor::resolveNormalPair`, phel-lang #3115). Only a symbol, a
 * vector or a map can be bound, and that decides which side is the pattern:
 *
 * | Pair          | Left binds | Right binds | Read as                           |
 * |---------------|------------|-------------|-----------------------------------|
 * | `{local :kw}` | yes        | no          | binding-first (Phel 0.51+)        |
 * | `{:kw local}` | no         | yes         | key-first (deprecated in 0.51)    |
 * | `{k v}`       | yes        | yes         | key-first, ambiguous: `k` is read |
 * | `{:a :b}`     | no         | no          | rejected by the compiler          |
 *
 * `:keys`, `:strs` and `:syms` take a vector of symbols or keywords, and `:as` a symbol. `:or` binds nothing: its keys
 * name bindings of the same pattern. A namespace can stand on the directive, `{:user/keys [id]}` or `{::keys [id]}`, or
 * on the entry, `{:keys [user/id]}`. The local is `id` either way.
 */
internal object PhelDestructuringAnalyzer {

    enum class PairOrder { BINDING_FIRST, KEY_FIRST, AMBIGUOUS, UNBINDABLE }

    /** One pair of a map pattern that is no directive such as `:keys`. */
    data class MapPair(val left: PhelForm, val right: PhelForm, val order: PairOrder)

    private val DIRECTIVES_TAKING_SYMBOLS = setOf("keys", "strs", "syms")
    private const val AS_DIRECTIVE = "as"
    private const val OR_DIRECTIVE = "or"
    private const val REST_MARKER = "&"

    /** Every symbol [pattern] binds, nested patterns included, in source order. */
    fun boundSymbols(pattern: PsiElement): List<PhelSymbol> = binders(pattern).filterIsInstance<PhelSymbol>()

    private fun boundNames(pattern: PsiElement): List<String> = binders(pattern).map(::nameBoundBy)

    /** The local that [binder], one of [binders], introduces: `id` for the keyword of `{:keys [:user/id]}`. */
    fun nameBoundBy(binder: PsiElement): String =
        if (binder is PhelSymbol) localNameOf(binder) else binder.text.trimStart(':').substringAfterLast('/')

    /** The symbols, and in a `:keys` vector the keywords, that name what [pattern] binds. */
    fun binders(pattern: PsiElement): List<PsiElement> = ArrayList<PsiElement>().also { collect(pattern, it) }

    /** The local that a bound [symbol] introduces: `id` for the `user/id` of `{:keys [user/id]}`. */
    fun localNameOf(symbol: PhelSymbol): String = PhelPsiUtils.getName(symbol)

    fun letBoundSymbols(bindingVector: PhelVec): List<PhelSymbol> =
        letPatterns(bindingVector).flatMap(::boundSymbols)

    fun letBoundNames(bindingVector: PhelVec): List<String> = letPatterns(bindingVector).flatMap(::boundNames)

    fun parameterNames(parameterVector: PhelVec): List<String> = parameterPatterns(parameterVector).flatMap(::boundNames)

    fun parameterSymbols(parameterVector: PhelVec): List<PhelSymbol> =
        parameterPatterns(parameterVector).flatMap(::boundSymbols)

    fun letPatterns(bindingVector: PhelVec): List<PhelForm> =
        PhelBindingVector.entriesOf(bindingVector).filter { it.isPattern }.map { it.form }

    fun parameterPatterns(parameterVector: PhelVec): List<PhelForm> =
        PhelPsiUtils.activeForms(parameterVector).filterNot { isRestMarker(it) }

    /** Every map pattern within [pattern], itself included, outermost first. */
    fun mapPatterns(pattern: PsiElement): List<PhelMap> {
        val result = ArrayList<PhelMap>()
        collectMaps(pattern, result)
        return result
    }

    /** The pairs of a map pattern without the directives. A last key without a value is left out. */
    fun pairsOf(map: PhelMap): List<MapPair> {
        val entries = PhelPsiUtils.activeForms(map)

        return (0 until entries.size - 1 step 2).mapNotNull { i ->
            val left = entries[i]
            val right = entries[i + 1]
            if (directiveOf(left) != null) return@mapNotNull null

            MapPair(left, right, orderOf(left, right))
        }
    }

    /** True for a symbol, a vector or a map (`Deconstructor::createDeconstructorForBinding`). */
    fun isBindingForm(form: PsiElement): Boolean {
        val node = patternNode(form)
        return node is PhelVec || node is PhelMap || symbolOf(node) != null
    }

    private fun collect(pattern: PsiElement, into: MutableList<PsiElement>) {
        if (pattern is PhelForm && PhelFormWalker.isUnquoted(pattern)) return

        when (val node = patternNode(pattern)) {
            is PhelVec -> PhelPsiUtils.activeForms(node)
                .filterNot { isRestMarker(it) }
                .forEach { collect(it, into) }

            is PhelMap -> collectFromMap(node, into)

            else -> symbolOf(node)?.takeUnless { it.text == REST_MARKER }?.let(into::add)
        }
    }

    private fun collectFromMap(map: PhelMap, into: MutableList<PsiElement>) {
        val entries = PhelPsiUtils.activeForms(map)

        for (i in 0 until entries.size - 1 step 2) {
            val left = entries[i]
            val right = entries[i + 1]

            when (directiveOf(left)) {
                in DIRECTIVES_TAKING_SYMBOLS -> namesListedIn(right).forEach(into::add)
                AS_DIRECTIVE -> PhelFormWalker.nameIntroducedBy(right)?.let(into::add)
                OR_DIRECTIVE -> Unit
                else -> when (orderOf(left, right)) {
                    PairOrder.BINDING_FIRST -> collect(left, into)
                    PairOrder.KEY_FIRST, PairOrder.AMBIGUOUS -> collect(right, into)
                    PairOrder.UNBINDABLE -> Unit
                }
            }
        }
    }

    private fun collectMaps(pattern: PsiElement, into: MutableList<PhelMap>) {
        when (val node = patternNode(pattern)) {
            is PhelVec -> PhelPsiUtils.activeForms(node).forEach { collectMaps(it, into) }

            is PhelMap -> {
                into.add(node)
                val entries = PhelPsiUtils.activeForms(node)

                for (i in 0 until entries.size - 1 step 2) {
                    val left = entries[i]
                    val right = entries[i + 1]
                    if (directiveOf(left) != null) continue

                    when (orderOf(left, right)) {
                        PairOrder.BINDING_FIRST -> collectMaps(left, into)
                        PairOrder.KEY_FIRST, PairOrder.AMBIGUOUS -> collectMaps(right, into)
                        PairOrder.UNBINDABLE -> Unit
                    }
                }
            }

            else -> Unit
        }
    }

    private fun orderOf(left: PhelForm, right: PhelForm): PairOrder {
        val leftBinds = isBindingForm(left)
        val rightBinds = isBindingForm(right)

        return when {
            leftBinds && !rightBinds -> PairOrder.BINDING_FIRST
            !leftBinds && rightBinds -> PairOrder.KEY_FIRST
            leftBinds -> PairOrder.AMBIGUOUS
            else -> PairOrder.UNBINDABLE
        }
    }

    /** The directive without colon and namespace, `keys` for `:user/keys`, or null for any other form. */
    private fun directiveOf(form: PhelForm): String? {
        val keyword = patternNode(form) as? PhelKeyword ?: return null
        val name = keyword.text.trimStart(':').substringAfter('/')

        return name.takeIf { it in DIRECTIVES_TAKING_SYMBOLS || it == AS_DIRECTIVE || it == OR_DIRECTIVE }
    }

    private fun namesListedIn(form: PhelForm): List<PsiElement> {
        val vector = patternNode(form) as? PhelVec ?: return emptyList()

        return PhelPsiUtils.activeForms(vector)
            .mapNotNull { PhelFormWalker.nameIntroducedBy(it) ?: PhelPsiUtils.asKeyword(it) }
    }

    private fun isRestMarker(form: PhelForm): Boolean = symbolOf(patternNode(form))?.text == REST_MARKER

    private fun patternNode(form: PsiElement): PsiElement = PhelPsiUtils.unwrapped(form)

    private fun symbolOf(node: PsiElement): PhelSymbol? = when (node) {
        is PhelSymbol -> node
        is PhelAccess -> node.symbol
        else -> null
    }
}
