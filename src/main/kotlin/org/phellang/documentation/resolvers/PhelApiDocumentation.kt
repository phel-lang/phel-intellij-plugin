package org.phellang.documentation.resolvers

import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.registry.PhelFunctionRegistry
import java.util.concurrent.ConcurrentHashMap

object PhelApiDocumentation {

    // Keyed by function name.
    private val rendered = ConcurrentHashMap<String, String>()

    /** HTML, or null when the registry has no function [name]. */
    fun getDocumentation(name: String): String? {
        val function = PhelFunctionRegistry.getFunction(name) ?: return null
        return rendered.computeIfAbsent(name) {
            buildString {
                append("<h3>").append(function.name).append("</h3>")
                append(function.toHtmlDocumentation())
                // Only the pages of php.net are linked, although Phel's own functions have a link too.
                if (PhelInteropShorthands.isPhpQualified(function.name)) {
                    function.documentation.links.docs.takeIf(String::isNotBlank)?.let {
                        append("<a href=\"").append(it).append("\">php.net documentation</a><br />")
                    }
                }
            }
        }
    }
}
