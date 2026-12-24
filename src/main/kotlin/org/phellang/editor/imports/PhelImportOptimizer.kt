package org.phellang.editor.imports

import com.intellij.lang.ImportOptimizer
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPointerManager
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelImportRemoval
import org.phellang.language.psi.analysis.PhelUnusedImportFinder
import org.phellang.language.psi.files.PhelFile

/** Optimize Imports: removes every unused entry of `(:require ...)` and does not reorder the others. */
class PhelImportOptimizer : ImportOptimizer {

    override fun supports(file: PsiFile): Boolean = file is PhelFile

    /**
     * Changes nothing yet: only the returned [Runnable] runs in a write action. The PSI may be reparsed in between,
     * so it holds smart pointers.
     */
    override fun processFile(file: PsiFile): Runnable {
        val unused = unusedImportsIn(file).map {
            SmartPointerManager.getInstance(file.project).createSmartPsiElementPointer(it)
        }

        return Runnable { unused.forEach { pointer -> pointer.element?.let(PhelImportRemoval::removeEnclosingImport) } }
    }

    /** Reads `(:require ...)` entries only: the file's own namespace and the alias in `:as my.walk` look alike. */
    private fun unusedImportsIn(file: PsiFile): List<PhelSymbol> {
        val phelFile = file as? PhelFile ?: return emptyList()
        val declaration = PhelNamespaceForm.findNamespaceDeclaration(phelFile) ?: return emptyList()

        return PhelNamespaceForm.findRequireForms(declaration)
            .flatMap(PhelRequireClauseAnalyzer::specsIn)
            .map { it.namespaceSymbol }
            .filter(PhelUnusedImportFinder::isUnusedImport)
    }
}
