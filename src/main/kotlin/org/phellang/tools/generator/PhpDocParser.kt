package org.phellang.tools.generator

import org.phellang.tools.model.PhpDeprecation
import org.phellang.tools.model.PhpDocPage
import org.phellang.tools.model.PhpFunctionDoc

/**
 * Extracts the [PhpFunctionDoc]s from php/doc-en function and method pages.
 *
 * The DocBook files reference external DTD entities (`&reftitle.description;`, `&true;`, ...) that a
 * validating XML parser chokes on, and those live in the description/examples sections we do not need.
 * So this pulls the three self-contained pieces near the top of the file by pattern:
 * `<refname>` (the function name), `<refpurpose>` (the summary), and each `<methodsynopsis>` of the
 * function itself (the parameter lists). No DTD, no entity resolution.
 *
 * A method's page also documents the function that does the same (`DateTime::add` and `date_add`). An alias
 * has a page that only names its function or method, which gives it the summary and the parameter lists.
 */
object PhpDocParser {

    private val PAGE_ID = Regex("<refentry\\b[^>]*\\bxml:id=\"([^\"]+)\"")
    private val REFNAME = Regex("<refname>(.*?)</refname>", RegexOption.DOT_MATCHES_ALL)
    private val REFPURPOSE = Regex("<refpurpose>(.*?)</refpurpose>", RegexOption.DOT_MATCHES_ALL)
    private val ALIAS_OF = Regex("^\\s*&Alias;(.*)", RegexOption.DOT_MATCHES_ALL)
    private val METHODSYNOPSIS = Regex("<methodsynopsis\\b[^>]*>(.*?)</methodsynopsis>", RegexOption.DOT_MATCHES_ALL)
    private val REMOVED_FORM = Regex(
        "<simpara>[^<]*removed as of[^<]*</simpara>\\s*<methodsynopsis\\b.*?</methodsynopsis>",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val METHODNAME = Regex("<methodname\\b[^>]*>(.*?)</methodname>", RegexOption.DOT_MATCHES_ALL)
    private val STATIC = Regex("<modifier>static</modifier>")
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

    /** The functions of [pages]. A function's own page wins over a method's, and both win over an alias page. */
    fun parse(pages: List<PhpDocPage>): List<PhpFunctionDoc> {
        val documented = pages.mapNotNull(::parseFunction).sortedBy { it.page != null }
        val pageByName = HashMap<String, PhpDocPage>()
        pages.forEach { page -> namesOn(page).forEach { pageByName.putIfAbsent(it, page) } }

        return (documented + pages.mapNotNull { parseAlias(it, pageByName) }).distinctBy { it.name }
    }

    private fun parseFunction(page: PhpDocPage): PhpFunctionDoc? {
        val name = functionOn(page) ?: return null
        val summary = plainText(purposeOf(page))
        if (summary.isBlank()) return null

        val signatures = synopsesOf(name, page).map { buildSignature(name, parametersOf(it)) }
        if (signatures.isEmpty()) return null

        return PhpFunctionDoc(
            name = name,
            summary = summary,
            signature = signatures.joinToString("\n"),
            extension = page.extension,
            deprecation = deprecationOf(name, page.xml),
            page = PAGE_ID.find(page.xml)?.groupValues?.get(1)?.takeUnless { it.startsWith("function.") },
        )
    }

    private fun parseAlias(page: PhpDocPage, pageByName: Map<String, PhpDocPage>): PhpFunctionDoc? {
        val name = functionOn(page) ?: return null
        val target = ALIAS_OF.find(purposeOf(page))?.groupValues?.get(1)?.let(::stripTags)?.trim() ?: return null
        val targetPage = pageByName[target] ?: return null

        val signatures = synopsesOf(target, targetPage).map { synopsis ->
            val onObject = "::" in target && !STATIC.containsMatchIn(synopsis)
            buildSignature(name, listOfNotNull("object".takeIf { onObject }) + parametersOf(synopsis))
        }
        if (signatures.isEmpty()) return null

        return PhpFunctionDoc(
            name = name,
            summary = "Alias of $target(): ${plainText(purposeOf(targetPage))}",
            signature = signatures.joinToString("\n"),
            extension = page.extension,
            deprecation = deprecationOf(name, page.xml)?.copy(replacement = target.takeUnless { "::" in it }),
        )
    }

    private fun namesOn(page: PhpDocPage): List<String> =
        REFNAME.findAll(page.xml).map { stripTags(it.groupValues[1]).trim() }.toList()

    private fun functionOn(page: PhpDocPage): String? =
        namesOn(page).firstOrNull(FUNCTION_NAME::matches)
            ?.takeUnless { it in NOT_CALLABLE || REMOVED_FUNCTION.containsMatchIn(page.xml) }

    private fun purposeOf(page: PhpDocPage): String = REFPURPOSE.find(page.xml)?.groupValues?.get(1).orEmpty()

    // A page also gives the shape of a callback parameter as a synopsis, under another name.
    private fun synopsesOf(name: String, page: PhpDocPage): List<String> =
        METHODSYNOPSIS.findAll(REMOVED_FORM.replace(page.xml, "")).map { it.groupValues[1] }
            .filter { METHODNAME.find(it)?.groupValues?.get(1)?.trim() == name }
            .toList()

    private fun deprecationOf(name: String, xml: String): PhpDeprecation? {
        val attribute = DEPRECATED_ATTRIBUTE.find(xml)?.groupValues?.get(1)
        val since = DEPRECATED_WARNING.find(xml)?.destructured?.let { (major, minor) -> "$major.$minor" }
            ?: attribute?.let { SINCE.find(it)?.groupValues?.get(1) }
            ?: return MBREGEX_DEPRECATION.takeIf { MBREGEX_FUNCTION.matches(name) }

        val advice = attribute?.let { MESSAGE.find(it)?.groupValues?.get(2) }
        return PhpDeprecation(since, advice?.let { plainText(it).replace("\\\\", "\\") })
    }

    private fun parametersOf(synopsis: String): List<String> =
        METHODPARAM.findAll(synopsis).mapNotNull { match ->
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

    private fun buildSignature(name: String, parameters: List<String>): String =
        (listOf("php/$name") + parameters).joinToString(" ", "(", ")")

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
