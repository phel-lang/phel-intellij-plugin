package org.phellang.inspection.analysis

import com.intellij.psi.PsiElement
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSpecialForms
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelFunctionRegistry
import org.phellang.registry.SymbolType
import org.phellang.language.psi.analysis.PhelPipeShortFn

/**
 * Decides whether a bare symbol names something that exists.
 *
 * Phel's own analyzer resolves a symbol against locals, then the current namespace's globals, then
 * `use` aliases, then `phel.core`, and throws `PHEL001 Cannot resolve symbol` on a miss. This mirrors
 * that order, so what the inspection reports is what the compiler will reject.
 *
 * The bias throughout is to under-report. A missed warning costs the user nothing; a false one on
 * working code costs them trust in every other warning the plugin raises. Every case this cannot
 * decide is therefore skipped rather than guessed at — see [isBeyondStaticAnalysis].
 */
internal object PhelUnresolvedSymbolFinder {

    /**
     * The rest marker, the discard name, the two implicit parameters the compiler injects into
     * every `defmacro` body, and the two names it replaces with where the source file is.
     */
    private val ALWAYS_IGNORED = setOf("&", "_", "&form", "&env", "__DIR__", "__FILE__")

    /** The patterns of a `match` bind names, and what is a pattern depends on the values matched. */
    private const val PATTERN_MATCH = "match"

    /** `clojure.lang.Keyword` names the PHP class that stands for the Clojure one. */
    private const val CLOJURE_CLASSES = "clojure.lang."

    /** The name [symbol] fails to resolve, or null when it resolves or is not a reference at all. */
    fun unresolvedName(symbol: PhelSymbol): String? {
        val text = symbol.text?.takeIf { it.isNotBlank() } ?: return null
        if (!isReferencePosition(symbol, text)) return null
        if (isBeyondStaticAnalysis(symbol)) return null
        if (resolves(symbol, text)) return null

        // Last, as it walks the whole path to the file for a name that hardly ever needs it.
        return text.takeIf { PhelReadForms.isRead(symbol) }
    }

    /**
     * A bare symbol being *read*. Declarations, qualified names and interop are all somebody else's
     * question: a qualified `ns/name` is already checked by the annotator's reference validator.
     */
    private fun isReferencePosition(symbol: PhelSymbol, text: String): Boolean {
        if (text in ALWAYS_IGNORED) return false
        // `%`, `%1`, `%2` are the short-fn anaphors. Bare `$` is the return value inside an `fn`
        // `:post` condition — the one meaning of `$` Phel v0.50.0 kept when it removed the `|(...)`
        // short fn, whose parameters were `$` and `$1`. A `$`-prefixed *name* is now an ordinary
        // symbol and is checked like any other.
        if (text.startsWith("%") || text == "$") return false
        // A removed `|(...)` reads as a `|` symbol and `$1`, `$&` placeholders. The removed-short-fn
        // inspection reports it, with a fix; "Cannot resolve symbol '|'" would only hide the reason.
        if (PhelPipeShortFn.isMarker(symbol) || PhelPipeShortFn.isPlaceholder(symbol)) return false
        if (text.contains("/") || text.contains("\\")) return false
        if (text.startsWith(".") || text.startsWith(CLOJURE_CLASSES) || PhelInteropShorthands.isInteropClassName(text)) return false

        // The name a definition or binding introduces is not a reference to anything.
        return !PhelSymbolAnalyzer.isDefinition(symbol) && !isMethodName(symbol)
    }

    /** The `getIterator` of `(reify \IteratorAggregate (getIterator [this] ...))` names a method of the interface. */
    private fun isMethodName(symbol: PhelSymbol): Boolean {
        val function = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false

        return PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(function).firstOrNull()) === symbol && PhelParameterAnalyzer.isNamedFunction(function)
    }

    /**
     * Positions where a name need not exist, or where the plugin cannot know whether it does.
     *
     * Quoted forms are data — `'foo` never resolves `foo`. A user macro is the harder case: its
     * expansion may bind names that appear nowhere in the source, so anything inside a call to one
     * is unknowable without expanding it, which the plugin cannot do. Phel's own linter makes the
     * same trade, suppressing alias-qualified symbols it cannot evaluate.
     *
     * The rest were found by running this over `phel-lang/src/phel` and grouping what it reported by
     * the shape each symbol sat in. Every one is a position holding something that is not a Phel
     * name at all, or a binding form whose exact shape the plugin does not model.
     */
    private fun isBeyondStaticAnalysis(symbol: PhelSymbol): Boolean =
        PhelTypeTags.isTypeTag(symbol) ||
                isInsideQuotedForm(symbol) ||
                PhelFormWalker.isQuotedData(symbol) ||
                isInsideMacroCall(symbol) ||
                isInsidePhpInterop(symbol) ||
                isInsideNsForm(symbol) ||
                isInsideATypeDeclaration(symbol) ||
                isCatchBinding(symbol) ||
                enclosingHeads(symbol).any { it.substringAfterLast('/') == PATTERN_MATCH || it == "comment" }

    /**
     * The arguments of a `php/` call may be PHP constants, and `(php/-> obj (getName))`, which Phel removed and
     * another inspection reports, names a method. Neither is resolvable as a Phel name.
     */
    private fun isInsidePhpInterop(symbol: PhelSymbol): Boolean =
        enclosingHeads(symbol).any(PhelInteropShorthands::isPhpQualified)

    /** The `ns` form is import syntax: namespace names and `:refer` lists, not expressions. */
    private fun isInsideNsForm(symbol: PhelSymbol): Boolean =
        enclosingHeads(symbol).any { it == "ns" }

    /**
     * Anywhere inside a type declaration: its field vector, and the protocol method implementations
     * that follow it — `(defstruct R [routes] Router (match-by-path [this path] ...))`. The field
     * names, the method names and their `this` receiver are all declarations.
     */
    private fun isInsideATypeDeclaration(symbol: PhelSymbol): Boolean =
        enclosingHeads(symbol).any { it in PhelSpecialForms.TYPE_DECLARING }

    /**
     * `(catch \Exception e (println e))` — the class and the binding are declarations, and `e` is in
     * scope for the whole body, so the name has to be recognised there too rather than only in the
     * slot that introduces it.
     */
    private fun isCatchBinding(symbol: PhelSymbol): Boolean {
        val name = symbol.text ?: return false

        return PhelFormWalker.enclosingCalls(symbol)
            .filter { PhelFormWalker.headText(it) == "catch" }
            .any { clause ->
                val forms = PhelPsiUtils.activeForms(clause)

                forms.take(3).any { PsiTreeUtil.isAncestor(it, symbol, false) } ||
                        PhelPsiUtils.asSymbol(forms.getOrNull(2))?.text == name
            }
    }

    /**
     * True when [symbol] is what its enclosing form calls.
     *
     * Only there is the name unambiguously a function: in an argument slot it could just as well be
     * a `def`, and guessing wrong would generate the wrong kind of definition.
     */
    fun isCalled(symbol: PhelSymbol): Boolean {
        val list = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false
        val head = PhelPsiUtils.activeForms(list).firstOrNull() ?: return false

        return PsiTreeUtil.isAncestor(head, symbol, false)
    }

    /** The heads of every list enclosing [symbol], innermost first. */
    private fun enclosingHeads(symbol: PhelSymbol): Sequence<String> =
        PhelFormWalker.enclosingCalls(symbol).mapNotNull { PhelFormWalker.headText(it) }

    /**
     * A reader macro is a *prefix* of the form it applies to, not an ancestor of it: the grammar
     * attaches it via `form ::= form_prefix* ...`, so `'foo` is a form carrying a `'` reader macro
     * whose sibling is the symbol. Walking parents alone never sees it — every enclosing form has to
     * be asked for its own prefixes.
     */
    private fun isInsideQuotedForm(symbol: PhelSymbol): Boolean {
        var current: PsiElement? = symbol

        while (current != null && current !is PhelFile) {
            val quoted = (current as? PhelForm)
                ?.readerMacros
                ?.any { it.text.firstOrNull() in QUOTE_CHARS } == true
            if (quoted) return true

            current = current.parent
        }

        return false
    }

    private fun isInsideMacroCall(symbol: PhelSymbol): Boolean {
        var current: PsiElement? = symbol.parent

        while (current != null && current !is PhelFile) {
            val head = (current as? PhelList)?.let { PhelPsiUtils.asSymbol(it.forms.firstOrNull())?.text }
            if (head != null && namesAMacro(symbol, head)) return true

            current = current.parent
        }

        return false
    }

    /**
     * The edited file is checked directly rather than through the index. A macro the user is writing
     * right now is the case most likely to produce a false report, and it is exactly the case the
     * index has not caught up with — it refreshes off VFS events, asynchronously.
     */
    private fun namesAMacro(symbol: PhelSymbol, head: String): Boolean {
        if (definesMacroInFile(symbol.containingFile as? PhelFile, head)) return true

        return PhelProjectSymbolIndex.getInstance(symbol.project)
            .findByName(head)
            .any { it.type == SymbolType.MACRO }
    }

    private fun definesMacroInFile(file: PhelFile?, head: String): Boolean {
        if (file == null) return false

        return file.children.filterIsInstance<PhelList>().any { list ->
            val forms = PhelPsiUtils.activeForms(list)

            forms.size >= 2 &&
                    PhelPsiUtils.asSymbol(forms[0])?.text in SymbolType.MACRO.keywords &&
                    PhelPsiUtils.asSymbol(forms[1])?.text == head
        }
    }

    /**
     * Phel's resolution order: locals, current-namespace globals, `use` aliases, then `phel.core`.
     *
     * Each check only answers yes, so their order decides the cost, not the result. The reference
     * resolve goes last: it scans every project file and walks the whole of `phel.core`, ~24 ms a
     * symbol on a realistic project, and asking it first made one file of stdlib calls take ~11 s to
     * highlight, again after every edit.
     */
    private fun resolves(symbol: PhelSymbol, text: String): Boolean {
        if (PhelSymbolAnalyzer.isLocalBindingOrReference(symbol)) return true

        // Language keywords are not always registry entries, and never resolve to a definition.
        if (text in PhelSpecialForms.VARIADIC_HEADS || text in PhelSpecialForms.NAME_DECLARING) return true

        val file = symbol.containingFile as? PhelFile ?: return true
        val isHiddenCoreName = PhelNamespaceUtils.coreNameFilter(file).hides(text)

        // phel.core and the rest of the bundled standard library.
        if (!isHiddenCoreName && PhelFunctionRegistry.getFunction(text) != null) return true

        if (PhelNamespaceUtils.isReferredSymbol(file, text)) return true
        val usedClasses = PhelNamespaceUtils.extractUsedClasses(file)
        if (text in usedClasses || PhelInteropShorthands.isInteropShorthand(text, usedClasses)) return true

        if (PhelProjectSymbolIndex.getInstance(symbol.project).findByName(text).isNotEmpty()) return true

        // What none of the above sees: private definitions, which the index skips (a same-file
        // `(def- x ...)`), and vendor definitions the registry does not list.
        val definition = symbol.reference?.resolve() ?: return false
        return !isHiddenCoreName || !isInCore(definition)
    }

    private fun isInCore(definition: PsiElement): Boolean {
        val namespace = (definition.containingFile as? PhelFile)?.let(PhelNamespaceForm::fileNamespace) ?: return false

        return PhelNamespaceNames.normalizeNamespace(namespace) == "phel.core"
    }

    private val QUOTE_CHARS = setOf('\'', '`')
}
