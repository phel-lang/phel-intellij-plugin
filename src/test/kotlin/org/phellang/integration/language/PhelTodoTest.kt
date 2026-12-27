package org.phellang.integration.language

import com.intellij.psi.search.PsiTodoSearchHelper
import org.phellang.integration.PhelIntegrationTestCase

/** The notes that the TODO tool window lists. */
class PhelTodoTest : PhelIntegrationTestCase() {

    /** Without their order, which the platform does not promise. */
    private fun todosIn(source: String): Set<String> {
        val file = myFixture.configureByText("todo.phel", source)

        return PsiTodoSearchHelper.getInstance(project)
            .findTodoItems(file)
            .map { file.text.substring(it.textRange.startOffset, it.textRange.endOffset) }
            .toSet()
    }

    fun testFindsTheNotesInComments() {
        val todos = todosIn("(ns app\\m)\n; TODO first\n(defn f [] 1) ; TODO second\n")

        assertEquals(setOf("TODO first", "TODO second"), todos)
    }

    /** The file has a note too, because the IDE does not look into one that has none in its index. */
    fun testFindsNoneInCode() {
        val todos = todosIn("(ns app\\m)\n(def s \"TODO not a comment\") ; TODO a comment\n(list #_(def TODO 1) 2)\n")

        assertEquals(setOf("TODO a comment"), todos)
    }
}
