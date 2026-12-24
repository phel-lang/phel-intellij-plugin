package org.phellang.documentation.resolvers

import com.intellij.openapi.util.text.StringUtil
import org.phellang.indexing.PhelProjectSymbol

/** The HTML of the hover popup. */
internal object PhelDocHtml {

    fun page(content: String): String = "<html><body>$content</body></html>"

    /** [category] says what the name is, such as a function parameter. */
    fun localSymbol(name: String, category: String): String =
        "<h3>$name</h3><br />$category<br /><br />"

    /** [members] pairs each member of the tag with its description. Escaped, as `Foo&Bar` holds a `&`. */
    fun typeTag(tag: String, members: List<Pair<String, String>>): String = buildString {
        append("<h3>^${StringUtil.escapeXmlEntities(tag)}</h3><br />Type tag<br /><br />")
        for ((name, description) in members) {
            append("<code>${StringUtil.escapeXmlEntities(name)}</code>: ${StringUtil.escapeXmlEntities(description)}<br />")
        }
        append("<br />")
    }

    /** For a symbol that neither the registry nor the project index has. */
    fun basic(name: String, description: String): String =
        "<h3>$name</h3><br />$description<br /><br />"

    fun projectSymbol(symbol: PhelProjectSymbol): String = buildString {
        append("<h3>${symbol.qualifiedName}</h3><br />")

        // One line per arity.
        append("<code>${symbol.signature.replace("\n", "<br />")}</code><br /><br />")

        if (!symbol.docstring.isNullOrBlank()) {
            append(symbol.docstring)
            append("<br />")
        }

        append("<br /><i>${symbol.type.primaryKeyword} in ${symbol.namespace}</i><br /><br />")
    }
}
