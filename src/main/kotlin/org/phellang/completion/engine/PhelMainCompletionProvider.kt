package org.phellang.completion.engine

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.PlainPrefixMatcher
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.ProcessingContext
import org.phellang.completion.engine.context.PhelCallPosition
import org.phellang.completion.handlers.PhelTemplateInsertHandler
import org.phellang.completion.infrastructure.PhelProjectCompletionHelper
import org.phellang.completion.infrastructure.PhelReferCompletionHelper
import org.phellang.completion.infrastructure.PhelRegistryCompletionHelper
import org.phellang.completion.infrastructure.PhelTypeTagCompletionHelper
import org.phellang.completion.infrastructure.PhelUsedClassCompletionHelper
import org.phellang.language.infrastructure.PhelIcons
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.files.PhelFile

class PhelMainCompletionProvider : CompletionProvider<CompletionParameters>() {

    override fun addCompletions(
        parameters: CompletionParameters,
        context: ProcessingContext,
        rawResult: CompletionResultSet,
    ) {
        complete(parameters, rawResult.withPhelPrefix(parameters))
    }

    private fun complete(parameters: CompletionParameters, result: CompletionResultSet) {
        val element = parameters.position

        // Before the check below: a tag usually sits on a new name, where completion is suppressed.
        if (isTypeTag(element)) {
            PhelTypeTagCompletionHelper.addTypeTagCompletions(result, element.containingFile as? PhelFile)
            return
        }

        val completionContext = PhelCompletionContext(parameters)

        if (completionContext.shouldSuppressCompletions()) return

        if (PhelNsKeywordCompletionProvider.addNsKeywordCompletions(element, result)) return

        when {
            completionContext.isInsideReferVector() -> addReferCompletions(completionContext, result)
            completionContext.shouldSuggestNewForm() -> addTemplateCompletions(result)
            else -> addGeneralCompletions(element, result)
        }
    }

    /**
     * Completes with the whole Phel symbol in front of the caret as the prefix. The platform's own prefix stops at
     * the first character Java does not allow in a name: at `(s/|)` it is empty, so everything would be offered.
     *
     * [PlainPrefixMatcher], as the prefix `s/` must match literally.
     */
    private fun CompletionResultSet.withPhelPrefix(parameters: CompletionParameters): CompletionResultSet {
        val position = parameters.position
        val caretInElement = parameters.offset - position.textRange.startOffset
        if (caretInElement <= 0 || caretInElement > position.text.length) return this

        val prefix = position.text.take(caretInElement)
        if (prefix == prefixMatcher.prefix) return this

        return withPrefixMatcher(PlainPrefixMatcher(prefix))
    }

    private fun isTypeTag(element: PsiElement): Boolean =
        PsiTreeUtil.getParentOfType(element, PhelSymbol::class.java, false)?.let(PhelTypeTags::isTypeTag) == true

    private fun addReferCompletions(completionContext: PhelCompletionContext, result: CompletionResultSet) {
        val namespace = completionContext.getReferNamespace() ?: return
        val psiFile = completionContext.element.containingFile as? PhelFile

        PhelReferCompletionHelper.addReferCompletions(
            result, namespace, psiFile, completionContext.getAlreadyReferredSymbols()
        )
    }

    private fun addTemplateCompletions(result: CompletionResultSet) {
        for (template in FORM_TEMPLATES) {
            result.addElement(
                LookupElementBuilder.create(template.lookupString)
                    .withTypeText(template.preview)
                    .withIcon(PhelIcons.FILE)
                    .withInsertHandler(template.insertHandler)
            )
        }
    }

    private fun addGeneralCompletions(element: PsiElement, result: CompletionResultSet) {
        val file = element.containingFile as? PhelFile ?: return

        PhelLocalSymbolCompletions.addLocalSymbols(result, element)
        PhelRegistryCompletionHelper.addStandardLibraryFunctions(result, file, PhelCallPosition.of(element))
        PhelProjectCompletionHelper.addProjectCompletions(result, file)
        PhelUsedClassCompletionHelper.addUsedClassCompletions(result, file)
    }

    private class FormTemplate(
        val lookupString: String,
        val preview: String,
        val insertHandler: PhelTemplateInsertHandler,
    )

    private companion object {
        val FORM_TEMPLATES = listOf(
            FormTemplate("()", "(...)", PhelTemplateInsertHandler.PARENTHESIS),
            FormTemplate("defn", "(defn name [args] body)", PhelTemplateInsertHandler.DEFN),
            FormTemplate("def", "(def name value)", PhelTemplateInsertHandler.DEF),
            FormTemplate("let", "(let [bindings] body)", PhelTemplateInsertHandler.LET),
            FormTemplate("if", "(if condition then else)", PhelTemplateInsertHandler.IF),
            FormTemplate("fn", "(fn [args] body)", PhelTemplateInsertHandler.FN),
        )
    }
}
