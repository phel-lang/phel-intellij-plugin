package org.phellang.completion.infrastructure

import com.intellij.codeInsight.completion.CompletionResultSet
import org.phellang.completion.engine.context.PhelCallPosition
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.files.PhelFile
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionRegistry

/** Offers the functions of the standard library and of PHP, written as they have to be in the file. */
object PhelRegistryCompletionHelper {

    fun addStandardLibraryFunctions(result: CompletionResultSet, file: PhelFile, position: PhelCallPosition) {
        for (registryNamespace in PhelFunctionRegistry.namespaces) {
            val functions = PhelFunctionRegistry.getFunctionsIn(registryNamespace).filter { canStandAt(position, it) }

            if (PhelNamespaceNames.isNeverRequired(registryNamespace)) {
                functions.forEach { addFunction(result, it, it.name, position) }
                continue
            }

            val namespace = PhelNamespaceNames.toPhelNamespace(registryNamespace)
            val qualifier = PhelQualifiers.qualifierOf(namespace, file) ?: continue
            for (function in functions) {
                addFunction(result, function, "$qualifier/${function.name.substringAfter('/')}", position, namespace)
            }
        }
    }

    private fun canStandAt(position: PhelCallPosition, function: PhelFunction): Boolean {
        // `(map if xs)` does not compile.
        if (position == PhelCallPosition.PLAIN_CALL_ARGUMENT && function.isCallOnly) return false

        // Removed as source in Phel 0.52: still listed, and documented on hover, but not written.
        return function.name !in PhelSpecialForms.SUPERSEDED
    }

    private fun addFunction(
        result: CompletionResultSet,
        function: PhelFunction,
        name: String,
        position: PhelCallPosition,
        namespace: String? = null,
    ) {
        PhelCompletionUtils.addRankedCompletion(
            result, name, function.signature, function.tailText, priorityFor(function, position), namespace
        )
    }

    /** A definition form is legal in a body but rare there, so it ranks below the functions one would call. */
    private fun priorityFor(function: PhelFunction, position: PhelCallPosition): PhelCompletionPriority {
        if (position != PhelCallPosition.HEAD) return function.priority
        if (function.name.substringAfter("/") !in PhelSpecialForms.NAME_DECLARING) return function.priority

        return PhelCompletionPriority.PROJECT_SYMBOLS
    }
}
