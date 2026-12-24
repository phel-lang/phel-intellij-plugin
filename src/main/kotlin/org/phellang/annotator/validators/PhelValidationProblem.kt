package org.phellang.annotator.validators

import com.intellij.codeInsight.intention.IntentionAction

/** A warning to show on a symbol, with the fix to offer when there is one. */
data class PhelValidationProblem(
    val message: String,
    val quickFix: IntentionAction? = null,
)
