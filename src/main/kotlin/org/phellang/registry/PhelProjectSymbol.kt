package org.phellang.registry

import com.intellij.openapi.vfs.VirtualFile

data class PhelProjectSymbol(
    val namespace: String,
    val shortNamespace: String,
    val name: String,
    val signature: String,
    val type: SymbolType,
    val file: VirtualFile,
    val docstring: String? = null,
    val arities: List<PhelArity>,
    /**
     * Offset of the defined name within [file], for navigating straight to the definition.
     *
     * Kept current by the same PSI listener that rebuilds the rest of the entry, so it does not
     * drift as the file is edited. A stale value would still open the right file, only at the wrong
     * line, which is why nothing downstream treats it as authoritative.
     */
    val nameOffset: Int = 0,
) {
    val qualifiedName: String get() = "$shortNamespace/$name"
}

/**
 * What an indexed project symbol is.
 *
 * The one list of these keywords: `PhelDefinitionKind` and `PhelSpecialForms` derive theirs from it.
 *
 * `declare`, `deftest`, `defspec` and `defbench` are left out. A `declare` is a forward reference whose
 * real definition follows, and the others name entry points that other namespaces do not call by name.
 */
enum class SymbolType(
    /** The canonical public spelling, shown wherever a single keyword is rendered. */
    val primaryKeyword: String,
    val keywords: Set<String>,
) {
    FUNCTION("defn", setOf("defn", "defn-", "deftrace")),
    VALUE("def", setOf("def", "def-", "defonce")),
    MACRO("defmacro", setOf("defmacro", "defmacro-")),
    STRUCT("defstruct", setOf("defstruct", "defstruct*")),
    INTERFACE("definterface", setOf("definterface", "definterface*")),
    EXCEPTION("defexception", setOf("defexception", "defexception*")),
    ENUM("defenum", setOf("defenum")),
    PROTOCOL("defprotocol", setOf("defprotocol")),
    RECORD("defrecord", setOf("defrecord")),
    TYPE("deftype", setOf("deftype")),
    MULTIMETHOD("defmulti", setOf("defmulti"));

    companion object {
        private val keywordMap: Map<String, SymbolType> =
            entries.flatMap { type -> type.keywords.map { it to type } }.toMap()

        fun fromKeyword(keyword: String): SymbolType? = keywordMap[keyword]

        /** All keywords that define an indexable symbol. */
        val definingKeywords: Set<String> = keywordMap.keys
    }
}
