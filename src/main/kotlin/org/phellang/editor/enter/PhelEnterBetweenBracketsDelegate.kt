package org.phellang.editor.enter

import com.intellij.codeInsight.editorActions.enter.EnterBetweenBracesDelegate

/** The platform gives the closing bracket a line of its own. In Phel it stays behind the last form. */
class PhelEnterBetweenBracketsDelegate : EnterBetweenBracesDelegate() {

    override fun isBracePair(lBrace: Char, rBrace: Char): Boolean = false
}
