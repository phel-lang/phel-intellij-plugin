package org.phellang.language.psi.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** The names of the functions a file defines at its top level. */
internal object PhelLocalFunctionIndex {

    private val LOCAL_FUNCTION_NAMES_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.localFunctionNames")

    fun namesLocalFunction(symbol: PhelSymbol): Boolean =
        (symbol.containingFile as? PhelFile)?.let { symbol.text in namesDefinedIn(it) } == true

    /** Cached, because highlighting asks once per symbol. */
    private fun namesDefinedIn(file: PhelFile): Set<String> =
        cachedPerPsi(file, LOCAL_FUNCTION_NAMES_KEY) { computeNames(file) }

    private fun computeNames(file: PhelFile): Set<String> = PhelPsiUtils.activeForms(file)
        .filterIsInstance<PhelList>()
        .filter { PhelFormWalker.headText(it) in PhelSpecialForms.FUNCTION_DEFINING }
        .mapNotNull { PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(it).getOrNull(1))?.text }
        .toSet()
}
