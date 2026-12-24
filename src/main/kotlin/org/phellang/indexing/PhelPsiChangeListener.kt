package org.phellang.indexing

import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiTreeChangeAdapter
import com.intellij.psi.PsiTreeChangeEvent
import org.phellang.language.psi.files.PhelFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class PhelPsiChangeListener(private val project: Project) : PsiTreeChangeAdapter() {

    /** Every file edited since the last pass. Holds VirtualFile because PSI can be reparsed before the pass runs. */
    private val pendingRefresh: MutableSet<VirtualFile> = ConcurrentHashMap.newKeySet()

    /** Turns a burst of edits into one pass. */
    private val refreshScheduled = AtomicBoolean(false)

    override fun childAdded(event: PsiTreeChangeEvent) {
        handleChange(event)
    }

    override fun childRemoved(event: PsiTreeChangeEvent) {
        handleChange(event)
    }

    override fun childReplaced(event: PsiTreeChangeEvent) {
        handleChange(event)
    }

    override fun childrenChanged(event: PsiTreeChangeEvent) {
        handleChange(event)
    }

    private fun handleChange(event: PsiTreeChangeEvent) {
        if (project.isDisposed) return

        val psiFile = event.file as? PhelFile ?: return
        val virtualFile = psiFile.virtualFile ?: return

        pendingRefresh += virtualFile

        if (refreshScheduled.compareAndSet(false, true)) {
            ApplicationManager.getApplication().invokeLater { refreshPending() }
        }
    }

    /** The flag is cleared before the files are taken, so an edit during the pass schedules another one. */
    private fun refreshPending() {
        refreshScheduled.set(false)

        val files = pendingRefresh.toSet()
        pendingRefresh -= files

        if (project.isDisposed) return

        ApplicationManager.getApplication().runReadAction {
            val psiManager = PsiManager.getInstance(project)
            val index = PhelProjectSymbolIndex.getInstance(project)
            val daemon = DaemonCodeAnalyzer.getInstance(project)

            for (file in files) {
                if (!file.isValid) continue
                val freshPsi = psiManager.findFile(file) as? PhelFile ?: continue

                index.refreshFileFromPsi(freshPsi)
                daemon.restart(freshPsi, "Phel symbol index refreshed")
            }
        }
    }
}
