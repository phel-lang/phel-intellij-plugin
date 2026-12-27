package org.phellang.inspection.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValue
import org.phellang.indexing.PhelProjectSymbols
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSpecialForms
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelStandardLibraryNamespaces.CORE_NAMESPACE
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi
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

    private const val CATCH = "catch"

    /** The names in these are declared there, or need not exist. */
    private val OPAQUE_HEADS = setOf("ns", "comment", "definterface", "definterface*", "defprotocol")

    /** They read like the forms of core, but a file has to refer them. Nothing in Phel is called `import`. */
    private val OUTSIDE_OF_CORE = setOf("deftest", "is", "are", "testing", "deftrace", "defbench", "defspec", "import")

    private val MACROS_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.macrosOfFile")

    private val PHP_CLASS_NAME = Regex("[A-Za-z_]\\w*")

    /** `clojure.lang.Keyword` names the PHP class that stands for the Clojure one. */
    private const val CLOJURE_CLASSES = "clojure.lang."

    /** The name [symbol] fails to resolve, or null when it resolves or is not a reference at all. */
    fun unresolvedName(symbol: PhelSymbol): String? {
        val text = PhelPsiUtils.textWithoutDot(symbol)
        val file = symbol.containingFile as? PhelFile ?: return null

        // Each check can only clear the name, so their order decides the cost. Few names get past the first two, and
        // the last two are the slowest.
        val isCleared = !mayBeAReference(text) ||
                isKnownName(text, file) ||
                namesAPhpClass(symbol, text) ||
                isDeclaredHere(symbol) ||
                PhelSymbolAnalyzer.isLocalBindingOrReference(symbol) ||
                isBeyondStaticAnalysis(symbol, file) ||
                isDefinedElsewhere(symbol, text, file) ||
                !PhelReadForms.isRead(symbol)

        return text.takeUnless { isCleared }
    }

    /** False for interop, and for qualified names, which the annotator checks. */
    private fun mayBeAReference(text: String): Boolean {
        if (text in ALWAYS_IGNORED) return false
        // `%` and `%1` are the arguments of a `#(...)`, and `$` the return value in the `:post` condition of a `fn`.
        if (text.startsWith("%") || text == "$") return false
        if (text.contains("/") || text.contains("\\")) return false
        if (text.startsWith(".") || text.startsWith(CLOJURE_CLASSES)) return false

        return !PhelInteropShorthands.isInteropClassName(text)
    }

    /**
     * The class in `(stdClass.)` and `(new stdClass)`. When nothing defines the name, the compiler takes it for a class
     * of PHP (`PhpNewSymbol::looksLikeRootPhpClassName`).
     */
    private fun namesAPhpClass(symbol: PhelSymbol, name: String): Boolean {
        val form = PhelPsiUtils.formOf(symbol)
        val forms = (form.parent as? PhelList)?.let(PhelPsiUtils::activeForms).orEmpty()
        val isMade = name != symbol.text || forms.getOrNull(1) === form && forms.first().textMatches("new")

        return isMade && PHP_CLASS_NAME.matches(name)
    }

    /** Whether the standard library, a clause of the `ns` form or the project has something called [name]. */
    private fun isKnownName(name: String, file: PhelFile): Boolean {
        // Not all of these are in the registry, and none resolves to a definition.
        val isSpecial = name in PhelSpecialForms.VARIADIC_HEADS || name in PhelSpecialForms.NAME_DECLARING
        if (isSpecial && name !in OUTSIDE_OF_CORE) return true

        if (PhelFunctionRegistry.getFunction(name) != null && !isHiddenCoreName(name, file)) return true
        if (PhelNamespaceUtils.isReferredSymbol(file, name)) return true

        val usedClasses = PhelNamespaceUtils.extractUsedClasses(file)
        if (name in usedClasses || PhelInteropShorthands.isInteropShorthand(name, usedClasses)) return true

        return PhelProjectSymbols.of(file.project).findByName(name).isNotEmpty()
    }

    private fun isHiddenCoreName(name: String, file: PhelFile): Boolean =
        PhelNamespaceUtils.coreNameFilter(file).hides(name)

    private fun isDeclaredHere(symbol: PhelSymbol): Boolean {
        // PhelRemovedShortFnInspection reports a removed `|(...)`, with its `$1` and `$&`.
        if (PhelPipeShortFn.isMarker(symbol) || PhelPipeShortFn.isPlaceholder(symbol)) return true

        return PhelSymbolAnalyzer.isDefinition(symbol) || PhelParameterAnalyzer.isMethodName(symbol)
    }

    /**
     * Where a name need not exist, or where the plugin cannot know whether it does: a quoted form is data, and some
     * calls give a name a meaning of their own.
     */
    private fun isBeyondStaticAnalysis(symbol: PhelSymbol, file: PhelFile): Boolean {
        if (PhelTypeTags.isTypeTag(symbol)) return true
        if (isInsideQuotedForm(symbol) || PhelFormWalker.isQuotedData(symbol)) return true
        if (PhelAssertionForms.isNameOfOne(symbol)) return true
        val ownMacros = macrosDefinedIn(file)

        return PhelFormWalker.enclosingCalls(symbol).any { call ->
            val head = PhelFormWalker.headSymbol(call) ?: return@any false
            val name = head.text

            givesNamesAMeaning(name) ||
                    name == CATCH && isCatchBinding(symbol, call) ||
                    name in ownMacros || isMacroOfTheProject(head, file)
        }
    }

    /**
     * An argument of a `php/` call may be a PHP constant, and the `getName` of the removed `(php/-> obj (getName))` is
     * a method.
     */
    private fun givesNamesAMeaning(head: String): Boolean =
        head in OPAQUE_HEADS ||
                PhelInteropShorthands.isPhpQualified(head) ||
                head.substringAfterLast('/') == PATTERN_MATCH

    /** `(catch \Exception e (println e))`: the class, and `e` in the clause and its body. */
    private fun isCatchBinding(symbol: PhelSymbol, clause: PsiElement): Boolean {
        val forms = PhelPsiUtils.activeForms(clause)

        return forms.take(3).any { PsiTreeUtil.isAncestor(it, symbol, false) } ||
                PhelPsiUtils.asSymbol(forms.getOrNull(2))?.text == symbol.text
    }

    fun isCalled(symbol: PhelSymbol): Boolean {
        val list = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false
        val head = PhelPsiUtils.activeForms(list).firstOrNull() ?: return false

        return PsiTreeUtil.isAncestor(head, symbol, false)
    }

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

    /** A macro may bind names that the source does not show. */
    private fun isMacroOfTheProject(head: PhelSymbol, file: PhelFile): Boolean {
        val symbols = PhelProjectSymbols.of(file.project)
        val qualifier = PhelPsiUtils.getQualifier(head) ?: return symbols.findByName(head.text).any { it.type == SymbolType.MACRO }

        return symbols.findQualified(file, qualifier, PhelPsiUtils.getName(head))?.type == SymbolType.MACRO
    }

    /** Read from the file itself: the index holds no private macro, and no file outside the project. */
    private fun macrosDefinedIn(file: PhelFile): Set<String> = cachedPerPsi(file, MACROS_KEY) {
        PhelFormWalker.topLevelCalls(file)
            .filter { PhelFormWalker.headText(it) in SymbolType.MACRO.keywords }
            .mapNotNullTo(HashSet()) { PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(it).getOrNull(1))?.text }
    }

    /** Finds what the index skips, private definitions, and vendor definitions the registry does not list. */
    private fun isDefinedElsewhere(symbol: PhelSymbol, name: String, file: PhelFile): Boolean {
        val definition = symbol.reference?.resolve() ?: return false

        return !isHiddenCoreName(name, file) || !isInCore(definition)
    }

    private fun isInCore(definition: PsiElement): Boolean {
        val namespace = (definition.containingFile as? PhelFile)?.let(PhelNamespaceForm::fileNamespace) ?: return false

        return PhelNamespaceNames.normalizeNamespace(namespace) == CORE_NAMESPACE
    }

    private val QUOTE_CHARS = setOf('\'', '`')
}
