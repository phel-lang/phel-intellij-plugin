package org.phellang.indexing

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.indexing.scanner.PhelDocstringReader
import org.phellang.indexing.scanner.PhelSignatureBuilder
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.language.psi.analysis.PhelDefinitionPrivacy
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelArity
import org.phellang.registry.PhelProjectSymbol
import org.phellang.registry.SymbolType

/**
 * Reads a file's public top-level definitions for the project symbol index.
 *
 * Privacy, signature rendering and docstring lookup each have their own rules and live beside this
 * in `scanner/`; what remains here is walking the top-level forms and assembling the symbol.
 */
object PhelProjectSymbolScanner {

    fun scanFile(psiFile: PhelFile): List<PhelProjectSymbol> {
        // `in-ns` too: a file joining a namespace holds its definitions like the `ns` file does.
        val namespace = PhelNamespaceUtils.fileNamespace(psiFile) ?: return emptyList()
        val virtualFile = psiFile.virtualFile ?: return emptyList()
        val topLevelLists = PsiTreeUtil.getChildrenOfType(psiFile, PhelList::class.java) ?: return emptyList()

        val shortNamespace = PhelProjectNamespaceFinder.extractShortNamespace(namespace)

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
        // activeForms, not list.forms: a `#_`-discarded form must not shift the positional reads
        // below. `(defn #_old new [x] …)` has to index `new`, not `old`.
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return null

        val keyword = PhelPsiUtils.asSymbol(forms[0])?.text ?: return null
        if (PhelDefinitionPrivacy.isPrivateKeyword(keyword)) return null

        val symbolType = SymbolType.fromKeyword(keyword) ?: return null
        val nameSymbol = PhelPsiUtils.asSymbol(forms[1]) ?: return null
        val name = nameSymbol.text ?: return null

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
