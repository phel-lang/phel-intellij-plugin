package org.phellang.language.psi.elements

import com.intellij.psi.tree.IElementType
import org.jetbrains.annotations.NonNls
import org.phellang.language.infrastructure.PhelLanguage

/** Its name is what the messages of the parser call the token, as in `')' expected`. */
class PhelTokenType(debugName: @NonNls String) : IElementType(debugName, PhelLanguage)
