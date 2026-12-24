package org.phellang.indexing

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.indexing.scanner.PhelSignatureBuilder
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.analysis.PhelDefinitionPrivacy
import org.phellang.language.psi.analysis.PhelDocstringReader
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelArity
import org.phellang.registry.PhelProjectSymbol
import org.phellang.registry.SymbolType

/** Reads the public top-level definitions of a file for the project symbol index. */
object PhelProjectSymbolScanner {

    fun scanFile(psiFile: PhelFile): List<PhelProjectSymbol> {
        // `in-ns` too: such a file adds definitions to a namespace like its `ns` file does.
        val namespace = PhelNamespaceForm.fileNamespace(psiFile) ?: return emptyList()
        val virtualFile = psiFile.virtualFile ?: return emptyList()
        val topLevelLists = PsiTreeUtil.getChildrenOfType(psiFile, PhelList::class.java) ?: return emptyList()

        val shortNamespace = PhelNamespaceNames.extractShortNamespace(namespace)

        return topLevelLists.flatMap { list ->
            val definition = extractDefinition(list, namespace, shortNamespace, virtualFile)
            listOfNotNull(definition) + definition?.let { typeFunctionsOf(list, it) }.orEmpty()
        }
    }

    /** `->Person` and the like, which exist as soon as the [type] that [list] defines does. */
    private fun typeFunctionsOf(list: PhelList, type: PhelProjectSymbol): List<PhelProjectSymbol> =
        PhelTypeFunctions.definedBy(list).map { function ->
            val parameterLists = PhelSignatureBuilder.parameterListsOf(function)
            PhelProjectSymbol(
                namespace = type.namespace,
                shortNamespace = type.shortNamespace,
                name = function.name,
                signature = PhelSignatureBuilder.signatureFor(SymbolType.FUNCTION, function.name, parameterLists),
                type = SymbolType.FUNCTION,
                file = type.file,
                docstring = type.docstring,
                arities = PhelArity.fromParameterLists(parameterLists),
                nameOffset = PhelPsiUtils.getNameTextOffset(function.declaration),
            )
        }

    private fun extractDefinition(
        list: PhelList,
        namespace: String,
        shortNamespace: String,
        virtualFile: VirtualFile,
    ): PhelProjectSymbol? {
        // Active forms only: `(defn #_old new [x] ...)` defines `new`.
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return null

        val keyword = PhelPsiUtils.asSymbol(forms[0])?.text ?: return null
        if (PhelDefinitionPrivacy.isPrivateKeyword(keyword)) return null

        val symbolType = SymbolType.fromKeyword(keyword) ?: return null
        val nameSymbol = PhelPsiUtils.asSymbol(forms[1]) ?: return null
        val name = nameSymbol.text

        if (PhelDefinitionPrivacy.isPrivate(forms)) return null

        val parameterLists = PhelSignatureBuilder.parameterListsOf(symbolType, forms)

        return PhelProjectSymbol(
            namespace = namespace,
            shortNamespace = shortNamespace,
            name = name,
            signature = PhelSignatureBuilder.signatureFor(symbolType, name, parameterLists),
            type = symbolType,
            file = virtualFile,
            docstring = PhelDocstringReader.docstringOf(forms),
            arities = PhelArity.fromParameterLists(parameterLists),
            nameOffset = PhelPsiUtils.getNameTextOffset(nameSymbol),
        )
    }
}
