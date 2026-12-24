package org.phellang.inspection.deprecated

import org.phellang.registry.DeprecationInfo

object DeprecationMessageBuilder {
    fun build(functionName: String, deprecation: DeprecationInfo): String = buildString {
        append("'$functionName' is deprecated since ").append(deprecation.version)
        deprecation.advice?.let { append(", ").append(it) }
        deprecation.replacement?.let { append(". Use '").append(it).append("' instead") }
    }
}
