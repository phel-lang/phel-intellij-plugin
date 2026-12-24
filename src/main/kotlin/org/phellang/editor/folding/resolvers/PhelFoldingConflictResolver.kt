package org.phellang.editor.folding.resolvers

import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.psi.PsiElement
import org.phellang.language.psi.*

object PhelFoldingConflictResolver {

    fun removeConflictingDescriptors(descriptors: List<FoldingDescriptor>): List<FoldingDescriptor> {
        val result = mutableListOf<FoldingDescriptor>()

        for (descriptor in descriptors) {
            if (shouldKeepDescriptor(descriptor, descriptors)) {
                result.add(descriptor)
            }
        }

        return result
    }

    private fun shouldKeepDescriptor(
        descriptor: FoldingDescriptor, allDescriptors: List<FoldingDescriptor>
    ): Boolean {
        for (other in allDescriptors) {
            if (descriptor === other) continue

            val thisRange = descriptor.range
            val otherRange = other.range

            if (otherRange.contains(thisRange) && otherRange != thisRange) {
                val outerPsi = other.element.psi
                val thisPsi = descriptor.element.psi

                if (shouldPrioritizeOuter(outerPsi, thisPsi)) {
                    return false
                }
            }
        }

        return true
    }

    /** Folding a list already hides the vectors and maps inside it. */
    private fun shouldPrioritizeOuter(outerPsi: PsiElement, innerPsi: PsiElement): Boolean =
        outerPsi is PhelList && (innerPsi is PhelVec || innerPsi is PhelMap)
}
