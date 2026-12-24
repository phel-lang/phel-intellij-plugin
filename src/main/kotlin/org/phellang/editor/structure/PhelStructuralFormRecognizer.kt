package org.phellang.editor.structure

import com.intellij.icons.AllIcons
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.utils.PhelPsiUtils
import javax.swing.Icon

object PhelStructuralFormRecognizer {

    /** The icon for what [list] declares, or null when it declares nothing the structure view shows. */
    fun iconOf(list: PhelList): Icon? {
        val head = PhelFormWalker.headText(list)
        if (head == "ns") return AllIcons.Nodes.Package

        return PhelDefinitionKind.fromKeyword(head)?.let { iconOf(it) }
    }

    /** The defined name, or the keyword while no name is written yet. */
    fun labelOf(list: PhelList): String? = definedNameOf(list) ?: PhelFormWalker.headText(list)

    // asSymbol reads past a tag on the name: `(defn ^map build ...)` is `build`, not `map`.
    fun definedNameOf(list: PhelList): String? = PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(list).getOrNull(1))?.text

    private fun iconOf(kind: PhelDefinitionKind): Icon = when (kind) {
        PhelDefinitionKind.VARIABLE -> AllIcons.Nodes.Field
        PhelDefinitionKind.FUNCTION, PhelDefinitionKind.MULTIMETHOD -> AllIcons.Nodes.Function
        PhelDefinitionKind.MACRO -> AllIcons.Nodes.AbstractMethod
        PhelDefinitionKind.STRUCT, PhelDefinitionKind.RECORD, PhelDefinitionKind.TYPE, PhelDefinitionKind.ENUM ->
            AllIcons.Nodes.Class

        PhelDefinitionKind.INTERFACE, PhelDefinitionKind.PROTOCOL -> AllIcons.Nodes.Interface
        PhelDefinitionKind.EXCEPTION -> AllIcons.Nodes.ExceptionClass
        PhelDefinitionKind.DECLARATION -> AllIcons.Nodes.Static
        PhelDefinitionKind.TEST, PhelDefinitionKind.BENCHMARK -> AllIcons.Nodes.Test
    }
}
