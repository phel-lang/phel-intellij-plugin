package org.phellang.integration.language

import com.intellij.psi.search.PsiTodoSearchHelper
import org.phellang.integration.PhelIntegrationTestCase

class PhelTodoIndexPatternBuilderTest : PhelIntegrationTestCase() {

    private fun todosIn(source: String): List<String> {
        val file = myFixture.configureByText("todo.phel", source)

        return PsiTodoSearchHelper.getInstance(project)
            .findTodoItems(file)
            .map { file.text.substring(it.textRange.startOffset, it.textRange.endOffset) }
    }

    fun testFindsATodoInALineComment() {
        val todos = todosIn("(ns app\\m)\n; TODO tidy this up\n(defn f [] 1)\n")

        assertEquals(listOf("TODO tidy this up"), todos)
    }

    fun testFindsAFixme() {
        val todos = todosIn("(ns app\\m)\n; FIXME broken on empty input\n(defn f [] 1)\n")

        assertEquals(listOf("FIXME broken on empty input"), todos)
    }

    fun testFindsATrailingTodoAfterCode() {
        val todos = todosIn("(ns app\\m)\n(defn f [] 1) ; TODO memoize\n")

        assertEquals(listOf("TODO memoize"), todos)
    }

    /** Compared as a set: `findTodoItems` does not return document order. */
    fun testFindsEveryTodoInAFile() {
        val todos = todosIn("(ns app\\m)\n; TODO first\n(defn f [] 1)\n; TODO second\n")

        assertEquals(setOf("TODO first", "TODO second"), todos.toSet())
    }

    fun testIgnoresACommentWithNoPattern() {
        assertEmpty(todosIn("(ns app\\m)\n; just explaining the next form\n(defn f [] 1)\n"))
    }

    fun testIgnoresTodoInAString() {
        assertEmpty(todosIn("(ns app\\m)\n(defn f [] \"TODO not a comment\")\n"))
    }

    /** The `#_` token is only the marker: what it discards is code, not a note. */
    fun testIgnoresATodoInsideADiscardedForm() {
        assertEmpty(todosIn("(ns app\\m)\n(list #_(def TODO 1) 2)\n"))
    }
}
