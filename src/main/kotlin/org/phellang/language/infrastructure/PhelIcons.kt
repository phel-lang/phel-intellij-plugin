package org.phellang.language.infrastructure

import com.intellij.openapi.util.IconLoader.getIcon
import javax.swing.Icon

object PhelIcons {
    /** No `_dark` variant: the logo keeps its colours, and its white stroke makes it readable on a dark background. */
    val FILE: Icon = getIcon("/icons/phel.svg", PhelIcons::class.java)
}
