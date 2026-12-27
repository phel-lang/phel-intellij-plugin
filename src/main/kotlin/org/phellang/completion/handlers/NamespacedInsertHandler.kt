package org.phellang.completion.handlers

import com.intellij.codeInsight.completion.InsertHandler
import com.intellij.codeInsight.completion.InsertionContext
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.openapi.command.WriteCommandAction
import org.phellang.language.psi.PhelNamespaceImporter
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelQualifiedNames

/**
 * Writes a name with its qualifier over the whole symbol at the caret, and requires its [namespace] when the file does
 * not yet. A name of PHP, such as `php/strlen`, has no namespace.
 */
class NamespacedInsertHandler(private val namespace: String?) : InsertHandler<LookupElement> {

    override fun handleInsert(context: InsertionContext, item: LookupElement) {
        val editor = context.editor
        val document = editor.document
        val caretOffset = context.startOffset

        var symbolStart = caretOffset
        val text = document.charsSequence

        while (symbolStart > 0) {
            val c = text[symbolStart - 1]
            if (Character.isWhitespace(c) || c == '(' || c == '[' || c == '{') {
                break
            }
            symbolStart--
        }

        val symbolEnd = context.tailOffset

        document.replaceString(symbolStart, symbolEnd, item.lookupString)
        editor.caretModel.moveToOffset(symbolStart + item.lookupString.length)

        val psiFile = context.file as? PhelFile
        if (psiFile != null && namespace != null) requireNamespace(psiFile, namespace, item.lookupString)
    }

    private fun requireNamespace(file: PhelFile, namespace: String, name: String) {
        // None for a name of the file's own namespace.
        val qualifier = PhelQualifiedNames.qualifierOf(name) ?: return

        // An alias names a namespace the file requires already.
        if (PhelNamespaceUtils.extractImports(file).any { it.alias == qualifier }) return

        WriteCommandAction.runWriteCommandAction(file.project) {
            PhelNamespaceImporter.ensureNamespaceImportedByFullName(file, namespace, aliasFor(qualifier, namespace))
        }
    }

    /**
     * The `:as` a new require needs for [qualifier] to name [fullNamespace]. Null when it is the full name or the
     * short one, which is the default alias. Completion picks an alias such as `app-util` when the short name
     * already means another namespace in the file.
     */
    private fun aliasFor(qualifier: String, fullNamespace: String): String? =
        qualifier.takeUnless {
            it == PhelNamespaceNames.extractShortNamespace(fullNamespace) ||
                    PhelNamespaceNames.normalizeNamespace(it) == PhelNamespaceNames.normalizeNamespace(fullNamespace)
        }
}
