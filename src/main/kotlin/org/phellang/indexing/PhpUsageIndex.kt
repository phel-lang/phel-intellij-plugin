package org.phellang.indexing

import com.intellij.util.indexing.ID
import com.intellij.util.io.DataInputOutputUtil
import com.intellij.util.io.IOUtil
import org.phellang.indexing.PhpUsageIndex.FileUsages
import org.phellang.indexing.scanner.PhpUsageScanner
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelUseClauseAnalyzer
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.PhelFileIndex
import java.io.DataInput
import java.io.DataOutput

/** The PHP code that each file uses. Ask [PhpUsages]. */
internal class PhpUsageIndex : PhelFileIndex<FileUsages>(NAME) {

    /**
     * The [usages] are spelled as [PhpUsageScanner] finds them. The [imports] are those of the file's own `ns` form: the
     * full name of each class by its short one.
     */
    data class FileUsages(val namespace: String?, val imports: Map<String, String>, val usages: Set<String>)

    override fun valueOf(file: PhelFile): FileUsages? {
        val imports = PhelUseClauseAnalyzer.buildUseFqnIndex(PhelNamespaceForm.findNamespaceDeclaration(file))
        val usages = PhpUsageScanner.usagesIn(file)

        return if (imports.isEmpty() && usages.isEmpty()) null
        else FileUsages(PhelNamespaceForm.declaredNamespace(file), imports, usages)
    }

    override fun save(output: DataOutput, value: FileUsages) {
        DataInputOutputUtil.writeNullable(output, value.namespace) { IOUtil.writeUTF(output, it) }
        DataInputOutputUtil.writeSeq(output, value.imports.entries) { (shortName, fullName) ->
            IOUtil.writeUTF(output, shortName)
            IOUtil.writeUTF(output, fullName)
        }
        DataInputOutputUtil.writeSeq(output, value.usages) { IOUtil.writeUTF(output, it) }
    }

    override fun read(input: DataInput): FileUsages = FileUsages(
        namespace = DataInputOutputUtil.readNullable(input) { IOUtil.readUTF(input) },
        imports = DataInputOutputUtil.readSeq(input) { IOUtil.readUTF(input) to IOUtil.readUTF(input) }.toMap(),
        usages = DataInputOutputUtil.readSeq(input) { IOUtil.readUTF(input) }.toSet(),
    )

    companion object {
        val NAME: ID<Int, FileUsages> = ID.create("phel.phpUsages")
    }
}
