package org.phellang.completion.infrastructure

import com.intellij.codeInsight.completion.CompletionResultSet
import org.phellang.completion.engine.context.PhelCallPosition
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.registry.Namespace
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionRegistry

object PhelRegistryCompletionHelper {
    /**
     * [overrideFor] says how to write the functions of a registry namespace (`string`) when the registry's spelling
     * names another namespace in the file. Null keeps the registry's spelling.
     */
    fun addStandardLibraryFunctions(
        result: CompletionResultSet,
        aliasMap: Map<String, String>,
        position: PhelCallPosition,
        overrideFor: (String) -> PhelStandardLibraryQualifiers.Override?,
    ) {
        val overrides = HashMap<String, PhelStandardLibraryQualifiers.Override?>()
        val cachedOverrideFor = { registryNamespace: String ->
            overrides.getOrPut(registryNamespace) { overrideFor(registryNamespace) }
        }

        Namespace.entries.forEach { namespace ->
            addNamespaceFunctions(result, namespace, aliasMap, position, cachedOverrideFor)
        }
    }

    private fun addNamespaceFunctions(
        result: CompletionResultSet,
        namespace: Namespace,
        aliasMap: Map<String, String>,
        position: PhelCallPosition,
        overrideFor: (String) -> PhelStandardLibraryQualifiers.Override?,
    ) {
        val functions = PhelFunctionRegistry.getFunctions(namespace)
        functions.forEach { function ->
            // `(map if xs)` does not compile.
            if (position == PhelCallPosition.PLAIN_CALL_ARGUMENT && function.isCallOnly) return@forEach
            // Removed as source in Phel 0.52: still listed, and documented on hover, but not written.
            if (function.name in PhelSpecialForms.SUPERSEDED) return@forEach

            val priority = priorityFor(function, position)
            // Core functions are written bare, so no alias of `core` concerns them.
            val override = if (function.name.contains('/')) overrideFor(function.namespace) else null

            if (override == null) {
                val displayName = transformNameWithAlias(function, aliasMap)
                PhelCompletionUtils.addRankedCompletion(
                    result, displayName, function.signature, function.completion.tailText, priority
                )
                return@forEach
            }

            val qualifier = override.qualifier ?: return@forEach
            PhelCompletionUtils.addRankedCompletionWithNamespace(
                result,
                "$qualifier/${function.name.substringAfter('/')}",
                function.signature,
                function.completion.tailText,
                priority,
                override.fullNamespace,
            )
        }
    }

    /** A definition form is legal in a body but rare there, so it ranks below the functions one would call. */
    private fun priorityFor(function: PhelFunction, position: PhelCallPosition): PhelCompletionPriority {
        if (position != PhelCallPosition.HEAD) return function.completion.priority
        if (function.name.substringAfter("/") !in PhelSpecialForms.NAME_DECLARING) return function.completion.priority

        return PhelCompletionPriority.PROJECT_SYMBOLS
    }

    /** `string/join` is `s/join` in a file with `(:require phel.string :as s)`. */
    internal fun transformNameWithAlias(function: PhelFunction, aliasMap: Map<String, String>): String {
        val alias = aliasMap.entries.find { it.value == function.namespace }?.key
        return if (alias != null) {
            val functionName = function.name.substringAfter("/")
            "$alias/$functionName"
        } else {
            function.name
        }
    }
}
