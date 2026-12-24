package org.phellang.registry

/** A function as a line of `registry/phel.tsv` or `registry/php.tsv`: its fields in a fixed order, with tabs between. */
object PhelRegistryLine {

    const val COLUMNS = "namespace, name, signature, completion priority, tail text, " +
        "deprecated since, replacement, advice, summary (HTML), example (HTML), page on php.net"

    private const val SEPARATOR = '\t'
    private const val FIRST_DOC_FIELD = 8

    /** What a field cannot hold as it is. The backslash comes first, as the others are written with one. */
    private val ESCAPES = mapOf("\\" to "\\\\", "\n" to "\\n", "\r" to "\\r", "\t" to "\\t")
    private val UNESCAPES = ESCAPES.entries.associate { (text, escape) -> escape to text }
    private val ESCAPE = Regex("""\\.""")

    fun write(function: PhelFunction, doc: PhelFunctionDoc): String = listOf(
        function.namespace,
        function.name,
        function.signature,
        function.priority.name,
        function.tailText,
        function.deprecation?.version,
        function.deprecation?.replacement,
        function.deprecation?.advice,
        doc.summary,
        doc.example,
        doc.phpPage,
    ).joinToString(SEPARATOR.toString()) { escape(it.orEmpty()) }

    fun readFunction(line: String): PhelFunction {
        val fields = line.split(SEPARATOR, limit = FIRST_DOC_FIELD + 1).take(FIRST_DOC_FIELD).map(::unescape)

        return PhelFunction(
            // There are few namespaces and many functions.
            namespace = fields[0].intern(),
            name = fields[1],
            signature = fields[2],
            priority = PhelCompletionPriority.valueOf(fields[3]),
            tailText = fields[4],
            deprecation = fields[5].ifEmpty { null }?.let { version ->
                DeprecationInfo(version, replacement = fields[6].ifEmpty { null }, advice = fields[7].ifEmpty { null })
            },
        )
    }

    fun readDoc(line: String): PhelFunctionDoc {
        val (summary, example, phpPage) = line.split(SEPARATOR).drop(FIRST_DOC_FIELD).map(::unescape)

        return PhelFunctionDoc(summary, example.ifEmpty { null }, phpPage.ifEmpty { null })
    }

    /** What the line of [function] starts with, and no other line. */
    fun startOf(function: PhelFunction): String =
        listOf(function.namespace, function.name).joinToString("") { escape(it) + SEPARATOR }

    private fun escape(field: String): String =
        ESCAPES.entries.fold(field) { result, (text, escape) -> result.replace(text, escape) }

    private fun unescape(field: String): String =
        if ('\\' in field) ESCAPE.replace(field) { UNESCAPES.getValue(it.value) } else field
}
