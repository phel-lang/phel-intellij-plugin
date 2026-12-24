package org.phellang.language.psi.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** The names of functions a file defines, used to paint a call to one of them as a local reference. */
internal object PhelLocalFunctionIndex {

    private val LOCAL_FUNCTION_NAMES_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.localFunctionNames")

    /** True when [symbol] has the name of a function its file defines. */
    fun namesLocalFunction(symbol: PhelSymbol): Boolean =
        (symbol.containingFile as? PhelFile)?.let { symbol.text in namesDefinedIn(it) } == true

    /**
     * Top-level `fn`/`defn`-family names in [file].
     *
     * Cached: highlighting probes this once per regular symbol, and re-walking every top-level form
     * each time would make the scan quadratic in the size of the file.
     */
    private fun namesDefinedIn(file: PhelFile): Set<String> =
        cachedPerPsi(file, LOCAL_FUNCTION_NAMES_KEY) { computeNames(file) }

    private fun computeNames(file: PhelFile): Set<String> = file.children
        .filterIsInstance<PhelList>()
        .filter { PhelFormWalker.headText(it) in PhelSpecialForms.FUNCTION_DEFINING }
        .mapNotNull { PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(it).getOrNull(1))?.text }
        .toSet()
}
