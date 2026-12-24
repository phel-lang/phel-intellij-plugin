package org.phellang.language.psi.files

import com.intellij.openapi.extensions.PluginAware
import com.intellij.openapi.extensions.PluginDescriptor
import com.intellij.util.indexing.DefaultFileTypeSpecificInputFilter
import com.intellij.util.indexing.FileBasedIndex
import com.intellij.util.indexing.FileContent
import com.intellij.util.indexing.ID
import com.intellij.util.indexing.SingleEntryFileBasedIndexExtension
import com.intellij.util.indexing.SingleEntryIndexer
import com.intellij.util.io.DataExternalizer
import org.phellang.language.infrastructure.PhelFileType

/**
 * Keeps one value for each Phel file. The platform stores the values on disk, and reads a changed file or an unsaved
 * document again before it answers.
 */
internal abstract class PhelFileIndex<V : Any>(private val id: ID<Int, V>) :
    SingleEntryFileBasedIndexExtension<V>(), DataExternalizer<V>, PluginAware {

    private lateinit var plugin: PluginDescriptor

    /** What to keep for [file], or null for nothing. It may depend on nothing outside of [file]. */
    protected abstract fun valueOf(file: PhelFile): V?

    final override fun setPluginDescriptor(pluginDescriptor: PluginDescriptor) {
        plugin = pluginDescriptor
    }

    /**
     * A new release reads all files again, as it may find something else in them. After a change of what an index
     * keeps, or of how it writes it, use *Invalidate Caches* in the sandbox IDE.
     */
    final override fun getVersion(): Int = plugin.version.hashCode()

    final override fun getName(): ID<Int, V> = id

    final override fun getValueExternalizer(): DataExternalizer<V> = this

    final override fun getInputFilter(): FileBasedIndex.InputFilter =
        DefaultFileTypeSpecificInputFilter(PhelFileType.INSTANCE)

    final override fun getIndexer(): SingleEntryIndexer<V> = object : SingleEntryIndexer<V>(false) {
        override fun computeValue(inputData: FileContent): V? = valueOf(inputData.psiFile as PhelFile)
    }
}
