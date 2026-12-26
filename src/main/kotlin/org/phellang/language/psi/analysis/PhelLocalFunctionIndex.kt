package org.phellang.language.psi.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** The names of the functions a file defines at its top level. */
internal object PhelLocalFunctionIndex {

    private val LOCAL_FUNCTION_NAMES_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.localFunctionNames")

    /** Only the function itself knows the name of a `(fn name [x] ...)`. */
    private val DEFINING = PhelSpecialForms.FUNCTION_DEFINING - "fn"

    fun namesLocalFunction(symbol: PhelSymbol): Boolean =
        (symbol.containingFile as? PhelFile)?.let { PhelPsiUtils.textWithoutDot(symbol) in namesDefinedIn(it) } == true

    /** Cached, because highlighting asks once per symbol. */
    private fun namesDefinedIn(file: PhelFile): Set<String> =
        cachedPerPsi(file, LOCAL_FUNCTION_NAMES_KEY) { computeNames(file) }

    private fun computeNames(file: PhelFile): Set<String> = PhelFormWalker.topLevelCalls(file)
        .filter { PhelFormWalker.headText(it) in DEFINING }
        .mapNotNull { PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(it).getOrNull(1))?.text }
        .toSet()
}
