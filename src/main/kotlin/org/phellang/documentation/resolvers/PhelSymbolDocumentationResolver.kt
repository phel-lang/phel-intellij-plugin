package org.phellang.documentation.resolvers

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.indexing.PhelProjectSymbol
import org.phellang.indexing.PhelProjectSymbols
import org.phellang.indexing.scanner.PhelDefinitionScanner
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelReferUtils
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelDocstringReader
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.PhelDefinitionFinder
import org.phellang.language.psi.references.PhelDefinitionSearcher
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionRegistry

class PhelSymbolDocumentationResolver {
    fun resolveDocumentation(element: PsiElement?, originalElement: PsiElement?): String? {
        val symbol = PhelPsiUtils.findTopmostSymbol(originalElement)
            ?: PhelPsiUtils.findTopmostSymbol(element)
            ?: return null

        val symbolName = symbol.text
        if (symbolName.isNullOrEmpty()) {
            return null
        }

        val content = when {
            PhelTypeTags.isTypeTag(symbol) -> typeTagDocumentation(symbolName)
            PhelLocals.of(symbol) != null -> generateLocalSymbolDoc(symbol, symbolName)
            isInsideReferVector(symbol) -> resolveReferSymbolDocumentation(symbol, symbolName)
            else -> resolveApiDocumentation(symbol, symbolName)
        }

        return PhelDocHtml.page(content)
    }

    /** `^map`, `^?int`, `^map|null`: what each member of the tag names, never the function `map`. */
    private fun typeTagDocumentation(tag: String): String =
        PhelDocHtml.typeTag(tag, PhelTypeTags.members(tag).map { it.name to describeTagMember(it) })

    private fun describeTagMember(member: PhelTypeTags.Member): String {
        val kind = PhelTypeTags.backingClass(member.name)
            ?.let { "Phel value type, \\$it" }
            ?: if (member.name in PhelTypeTags.PHP_TYPES) "PHP type" else "PHP class"

        return if (member.nullable) "nullable $kind" else kind
    }

    private fun isInsideReferVector(symbol: PhelSymbol): Boolean {
        val symbolName = symbol.text

        if (symbolName.contains("\\")) {
            return false
        }

        return PhelReferUtils.isInsideReferVector(symbol)
    }

    private fun resolveReferSymbolDocumentation(symbol: PhelSymbol, symbolName: String): String {
        val namespace = PhelReferUtils.getReferNamespace(symbol) ?: return generateBasicDocumentation(symbol, symbolName)

        if (PhelStandardLibraryNamespaces.isStandardLibrary(namespace)) {
            PhelFunctionRegistry.getFunction(PhelStandardLibraryNamespaces.registryNameOf(namespace, symbolName))
                ?.let { return documentationOf(it) }
        }

        val projectDoc = resolveProjectSymbolDocumentation(symbol, namespace, symbolName)
        if (projectDoc != null) return projectDoc

        return generateBasicDocumentation(symbol, symbolName)
    }

    private fun generateLocalSymbolDoc(symbol: PhelSymbol, symbolName: String): String =
        PhelDocHtml.localSymbol(symbolName, PhelBasicDocumentation.generateBasicDocForElement(symbol))

    private fun resolveApiDocumentation(symbol: PhelSymbol, symbolName: String): String {
        val qualifier = PhelPsiUtils.getQualifier(symbol)

        val doc = if (qualifier != null) {
            qualifiedDocumentation(symbol, qualifier, PhelPsiUtils.getName(symbol))
        } else {
            unqualifiedDocumentation(symbol, symbolName)
        }

        return doc ?: generateBasicDocumentation(symbol, symbolName)
    }

    /** `string/replace` or `s/replace`: from the standard library, else from the project. */
    private fun qualifiedDocumentation(symbol: PhelSymbol, qualifier: String, functionName: String): String? {
        val file = symbol.containingFile as? PhelFile ?: return null
        PhelStandardLibraryFunctions.namedBy(symbol)?.let { return documentationOf(it) }

        val projectSymbol = PhelProjectSymbols.of(symbol.project).findQualified(file, qualifier, functionName)
        return projectSymbol?.let(PhelDocHtml::projectSymbol)
    }

    /** `map`: from the file's own namespace, else from the one a `:refer` names, else from core. */
    private fun unqualifiedDocumentation(symbol: PhelSymbol, symbolName: String): String? {
        val file = symbol.containingFile as? PhelFile
        if (file != null) ownDefinition(symbol, file)?.let { return PhelDocHtml.projectSymbol(it) }

        PhelStandardLibraryFunctions.namedBy(symbol)?.let { return documentationOf(it) }

        return file?.let { PhelNamespaceUtils.findReferSource(it, symbolName) }
            ?.let { resolveProjectSymbolDocumentation(symbol, it, symbolName) }
    }

    private fun documentationOf(function: PhelFunction): String =
        PhelDocHtml.function(function, PhelFunctionRegistry.docOf(function))

    /** From the files themselves, as [PhelProjectSymbols] does not list the private definitions. */
    private fun ownDefinition(symbol: PhelSymbol, file: PhelFile): PhelProjectSymbol? {
        val namespace = PhelNamespaceForm.fileNamespace(file) ?: return null
        val definitions = PhelDefinitionSearcher.findOwnDefinitions(symbol)
            .mapNotNull { name ->
                PhelDefinitionFinder.definitionAround(name)?.let(PhelDefinitionScanner::definitionsBy)
                    ?.findLast { it.definition.name == symbol.text }
                    ?.let { PhelProjectSymbol(it.definition, namespace, name.containingFile.viewProvider.virtualFile) }
            }

        // A second definition replaces the first.
        return definitions.findLast { it.file == file.viewProvider.virtualFile } ?: definitions.lastOrNull()
    }

    /** [namespace] is a full name. */
    private fun resolveProjectSymbolDocumentation(
        symbol: PhelSymbol, namespace: String, functionName: String
    ): String? =
        PhelProjectSymbols.of(symbol.project).findInNamespace(namespace, functionName)?.let(PhelDocHtml::projectSymbol)

    private fun generateBasicDocumentation(symbol: PhelSymbol, symbolName: String): String {
        val docstring = extractDefinitionDocstring(symbol)?.takeIf { it.isNotBlank() }
        val description = docstring ?: PhelBasicDocumentation.generateBasicDocForElement(symbol)
        return PhelDocHtml.basic(symbolName, description)
    }

    /** Null when [symbol] is not the name of a definition. */
    private fun extractDefinitionDocstring(symbol: PhelSymbol): String? {
        if (!PhelSymbolAnalyzer.isDefinition(symbol)) return null
        val definition = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return null

        return PhelDocstringReader.docstringOf(PhelPsiUtils.activeForms(definition))
    }
}
