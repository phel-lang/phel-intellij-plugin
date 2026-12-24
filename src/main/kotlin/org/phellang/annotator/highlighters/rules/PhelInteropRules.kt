package org.phellang.annotator.highlighters.rules

import org.phellang.annotator.analyzers.PhelSymbolPositionAnalyzer
import org.phellang.core.highlighting.PhelAnnotationConstants.PHP_INTEROP
import org.phellang.language.psi.PhelInteropShorthands

/** `php/strlen`, `php/aget`, `php/+`. */
object PhpQualifiedRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelInteropShorthands.isPhpQualified(context.text)) return null

        return PhelHighlightDecision.Paint(PHP_INTEROP)
    }
}

/** `Class.`, `.method`, `.-field`, `Class/method`, `Class/CONST`, `\Foo\Bar`. */
object InteropShorthandRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelInteropShorthands.isInteropShorthand(context.text, context.usedClasses)) return null

        return PhelHighlightDecision.Paint(PHP_INTEROP)
    }
}

/** The class of `(new ClassName ...)`. The name must look like a class: a file may have its own macro `new`. */
object ConstructorClassArgumentRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelInteropShorthands.isInteropClassName(context.text)) return null
        if (!PhelSymbolPositionAnalyzer.isConstructorClassArgument(context.symbol)) return null

        return PhelHighlightDecision.Paint(PHP_INTEROP)
    }
}
