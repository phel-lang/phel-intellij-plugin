package org.phellang.completion.handlers

import com.intellij.codeInsight.completion.InsertHandler
import com.intellij.codeInsight.completion.InsertionContext
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.Key
import org.phellang.language.psi.PhelNamespaceImporter
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.language.psi.files.PhelFile

class NamespacedInsertHandler : InsertHandler<LookupElement?> {
    companion object {
        val FULL_NAMESPACE_KEY: Key<String> = Key.create("PHEL_FULL_NAMESPACE")
    }

    override fun handleInsert(context: InsertionContext, item: LookupElement) {
        val editor = context.editor
        val document = editor.document
        val caretOffset = context.startOffset

        var symbolStart = caretOffset
        val text = document.charsSequence

        while (symbolStart > 0) {
            val c = text[symbolStart - 1]
            // Stop at whitespace, opening parenthesis, or other delimiters
            if (Character.isWhitespace(c) || c == '(' || c == '[' || c == '{') {
                break
            }
            symbolStart--
        }

        val symbolEnd = context.tailOffset

        // Already aliased at suggestion time if applicable.
        document.replaceString(symbolStart, symbolEnd, item.lookupString)
        editor.caretModel.moveToOffset(symbolStart + item.lookupString.length)

        val psiFile = context.file as? PhelFile
        autoImportNamespaceIfNeeded(context, psiFile, item)
    }

    private fun autoImportNamespaceIfNeeded(context: InsertionContext, psiFile: PhelFile?, item: LookupElement) {
        if (psiFile == null) return

        val lookupString = item.lookupString
        val qualifier = PhelNamespaceUtils.extractNamespace(lookupString) ?: return

        // Guards both branches below: `php/` is an interop prefix, not a namespace, so neither the
        // full-name nor the short-name path may import it.
        if (PhelNamespaceUtils.isNeverRequired(qualifier)) return

        // An alias names a namespace the file requires already.
        if (PhelNamespaceUtils.extractImports(psiFile).any { it.alias == qualifier }) return

        val fullNamespace = item.getUserData(FULL_NAMESPACE_KEY)
        WriteCommandAction.runWriteCommandAction(context.project) {
            if (fullNamespace != null) {
                PhelNamespaceImporter.ensureNamespaceImportedByFullName(psiFile, fullNamespace, aliasFor(qualifier, fullNamespace))
            } else {
                PhelNamespaceImporter.ensureNamespaceImported(psiFile, qualifier)
            }
        }
    }

    /**
     * The `:as` the new require needs for [qualifier] to name [fullNamespace]: none when it is the
     * namespace's short name, the default alias, or its full name. Completion picks another alias
     * (`app-util/`) when the short name already means a different namespace in the file.
     */
    private fun aliasFor(qualifier: String, fullNamespace: String): String? =
        qualifier.takeUnless {
            it == PhelProjectNamespaceFinder.extractShortNamespace(fullNamespace) ||
                    PhelNamespaceUtils.normalizeNamespace(it) == PhelNamespaceUtils.normalizeNamespace(fullNamespace)
        }
}
