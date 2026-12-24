package org.phellang.indexing

import com.intellij.util.indexing.ID
import com.intellij.util.io.DataInputOutputUtil
import com.intellij.util.io.IOUtil
import org.phellang.indexing.PhelDefinitionIndex.FileDefinitions
import org.phellang.indexing.scanner.PhelDefinition
import org.phellang.indexing.scanner.PhelDefinitionScanner
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.PhelFileIndex
import org.phellang.registry.SymbolType
import java.io.DataInput
import java.io.DataOutput

/** The public definitions of each file. Ask [PhelProjectSymbols]. */
internal class PhelDefinitionIndex : PhelFileIndex<FileDefinitions>(NAME) {

    /** [namespace] is spelled as in the file. */
    data class FileDefinitions(val namespace: String, val definitions: List<PhelDefinition>)

    override fun valueOf(file: PhelFile): FileDefinitions? {
        // `in-ns` too: such a file adds definitions to a namespace like its `ns` file does.
        val namespace = PhelNamespaceForm.fileNamespace(file) ?: return null
        val definitions = PhelDefinitionScanner.definitionsIn(file).map { it.definition }

        return if (definitions.isEmpty()) null else FileDefinitions(namespace, definitions)
    }

    override fun save(output: DataOutput, value: FileDefinitions) {
        IOUtil.writeUTF(output, value.namespace)
        DataInputOutputUtil.writeSeq(output, value.definitions) { definition ->
            IOUtil.writeUTF(output, definition.name)
            IOUtil.writeUTF(output, definition.type.name)
            DataInputOutputUtil.writeSeq(output, definition.parameterLists) { parameters ->
                DataInputOutputUtil.writeSeq(output, parameters) { IOUtil.writeUTF(output, it) }
            }
            DataInputOutputUtil.writeNullable(output, definition.docstring) { IOUtil.writeUTF(output, it) }
        }
    }

    override fun read(input: DataInput): FileDefinitions = FileDefinitions(
        namespace = IOUtil.readUTF(input),
        definitions = DataInputOutputUtil.readSeq(input) {
            PhelDefinition(
                name = IOUtil.readUTF(input),
                type = SymbolType.valueOf(IOUtil.readUTF(input)),
                parameterLists = DataInputOutputUtil.readSeq(input) {
                    DataInputOutputUtil.readSeq(input) { IOUtil.readUTF(input) }
                },
                docstring = DataInputOutputUtil.readNullable(input) { IOUtil.readUTF(input) },
            )
        },
    )

    companion object {
        val NAME: ID<Int, FileDefinitions> = ID.create("phel.definitions")
    }
}
