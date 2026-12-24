package org.phellang.navigation.item

import com.intellij.navigation.ItemPresentation
import com.intellij.navigation.NavigationItem
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import org.phellang.language.infrastructure.PhelIcons
import org.phellang.registry.PhelProjectSymbol
import javax.swing.Icon

/** A row of the Go to Symbol popup. Holds a file and an offset, not PSI, so that filling the list parses no file. */
class PhelSymbolNavigationItem(
    private val project: Project,
    private val symbol: PhelProjectSymbol,
) : NavigationItem {

    private val presentation = Presentation(symbol)

    override fun getName(): String = symbol.name

    override fun getPresentation(): ItemPresentation = presentation

    override fun navigate(requestFocus: Boolean) {
        if (!canNavigate()) return
        OpenFileDescriptor(project, symbol.file, symbol.nameOffset).navigate(requestFocus)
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
