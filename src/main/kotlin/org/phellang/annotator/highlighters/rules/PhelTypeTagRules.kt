package org.phellang.annotator.highlighters.rules

import org.phellang.core.highlighting.PhelTextAttributesRegistry.METADATA
import org.phellang.language.psi.PhelTypeTags

/** A type tag, `map` in `[^map m]`, gets the colour of its `^`. */
object TypeTagRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelTypeTags.isTypeTag(context.symbol)) return null

        return PhelHighlightDecision.Paint(METADATA)
    }
}
