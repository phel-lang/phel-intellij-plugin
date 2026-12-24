package org.phellang.navigation.item

import com.intellij.navigation.ItemPresentation
import com.intellij.navigation.NavigationItem
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import org.phellang.language.infrastructure.PhelIcons
import org.phellang.indexing.PhelProjectSymbol
import javax.swing.Icon

/** A row of the Go to Symbol popup. Only the file of the chosen one is read. */
class PhelSymbolNavigationItem(
    private val project: Project,
    private val symbol: PhelProjectSymbol,
) : NavigationItem {

    private val presentation = Presentation(symbol)

    override fun getName(): String = symbol.name

    override fun getPresentation(): ItemPresentation = presentation

    override fun navigate(requestFocus: Boolean) {
        val offset = symbol.findOffset(project) ?: return
        OpenFileDescriptor(project, symbol.file, offset).navigate(requestFocus)
    }

    override fun canNavigate(): Boolean = symbol.file.isValid

    override fun canNavigateToSource(): Boolean = canNavigate()

    private class Presentation(private val symbol: PhelProjectSymbol) : ItemPresentation {

        override fun getPresentableText(): String = symbol.name

        /** Tells two definitions of the same name apart. */
        override fun getLocationString(): String = symbol.namespace

        override fun getIcon(unused: Boolean): Icon = PhelIcons.FILE
    }
}
