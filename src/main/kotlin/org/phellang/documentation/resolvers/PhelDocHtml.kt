package org.phellang.documentation.resolvers

import com.intellij.openapi.util.text.StringUtil
import org.phellang.indexing.PhelProjectSymbol
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionDoc

/** The HTML of the hover popup, and of the text on Ctrl and hover. */
internal object PhelDocHtml {

    fun page(content: String): String = "<html><body>$content</body></html>"

    /** [category] says what the name is, such as a function parameter. */
    fun localSymbol(name: String, category: String): String =
        "<h3>${plain(name)}</h3><br />$category<br /><br />"

    /** [members] pairs each member of the tag with its description. */
    fun typeTag(tag: String, members: List<Pair<String, String>>): String = buildString {
        append("<h3>^${plain(tag)}</h3><br />Type tag<br /><br />")
        for ((name, description) in members) {
            append("<code>${plain(name)}</code>: ${plain(description)}<br />")
        }
        append("<br />")
    }

    /** For a symbol that is neither in the registry nor in the project. */
    fun basic(name: String, description: String): String =
        "<h3>${plain(name)}</h3><br />${plain(description)}<br /><br />"

    /** For a function of the standard library or of PHP. The texts of [doc] are HTML. */
    fun function(function: PhelFunction, doc: PhelFunctionDoc): String = buildString {
        append("<h3>${plain(function.name)}</h3><br />")

        // One line per arity.
        if (function.signature.isNotEmpty()) {
            append("<code>${plain(function.signature)}</code><br /><br />")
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
        append("<h3>${plain(symbol.qualifiedName)}</h3><br />")

        // One line per arity.
        append("<code>${plain(symbol.signature)}</code><br /><br />")

        symbol.docstring?.takeIf { it.isNotBlank() }?.let { append(plain(it)).append("<br />") }

        append("<br /><i>${symbol.type.primaryKeyword} in ${plain(symbol.namespace)}</i><br /><br />")
    }

    /** [text] as HTML that shows it as it is written. */
    fun plain(text: String): String = StringUtil.escapeXmlEntities(text).replace("\n", "<br />")
}
