package org.phellang.language.psi.references

import com.intellij.openapi.application.QueryExecutorBase
import com.intellij.psi.PsiReference
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.util.Processor
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelSymbol

/** Finds the uses of `app.main` that are written `main/run` or `app\main/run`. The platform looks for the full name. */
class PhelNamespaceUsagesSearcher :
    QueryExecutorBase<PsiReference, ReferencesSearch.SearchParameters>(/* requireReadAction = */ true) {

    override fun processQuery(
        queryParameters: ReferencesSearch.SearchParameters,
        consumer: Processor<in PsiReference>,
    ) {
        val namespace = queryParameters.elementToSearch as? PhelSymbol ?: return
        if (!PhelNamespaceResolver.isDeclaration(namespace)) return

        val lastPart = PhelNamespaceNames.extractShortNamespace(namespace.text)
        queryParameters.optimizer
            .searchWord(lastPart, queryParameters.effectiveSearchScope, /* caseSensitive = */ true, namespace)
    }
}
