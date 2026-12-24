package org.phellang.unit.annotator.analyzers

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.phellang.annotator.analyzers.PhelSymbolPositionAnalyzer

class PhelSymbolPositionAnalyzerSimpleTest {

    @ParameterizedTest
    @CsvSource(
        "'namespace\\symbol', true",
        "'core\\map', true",
        "'phel\\str', true",
        "'my-ns\\func', true",
        "'a\\b\\c', true",
        "'complex\\nested\\namespace\\symbol', true",
        "'a\\b\\c\\d\\e', true",
        "'my_namespace\\symbol', true",
        "'ns-1\\func-2', true",
        "'double\\backslash', true",
        "'测试\\symbol', true",
        "'тест\\функция', true",
        "'テスト\\シンボル', true",
        "'emoji😀\\test', true"
    )
    fun `hasNamespacePrefix should return true for valid namespace prefixes`(text: String, expected: Boolean) {
        assertEquals(expected, PhelSymbolPositionAnalyzer.hasNamespacePrefix(text))
    }

    @ParameterizedTest
    @ValueSource(strings = ["\\symbol", "symbol\\", "symbol", "no-namespace", "", " ", "\\", "\\\\"])
    fun `hasNamespacePrefix should return false for invalid namespace prefixes`(text: String) {
        assertFalse(PhelSymbolPositionAnalyzer.hasNamespacePrefix(text))
    }
}
