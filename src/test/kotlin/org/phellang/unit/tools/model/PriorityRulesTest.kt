package org.phellang.unit.tools.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelCompletionPriority.ARITHMETIC_FUNCTIONS
import org.phellang.registry.PhelCompletionPriority.COLLECTION_FUNCTIONS
import org.phellang.registry.PhelCompletionPriority.CONTROL_FLOW
import org.phellang.registry.PhelCompletionPriority.CORE_FUNCTIONS
import org.phellang.registry.PhelCompletionPriority.DEPRECATED_FUNCTIONS
import org.phellang.registry.PhelCompletionPriority.MACROS
import org.phellang.registry.PhelCompletionPriority.PREDICATE_FUNCTIONS
import org.phellang.registry.PhelCompletionPriority.SPECIAL_FORMS
import org.phellang.registry.PhelCompletionPriority.STRING_FUNCTIONS
import org.phellang.tools.model.ApiFunction
import org.phellang.tools.model.ApiFunctionMeta
import org.phellang.tools.model.PriorityRules

class PriorityRulesTest {

    private fun priorityOf(
        namespace: String, name: String, deprecated: String? = null, macro: Boolean? = null,
    ): PhelCompletionPriority = PriorityRules.determinePriority(
        ApiFunction(
            namespace = namespace,
            name = name,
            description = "",
            signatures = emptyList(),
            githubUrl = "",
            meta = ApiFunctionMeta(deprecated = deprecated, macro = macro),
        )
    )

    @Test
    fun `the kind of a function decides, in this order`() {
        assertEquals(DEPRECATED_FUNCTIONS, priorityOf("core", "empty?", deprecated = "1.0", macro = true))
        assertEquals(MACROS, priorityOf("core", "empty?", macro = true))
        assertEquals(PREDICATE_FUNCTIONS, priorityOf("test", "test/passed?"))
        assertEquals(ARITHMETIC_FUNCTIONS, priorityOf("core", "+"))
        assertEquals(SPECIAL_FORMS, priorityOf("core", "let"))
        assertEquals(CONTROL_FLOW, priorityOf("core", "if"))
    }

    @Test
    fun `a form of the php namespace is known by its whole name`() {
        assertEquals(SPECIAL_FORMS, priorityOf("php", "php/aget"))
    }

    @Test
    fun `the collection functions are those of core`() {
        assertEquals(COLLECTION_FUNCTIONS, priorityOf("core", "map"))
        assertEquals(COLLECTION_FUNCTIONS, priorityOf("core", "core/map"))
        assertEquals(CORE_FUNCTIONS, priorityOf("custom", "map"))
    }

    @Test
    fun `any other function has the priority of its namespace`() {
        assertEquals(STRING_FUNCTIONS, priorityOf("string", "string/join"))
        assertEquals(CORE_FUNCTIONS, priorityOf("unknown", "unknown/func"))
    }
}
