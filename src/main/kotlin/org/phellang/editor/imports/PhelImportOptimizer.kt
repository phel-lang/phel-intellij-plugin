package org.phellang.editor.imports

import com.intellij.lang.ImportOptimizer
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPointerManager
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
        val unused = PhelUnusedImportFinder.unusedImportsIn(file as PhelFile).map {
            SmartPointerManager.getInstance(file.project).createSmartPsiElementPointer(it)
        }

        return Runnable { unused.forEach { pointer -> pointer.element?.let(PhelImportRemoval::removeEnclosingImport) } }
    }
}
