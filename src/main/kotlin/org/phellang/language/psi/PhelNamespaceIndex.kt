package org.phellang.language.psi

import com.intellij.util.indexing.ID
import com.intellij.util.io.DataInputOutputUtil
import com.intellij.util.io.IOUtil
import org.phellang.language.psi.PhelNamespaceIndex.Header
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.PhelFileIndex
import java.io.DataInput
import java.io.DataOutput

/** Which namespace a file declares, and which ones it requires. Ask [PhelNamespaceFiles]. */
internal class PhelNamespaceIndex : PhelFileIndex<Header>(NAME) {

    /** The names are written with dots. */
    data class Header(val namespace: String?, val required: List<String>)

    override fun valueOf(file: PhelFile): Header? {
        val namespace = PhelNamespaceForm.declaredNamespace(file)
        // Its own requires only: those that an `in-ns` file works with are in another file.
        val required = PhelRequireClauseAnalyzer.requiredNamespaces(PhelNamespaceForm.findNamespaceDeclaration(file))
            .map(PhelNamespaceNames::normalizeNamespace)
            .distinct()

        return if (namespace == null && required.isEmpty()) null else Header(namespace, required)
    }

    override fun save(output: DataOutput, value: Header) {
        DataInputOutputUtil.writeNullable(output, value.namespace) { IOUtil.writeUTF(output, it) }
        DataInputOutputUtil.writeSeq(output, value.required) { IOUtil.writeUTF(output, it) }
    }

    override fun read(input: DataInput): Header = Header(
        DataInputOutputUtil.readNullable(input) { IOUtil.readUTF(input) },
        DataInputOutputUtil.readSeq(input) { IOUtil.readUTF(input) },
    )

    companion object {
        val NAME: ID<Int, Header> = ID.create("phel.namespaces")
    }
}
