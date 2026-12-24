package org.phellang.documentation

import com.intellij.lang.documentation.AbstractDocumentationProvider
import com.intellij.psi.PsiElement
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.documentation.providers.PhelQuickNavigateInfoProvider
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver

class PhelDocumentationProvider : AbstractDocumentationProvider() {

    private val documentationResolver = PhelSymbolDocumentationResolver()
    private val quickNavigateInfoProvider = PhelQuickNavigateInfoProvider()

    override fun generateDoc(element: PsiElement?, originalElement: PsiElement?): String? {
        return documentationResolver.resolveDocumentation(element, originalElement)
    }

    override fun getQuickNavigateInfo(element: PsiElement?, originalElement: PsiElement?): String? {
        val symbol = PhelPsiUtils.symbolAround(originalElement) ?: PhelPsiUtils.symbolAround(element) ?: return null

        return quickNavigateInfoProvider.getQuickNavigateInfo(symbol)
    }

    override fun getCustomDocumentationElement(
        editor: com.intellij.openapi.editor.Editor,
        file: com.intellij.psi.PsiFile,
        contextElement: PsiElement?,
        targetOffset: Int
    ): PsiElement? {
        return PhelPsiUtils.symbolAround(contextElement)
    }
}
