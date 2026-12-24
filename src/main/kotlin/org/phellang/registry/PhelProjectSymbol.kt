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
    /** Where the defined name starts in [file]. */
    val nameOffset: Int = 0,
) {
    val qualifiedName: String get() = "$shortNamespace/$name"
}

/**
 * What an indexed project symbol is. `PhelDefinitionKind` and `PhelSpecialForms` derive their keywords from here.
 *
 * `declare`, `deftest`, `defspec` and `defbench` are left out. A `declare` is a forward reference whose
 * real definition follows, and the others name entry points that other namespaces do not call by name.
 */
enum class SymbolType(
    /** The spelling shown to the user. */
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

        val definingKeywords: Set<String> = keywordMap.keys
    }
}
