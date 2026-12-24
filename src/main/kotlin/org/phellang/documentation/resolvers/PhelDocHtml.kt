package org.phellang.documentation.resolvers

import com.intellij.openapi.util.text.StringUtil
import org.phellang.indexing.PhelProjectSymbol
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionDoc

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

    /** For a symbol that is neither in the registry nor in the project. */
    fun basic(name: String, description: String): String =
        "<h3>$name</h3><br />$description<br /><br />"

    /** For a function of the standard library or of PHP. */
    fun function(function: PhelFunction, doc: PhelFunctionDoc): String = buildString {
        append("<h3>${function.name}</h3><br />")

        // One line per arity.
        if (function.signature.isNotEmpty()) {
            append("<code>${function.signature.replace("\n", "<br />")}</code><br /><br />")
        }
        function.deprecation?.let { append(deprecationNotice(it)) }
        append(doc.summary)
        append("<br />")

        doc.example?.let { append("<br /><pre><code>$it</code></pre>") }
        append("<br />")

        doc.phpPage?.let {
            append("<a href=\"https://www.php.net/manual/en/$it.php\">php.net documentation</a><br />")
        }
    }

    private fun deprecationNotice(deprecation: DeprecationInfo): String = buildString {
        append("<b>&#9888; Deprecated since ${deprecation.version}</b>")
        deprecation.advice?.let { append(", $it") }
        deprecation.replacement?.let { append(". Use <code>$it</code> instead") }
        append(".<br /><br />")
    }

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
