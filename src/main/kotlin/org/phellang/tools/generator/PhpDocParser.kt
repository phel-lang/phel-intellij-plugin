package org.phellang.tools.generator

import org.phellang.tools.model.PhpDeprecation
import org.phellang.tools.model.PhpFunctionDoc

/**
 * Extracts a [PhpFunctionDoc] from a php/doc-en function XML.
 *
 * The DocBook files reference external DTD entities (`&reftitle.description;`, `&true;`, ...) that a
 * validating XML parser chokes on, and those live in the description/examples sections we do not need.
 * So this pulls the three self-contained pieces near the top of the file by pattern:
 * `<refname>` (the function name), `<refpurpose>` (the summary), and each `<methodsynopsis>` of the
 * function itself (the parameter lists). No DTD, no entity resolution.
 */
object PhpDocParser {

    private val REFNAME = Regex("<refname>(.*?)</refname>", RegexOption.DOT_MATCHES_ALL)
    private val REFPURPOSE = Regex("<refpurpose>(.*?)</refpurpose>", RegexOption.DOT_MATCHES_ALL)
    private val METHODSYNOPSIS = Regex("<methodsynopsis\\b[^>]*>(.*?)</methodsynopsis>", RegexOption.DOT_MATCHES_ALL)
    private val REMOVED_FORM = Regex(
        "<simpara>[^<]*removed as of[^<]*</simpara>\\s*<methodsynopsis\\b.*?</methodsynopsis>",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val METHODNAME = Regex("<methodname\\b[^>]*>(.*?)</methodname>", RegexOption.DOT_MATCHES_ALL)
    private val METHODPARAM = Regex("<methodparam\\b([^>]*)>(.*?)</methodparam>", RegexOption.DOT_MATCHES_ALL)
    private val PARAMETER = Regex("<parameter[^>]*>(.*?)</parameter>", RegexOption.DOT_MATCHES_ALL)
    private val REMOVED_FUNCTION = Regex("&warn\\.(?:removed\\.|deprecated\\.[\\w.-]*\\.removed-)")
    private val DEPRECATED_WARNING = Regex("&warn\\.deprecated\\.(?:function|alias)-(\\d+)-(\\d+)-")
    private val DEPRECATED_ATTRIBUTE = Regex("#\\[\\\\Deprecated\\((.*?)\\)]", RegexOption.DOT_MATCHES_ALL)
    private val SINCE = Regex("since:\\s*['\"]([\\d.]+)['\"]")
    private val MESSAGE = Regex("message:\\s*(['\"])(.*?)\\1", RegexOption.DOT_MATCHES_ALL)

    // PHP 8.6 deprecated these with the library behind them (https://wiki.php.net/rfc/eol-oniguruma),
    // which their pages do not say.
    private val MBREGEX_FUNCTION = Regex("mb_(?:eregi?(?:_\\w+)?|regex_\\w+|split)")
    private val MBREGEX_DEPRECATION = PhpDeprecation("8.6", "because the underlying library is no longer maintained")
    private val TAG = Regex("<[^>]+>")
    private val WHITESPACE = Regex("\\s+")

    // Bare global function names only: skips class methods (Foo::bar), operators and other odd refnames.
    private val FUNCTION_NAME = Regex("[a-z_][a-z0-9_]*", RegexOption.IGNORE_CASE)

    // Documented, but __halt_compiler is a syntax error in the code Phel compiles to, and PHP no longer has
    // ob_iconv_handler.
    private val NOT_CALLABLE = setOf("__halt_compiler", "ob_iconv_handler")

    fun parse(xml: String, extension: String): PhpFunctionDoc? {
        val name = REFNAME.find(xml)?.groupValues?.get(1)?.let(::stripTags)?.trim() ?: return null
        if (!FUNCTION_NAME.matches(name) || name in NOT_CALLABLE) return null
        if (REMOVED_FUNCTION.containsMatchIn(xml)) return null

        val summary = REFPURPOSE.find(xml)?.groupValues?.get(1)?.let(::plainText) ?: return null
        if (summary.isBlank()) return null

        // A page also gives the shape of a callback parameter as a synopsis, under another name.
        val signatures = METHODSYNOPSIS.findAll(REMOVED_FORM.replace(xml, "")).map { it.groupValues[1] }
            .filter { METHODNAME.find(it)?.groupValues?.get(1)?.trim() == name }
            .map { buildSignature(name, it) }
            .toList()
        if (signatures.isEmpty()) return null

        return PhpFunctionDoc(
            name = name,
            summary = summary,
            signature = signatures.joinToString("\n"),
            extension = extension,
            deprecation = deprecationOf(name, xml),
        )
    }

    private fun deprecationOf(name: String, xml: String): PhpDeprecation? {
        val attribute = DEPRECATED_ATTRIBUTE.find(xml)?.groupValues?.get(1)
        val since = DEPRECATED_WARNING.find(xml)?.destructured?.let { (major, minor) -> "$major.$minor" }
            ?: attribute?.let { SINCE.find(it)?.groupValues?.get(1) }
            ?: return MBREGEX_DEPRECATION.takeIf { MBREGEX_FUNCTION.matches(name) }

        val advice = attribute?.let { MESSAGE.find(it)?.groupValues?.get(2) }
        return PhpDeprecation(since, advice?.let { plainText(it).replace("\\\\", "\\") })
    }

    private fun buildSignature(name: String, synopsis: String): String {
        val params = METHODPARAM.findAll(synopsis).mapNotNull { match ->
            val attributes = match.groupValues[1]
            val body = match.groupValues[2]
            val parameter = PARAMETER.find(body)?.groupValues?.get(1)?.let(::stripTags)?.trim()
            if (parameter.isNullOrEmpty()) return@mapNotNull null
            when {
                attributes.contains("rep=\"repeat\"") -> "& $parameter"
                attributes.contains("choice=\"opt\"") -> "[$parameter]"
                else -> parameter
            }
        }.toList()

        return if (params.isEmpty()) "(php/$name)" else "(php/$name ${params.joinToString(" ")})"
    }

    private fun stripTags(text: String): String = TAG.replace(text, "")

    // DocBook type/keyword entities (&array;, &true;, &null;, ...) expand to their own name; the doc-en
    // DTD is not loaded, so resolve them to that name. Runs after the standard entities so a decoded
    // `&amp;` is a bare ampersand by the time this sees the text.
    private val CUSTOM_ENTITY = Regex("&([A-Za-z][\\w.:-]*);")

    /** Tag-stripped, whitespace-collapsed, with the XML and DocBook entities that appear in prose decoded. */
    private fun plainText(raw: String): String =
        WHITESPACE.replace(stripTags(raw), " ").trim()
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#039;", "'")
            .replace(CUSTOM_ENTITY) { it.groupValues[1] }
}
