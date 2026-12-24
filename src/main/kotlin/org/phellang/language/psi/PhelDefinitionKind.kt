package org.phellang.language.psi

import org.phellang.registry.SymbolType

/** What a `def...` head declares, and the noun the IDE shows for it. `def-` is the same kind as `def`. */
enum class PhelDefinitionKind(val noun: String, val keywords: Set<String>) {
    VARIABLE("variable", SymbolType.VALUE.keywords),
    FUNCTION("function", SymbolType.FUNCTION.keywords),
    MACRO("macro", SymbolType.MACRO.keywords),
    STRUCT("struct", SymbolType.STRUCT.keywords),
    INTERFACE("interface", SymbolType.INTERFACE.keywords),
    EXCEPTION("exception", SymbolType.EXCEPTION.keywords),
    ENUM("enum", SymbolType.ENUM.keywords),
    PROTOCOL("protocol", SymbolType.PROTOCOL.keywords),
    RECORD("record", SymbolType.RECORD.keywords),
    TYPE("type", SymbolType.TYPE.keywords),
    MULTIMETHOD("multimethod", SymbolType.MULTIMETHOD.keywords),
    TEST("test", setOf("deftest", "defspec")),
    BENCHMARK("benchmark", setOf("defbench")),
    DECLARATION("declaration", setOf("declare"));

    val title: String get() = noun.replaceFirstChar(Char::uppercase)

    companion object {
        private val byKeyword: Map<String, PhelDefinitionKind> =
            entries.flatMap { kind -> kind.keywords.map { it to kind } }.toMap()

        /** The kind [keyword] declares, or null. `t/deftest` counts as `deftest`. */
        fun fromKeyword(keyword: String?): PhelDefinitionKind? = keyword?.let { byKeyword[it.substringAfterLast('/')] }

        val coveredKeywords: Set<String> = byKeyword.keys
    }
}
