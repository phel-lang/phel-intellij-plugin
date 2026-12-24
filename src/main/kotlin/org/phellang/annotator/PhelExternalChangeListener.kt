package org.phellang.annotator

import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer
import com.intellij.openapi.fileTypes.FileTypeRegistry
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileContentChangeEvent
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import org.phellang.language.infrastructure.PhelFileType

/**
 * Highlights the open files again when another program changes a Phel file. The IDE does this itself, but not for a
 * file that it holds PSI of and no document.
 */
class PhelExternalChangeListener(private val project: Project) : BulkFileListener {

    override fun after(events: List<VFileEvent>) {
        if (events.any(::changesPhelCode)) {
            DaemonCodeAnalyzer.getInstance(project).restart("A Phel file has changed on disk")
        }
    }

    private fun changesPhelCode(event: VFileEvent): Boolean =
        event is VFileContentChangeEvent && !event.isFromSave &&
            FileTypeRegistry.getInstance().isFileOfType(event.file, PhelFileType.INSTANCE)
}
