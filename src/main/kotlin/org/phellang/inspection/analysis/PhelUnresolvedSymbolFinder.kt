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
 * Decides whether a bare symbol names something that exists, as the compiler does (`PHEL001`).
 *
 * What the plugin cannot decide is not reported: a false warning on working code is worse than a missed one.
 */
internal object PhelUnresolvedSymbolFinder {

    /**
     * The rest marker, the discard name, the two parameters the compiler adds to every `defmacro`, and the two names
     * it replaces with where the source file is.
     */
    private val ALWAYS_IGNORED = setOf("&", "_", "&form", "&env", "__DIR__", "__FILE__")

    /** The patterns of a `match` bind names, and what is a pattern depends on the values matched. */
    private const val PATTERN_MATCH = "match"

    /** `clojure.lang.Keyword` names the PHP class that stands for the Clojure one. */
    private const val CLOJURE_CLASSES = "clojure.lang."

    /** The name [symbol] fails to resolve, or null when it resolves or is not a reference at all. */
    fun unresolvedName(symbol: PhelSymbol): String? {
        val text = symbol.text
        if (!isReferencePosition(symbol, text)) return null
        if (isBeyondStaticAnalysis(symbol)) return null
        if (resolves(symbol, text)) return null

        // Last, as it walks the whole path to the file for a name that hardly ever needs it.
        return text.takeIf { PhelReadForms.isRead(symbol) }
    }

    /** False for declarations and interop, and for qualified names, which the annotator checks. */
    private fun isReferencePosition(symbol: PhelSymbol, text: String): Boolean {
        if (text in ALWAYS_IGNORED) return false
        // `%` and `%1` are the arguments of a `#(...)`, and `$` the return value in the `:post` condition of a `fn`.
        if (text.startsWith("%") || text == "$") return false
        // PhelRemovedShortFnInspection reports a removed `|(...)`, with its `$1` and `$&`.
        if (PhelPipeShortFn.isMarker(symbol) || PhelPipeShortFn.isPlaceholder(symbol)) return false
        if (text.contains("/") || text.contains("\\")) return false
        if (text.startsWith(".") || text.startsWith(CLOJURE_CLASSES) || PhelInteropShorthands.isInteropClassName(text)) return false

        return !PhelSymbolAnalyzer.isDefinition(symbol) && !isMethodName(symbol)
    }

    /** The `getIterator` of `(reify \IteratorAggregate (getIterator [this] ...))` names a method of the interface. */
    private fun isMethodName(symbol: PhelSymbol): Boolean {
        val function = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false

        return PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(function).firstOrNull()) === symbol && PhelParameterAnalyzer.isNamedFunction(function)
    }

    /**
     * Where a name need not exist, or where the plugin cannot know whether it does: a quoted form is data, and a
     * macro of the project may bind names the source does not show.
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
     * An argument of a `php/` call may be a PHP constant, and the `getName` of the removed `(php/-> obj (getName))` is
     * a method.
     */
    private fun isInsidePhpInterop(symbol: PhelSymbol): Boolean =
        enclosingHeads(symbol).any(PhelInteropShorthands::isPhpQualified)

    private fun isInsideNsForm(symbol: PhelSymbol): Boolean =
        enclosingHeads(symbol).any { it == "ns" }

    /** `(defstruct R [routes] Router (match-by-path [this path] ...))` declares its fields, methods and parameters. */
    private fun isInsideATypeDeclaration(symbol: PhelSymbol): Boolean =
        enclosingHeads(symbol).any { it in PhelSpecialForms.TYPE_DECLARING }

    /** `(catch \Exception e (println e))`: the class, and `e` in the clause and its body. */
    private fun isCatchBinding(symbol: PhelSymbol): Boolean {
        val name = symbol.text

        return PhelFormWalker.enclosingCalls(symbol)
            .filter { PhelFormWalker.headText(it) == "catch" }
            .any { clause ->
                val forms = PhelPsiUtils.activeForms(clause)

                forms.take(3).any { PsiTreeUtil.isAncestor(it, symbol, false) } ||
                        PhelPsiUtils.asSymbol(forms.getOrNull(2))?.text == name
            }
    }

    fun isCalled(symbol: PhelSymbol): Boolean {
        val list = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false
        val head = PhelPsiUtils.activeForms(list).firstOrNull() ?: return false

        return PsiTreeUtil.isAncestor(head, symbol, false)
    }

    /** The heads of every list enclosing [symbol], innermost first. */
    private fun enclosingHeads(symbol: PhelSymbol): Sequence<String> =
        PhelFormWalker.enclosingCalls(symbol).mapNotNull { PhelFormWalker.headText(it) }

    /** A quote is a prefix of the form it applies to, not a parent, so every enclosing form is asked for its own. */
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

    /** Reads the edited file itself: the index is refreshed later, and could miss a new macro. */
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

    /** Each check can only answer yes, so their order decides the cost: the reference resolve, the slowest, is last. */
    private fun resolves(symbol: PhelSymbol, text: String): Boolean {
        if (PhelSymbolAnalyzer.isLocalBindingOrReference(symbol)) return true

        // Not all of these are in the registry, and none resolves to a definition.
        if (text in PhelSpecialForms.VARIADIC_HEADS || text in PhelSpecialForms.NAME_DECLARING) return true

        val file = symbol.containingFile as? PhelFile ?: return true
        val isHiddenCoreName = PhelNamespaceUtils.coreNameFilter(file).hides(text)

        if (!isHiddenCoreName && PhelFunctionRegistry.getFunction(text) != null) return true

        if (PhelNamespaceUtils.isReferredSymbol(file, text)) return true
        val usedClasses = PhelNamespaceUtils.extractUsedClasses(file)
        if (text in usedClasses || PhelInteropShorthands.isInteropShorthand(text, usedClasses)) return true

        if (PhelProjectSymbolIndex.getInstance(symbol.project).findByName(text).isNotEmpty()) return true

        // Finds what the index skips, private definitions, and vendor definitions the registry does not list.
        val definition = symbol.reference?.resolve() ?: return false
        return !isHiddenCoreName || !isInCore(definition)
    }

    private fun isInCore(definition: PsiElement): Boolean {
        val namespace = (definition.containingFile as? PhelFile)?.let(PhelNamespaceForm::fileNamespace) ?: return false

        return PhelNamespaceNames.normalizeNamespace(namespace) == "phel.core"
    }

    private val QUOTE_CHARS = setOf('\'', '`')
}
