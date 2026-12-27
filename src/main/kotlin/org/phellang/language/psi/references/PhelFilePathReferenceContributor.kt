package org.phellang.language.psi.references

import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.patterns.PlatformPatterns
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.PsiReferenceContributor
import com.intellij.psi.PsiReferenceProvider
import com.intellij.psi.PsiReferenceRegistrar
import com.intellij.psi.impl.source.resolve.reference.impl.providers.FileReferenceSet
import com.intellij.util.ProcessingContext
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.utils.PhelFormReader
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Makes the path in a file-loading form a reference to the file:
 *
 * * `(load "core/meta")`: without `.phel`, relative to the folder of the calling file, or else to a source root
 * * `(load-file "src/module.phel")`: with its extension
 * * `(:require-file "../legacy.php")`: the `ns` clause that loads PHP files
 *
 * @see <a href="https://github.com/phel-lang/phel-lang/pull/2335">phel-lang/phel-lang#2335</a>
 */
class PhelFilePathReferenceContributor : PsiReferenceContributor() {
    override fun registerReferenceProviders(registrar: PsiReferenceRegistrar) {
        registrar.registerReferenceProvider(
            PlatformPatterns.psiElement(PhelLiteral::class.java),
            PhelFilePathReferenceProvider()
        )
    }
}

private enum class LoadFormKind {
    LOAD,

    PATH_WITH_EXTENSION,
}

private class PhelFilePathReferenceProvider : PsiReferenceProvider() {
    override fun getReferencesByElement(element: PsiElement, context: ProcessingContext): Array<PsiReference> {
        val literal = element as? PhelLiteral ?: return PsiReference.EMPTY_ARRAY
        val path = PhelFormReader.stringLiteralOf(literal)?.ifEmpty { null } ?: return PsiReference.EMPTY_ARRAY

        return when (loadFormKind(literal)) {
            // The platform's FileReferenceSet finds no path without an extension.
            LoadFormKind.LOAD -> arrayOf(PhelLoadReference(literal, TextRange.from(1, path.length), path))

            // Resolves against the folder of the file, and completes each part of the path.
            LoadFormKind.PATH_WITH_EXTENSION ->
                FileReferenceSet(path, literal, 1, this, true).allReferences.toList().toTypedArray()

            null -> PsiReference.EMPTY_ARRAY
        }
    }

    private fun loadFormKind(literal: PhelLiteral): LoadFormKind? {
        val list = literal.parent as? PhelList ?: return null
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return null

        val head = forms[0]

        val headSymbol = PhelPsiUtils.asSymbol(head)
        when (headSymbol?.text) {
            "load" -> if (forms[1] === literal) return LoadFormKind.LOAD
            "load-file" -> if (forms[1] === literal) return LoadFormKind.PATH_WITH_EXTENSION
        }

        if ((head as? PhelKeyword)?.text == ":require-file") {
            return LoadFormKind.PATH_WITH_EXTENSION
        }

        return null
    }
}

private class PhelLoadReference(
    literal: PhelLiteral,
    rangeInElement: TextRange,
    private val path: String,
) : PsiReferenceBase<PhelLiteral>(literal, rangeInElement) {
    override fun resolve(): PsiElement? {
        val targetFile = resolveTargetFile() ?: return null
        return PsiManager.getInstance(element.project).findFile(targetFile)
    }

    /** Any other extension makes it a file that Phel cannot load. */
    override fun handleElementRename(newElementName: String): PsiElement =
        if (newElementName.endsWith(EXTENSION)) write(path.take(path.lastIndexOf('/') + 1) + newElementName) else myElement

    /** For a file that moved. Phel takes no `../`, but a `/` in front of a path from a source root. */
    override fun bindToElement(element: PsiElement): PsiElement {
        val file = (element as? PsiFile)?.virtualFile ?: return myElement
        val fromFolder = myElement.containingFile.virtualFile?.parent?.let { VfsUtilCore.getRelativePath(file, it) }
        val newPath = fromFolder ?: sourceRoots().firstNotNullOfOrNull { VfsUtilCore.getRelativePath(file, it) }?.let { "/$it" }

        return newPath?.let(::write) ?: myElement
    }

    /** Phel rejects a path with the extension. */
    private fun write(newPath: String): PsiElement = super.handleElementRename(newPath.removeSuffix(EXTENSION))

    private fun sourceRoots(): Array<VirtualFile> = ProjectRootManager.getInstance(myElement.project).contentSourceRoots

    private fun resolveTargetFile(): VirtualFile? {
        val relativePath = if (path.endsWith(EXTENSION)) path else "$path$EXTENSION"

        // A path with a leading `/` starts at a source root. `findFileByRelativePath` ignores the slash.
        val callerFolder = element.containingFile.virtualFile?.parent?.takeUnless { path.startsWith('/') }

        return (listOfNotNull(callerFolder) + sourceRoots()).firstNotNullOfOrNull { folder ->
            folder.findFileByRelativePath(relativePath)?.takeIf { !it.isDirectory }
        }
    }

    private companion object {
        const val EXTENSION = ".phel"
    }
}
