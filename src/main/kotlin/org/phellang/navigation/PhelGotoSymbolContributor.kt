package org.phellang.navigation

import com.intellij.navigation.ChooseByNameContributorEx
import com.intellij.navigation.NavigationItem
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.Processor
import com.intellij.util.indexing.FindSymbolParameters
import com.intellij.util.indexing.IdFilter
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.navigation.item.PhelSymbolNavigationItem

/** Go to Symbol (Navigate > Symbol) over the project's Phel definitions. */
class PhelGotoSymbolContributor : ChooseByNameContributorEx {

    override fun processNames(
        processor: Processor<in String>,
        scope: GlobalSearchScope,
        filter: IdFilter?,
    ) {
        val project = scope.project ?: return
        // Two namespaces may define the same name: one entry here, one item each from processElementsWithName.
        val seen = HashSet<String>()
        for (symbol in PhelProjectSymbolIndex.getInstance(project).getAllSymbols()) {
            if (!seen.add(symbol.name)) continue
            if (!processor.process(symbol.name)) return
        }
    }

    override fun processElementsWithName(
        name: String,
        processor: Processor<in NavigationItem>,
        parameters: FindSymbolParameters,
    ) {
        val project = parameters.project
        val scope = parameters.searchScope
        for (symbol in PhelProjectSymbolIndex.getInstance(project).findByName(name)) {
            // The popup's choice between the project and all places arrives as the scope.
            if (!scope.contains(symbol.file)) continue
            if (!processor.process(PhelSymbolNavigationItem(project, symbol))) return
        }
    }
}
