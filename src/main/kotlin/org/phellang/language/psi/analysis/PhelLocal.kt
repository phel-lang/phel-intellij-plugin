package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement

/** A name known to a part of the code. The [binder] introduces it: a symbol, or the keyword of `{:keys [:id]}`. */
internal class PhelLocal(val kind: Kind, val name: String, val binder: PsiElement) {

    enum class Kind(val title: String) {
        LET_BINDING("Let Binding"),
        PARAMETER("Function Parameter"),
        FIELD("Field"),
        FUNCTION("Local Function"),
        NAME("Local Name");

        val noun: String get() = title.lowercase()
    }
}
