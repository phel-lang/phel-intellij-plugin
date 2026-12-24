package org.phellang.indexing

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import org.phellang.indexing.scanner.PhelDefinition
import org.phellang.indexing.scanner.PhelDefinitionScanner
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.files.PhelFile
import org.phellang.registry.PhelArity
import org.phellang.registry.SymbolType

/** A public definition of the project. [namespace] is spelled as in [file]. */
class PhelProjectSymbol(private val definition: PhelDefinition, val namespace: String, val file: VirtualFile) {

    val name: String get() = definition.name
    val type: SymbolType get() = definition.type
    val signature: String get() = definition.signature
    val arities: List<PhelArity> get() = definition.arities
    val docstring: String? get() = definition.docstring

    val shortNamespace: String get() = PhelNamespaceNames.extractShortNamespace(namespace)
    val qualifiedName: String get() = "$shortNamespace/$name"

    /** Where the name starts in [file], which is read for this. Null when it is no longer there. */
    fun findOffset(project: Project): Int? {
        if (!file.isValid) return null
        val phelFile = PsiManager.getInstance(project).findFile(file) as? PhelFile ?: return null

        return PhelDefinitionScanner.definitionsIn(phelFile).find { it.definition == definition }?.name?.textOffset
    }
}
