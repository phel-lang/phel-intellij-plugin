package org.phellang.integration.navigation

import com.intellij.navigation.NavigationItem
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.fileEditor.FileEditorManager
import org.phellang.integration.PhelIntegrationTestCase

/** Navigate > Symbol. */
class PhelGotoSymbolTest : PhelIntegrationTestCase() {

    private fun found(pattern: String): List<NavigationItem> =
        myFixture.getGotoSymbolResults(pattern, false, null).map { it as NavigationItem }

    private fun namesFound(pattern: String): List<String?> = found(pattern).map { it.name }.sortedBy { it }

    fun testFindsDefinitionsByAPartOfTheName() {
        myFixture.addFileToProject("src/offers.phel", "(ns app.offers)\n(defn offered-fn [] 1)\n(def offered-val 2)\n")

        assertEquals(listOf("offered-fn", "offered-val"), namesFound("offered"))
        assertEquals(listOf("offered-val"), namesFound("offered-v"))
        assertEmpty(namesFound("definitely-not-defined"))
    }

    fun testLeavesOutAPrivateDefinition() {
        myFixture.addFileToProject("src/privacy.phel", "(ns app.privacy)\n(defn- privacy-hidden [] 1)\n(defn privacy-shown [] 2)\n")

        assertEquals(listOf("privacy-shown"), namesFound("privacy-"))
    }

    fun testShowsEachDefinitionOfASharedNameOnce() {
        myFixture.addFileToProject("src/dup-a.phel", "(ns app.dupa)\n(defn dup-fn [] 1)\n")
        myFixture.addFileToProject("src/dup-b.phel", "(ns app.dupb)\n(defn dup-fn [] 2)\n")

        val rows = found("dup-fn").mapNotNull { it.presentation }.map { "${it.presentableText} ${it.locationString}" }
        assertEquals(listOf("dup-fn app.dupa", "dup-fn app.dupb"), rows.sorted())
    }

    fun testLeadsToTheDefinitionAndNotToTheTopOfTheFile() {
        val file = myFixture.addFileToProject("src/offset.phel", "(ns app.offset)\n(defn offset-fn [] 1)\n")
        val item = found("offset-fn").single()

        assertTrue(item.canNavigateToSource())
        item.navigate(true)

        val editor = FileEditorManager.getInstance(project).selectedTextEditor!!
        assertEquals(file.virtualFile, editor.virtualFile)
        assertEquals(file.text.indexOf("offset-fn"), editor.caretModel.offset)
    }

    /** `->Person` has no text of its own: the name of the type is the place to go. */
    fun testLeadsToTheTypeThatAFunctionComesFrom() {
        val file = myFixture.addFileToProject("src/person.phel", "(ns app.person)\n(defrecord Person [name])\n")

        found("->Person").single { it.name == "->Person" }.navigate(true)

        assertEquals(file.text.indexOf("Person"), FileEditorManager.getInstance(project).selectedTextEditor!!.caretModel.offset)
    }

    fun testADefinitionThatIsGoneOpensNothing() {
        val file = myFixture.addFileToProject("src/gone.phel", "(ns app.gone)\n(defn gone-fn [] 1)\n").virtualFile
        val item = found("gone-fn").single()

        WriteAction.runAndWait<Throwable> { file.setBinaryContent("(ns app.gone)\n".toByteArray()) }
        item.navigate(true)

        assertFalse(FileEditorManager.getInstance(project).isFileOpen(file))
    }

    fun testADefinitionWhoseFileIsGoneOpensNothing() {
        val file = myFixture.addFileToProject("src/deleted.phel", "(ns app.deleted)\n(defn deleted-fn [] 1)\n").virtualFile
        val item = found("deleted-fn").single()

        WriteAction.runAndWait<Throwable> { file.delete(this) }

        assertFalse(item.canNavigate())
        item.navigate(true)
    }
}
