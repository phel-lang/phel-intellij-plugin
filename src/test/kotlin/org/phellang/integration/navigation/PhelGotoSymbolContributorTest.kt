package org.phellang.integration.navigation

import com.intellij.navigation.NavigationItem
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.CommonProcessors
import com.intellij.util.indexing.FindSymbolParameters
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.navigation.PhelGotoSymbolContributor

class PhelGotoSymbolContributorTest : PhelIntegrationTestCase() {

    private val contributor = PhelGotoSymbolContributor()

    private fun names(): List<String> {
        val collector = CommonProcessors.CollectProcessor<String>()
        contributor.processNames(collector, GlobalSearchScope.allScope(project), null)
        return collector.results.toList()
    }

    private fun itemsNamed(name: String): List<NavigationItem> {
        val collector = CommonProcessors.CollectProcessor<NavigationItem>()
        contributor.processElementsWithName(
            name,
            collector,
            FindSymbolParameters.simple(project, true),
        )
        return collector.results.toList()
    }

    fun testOffersEveryIndexedDefinition() {
        myFixture.addFileToProject("src/offers.phel", "(ns app\\offers)\n(defn offered-fn [] 1)\n(def offered-val 2)\n")

        val offered = names().filter { it.startsWith("offered-") }

        assertEquals(listOf("offered-fn", "offered-val"), offered.sorted())
    }

    fun testFindsADefinitionByName() {
        myFixture.addFileToProject("src/found.phel", "(ns app\\found)\n(defn found-fn [] 1)\n")

        val items = itemsNamed("found-fn")

        assertEquals(1, items.size)
        assertEquals("found-fn", items.single().name)
    }

    fun testNavigatesToTheDefinitionNotTheTopOfTheFile() {
        val file = myFixture.addFileToProject("src/offset.phel", "(ns app\\offset)\n(defn offset-fn [] 1)\n")

        itemsNamed("offset-fn").single().navigate(true)

        val editor = FileEditorManager.getInstance(project).selectedTextEditor!!
        assertEquals(file.virtualFile, editor.virtualFile)
        assertEquals(file.text.indexOf("offset-fn"), editor.caretModel.offset)
    }

    /** `->Person` has no text of its own: the name of the type is the place to go. */
    fun testNavigatesToTheTypeThatAFunctionComesFrom() {
        val file = myFixture.addFileToProject("src/person.phel", "(ns app.person)\n(defrecord Person [name])\n")

        itemsNamed("->Person").single().navigate(true)

        assertEquals(file.text.indexOf("Person"), FileEditorManager.getInstance(project).selectedTextEditor!!.caretModel.offset)
    }

    fun testADefinitionThatIsGoneOpensNothing() {
        val file = myFixture.addFileToProject("src/gone.phel", "(ns app.gone)\n(defn gone-fn [] 1)\n").virtualFile
        val item = itemsNamed("gone-fn").single()

        WriteAction.runAndWait<Throwable> { file.setBinaryContent("(ns app.gone)\n".toByteArray()) }
        item.navigate(true)

        assertFalse(FileEditorManager.getInstance(project).isFileOpen(file))
    }

    fun testADefinitionWhoseFileIsGoneOpensNothing() {
        val file = myFixture.addFileToProject("src/deleted.phel", "(ns app.deleted)\n(defn deleted-fn [] 1)\n").virtualFile
        val item = itemsNamed("deleted-fn").single()

        WriteAction.runAndWait<Throwable> { file.delete(this) }

        assertFalse(item.canNavigate())
        item.navigate(true)
    }

    fun testKeepsBothDefinitionsOfASharedName() {
        myFixture.addFileToProject("src/dup-a.phel", "(ns app\\dupa)\n(defn dup-fn [] 1)\n")
        myFixture.addFileToProject("src/dup-b.phel", "(ns app\\dupb)\n(defn dup-fn [] 2)\n")

        val items = itemsNamed("dup-fn")

        assertEquals(2, items.size)
        assertEquals(
            listOf("app\\dupa", "app\\dupb"),
            items.mapNotNull { it.presentation?.locationString }.sorted(),
        )
    }

    fun testReturnsNothingForAnUnknownName() {
        myFixture.addFileToProject("src/unknown.phel", "(ns app\\unknown)\n(defn unknown-fn [] 1)\n")

        assertEmpty(itemsNamed("definitely-not-defined"))
    }

    fun testOmitsPrivateDefinitions() {
        myFixture.addFileToProject("src/privacy.phel", "(ns app\\privacy)\n(defn- privacy-hidden [] 1)\n(defn privacy-shown [] 2)\n")

        assertEquals(listOf("privacy-shown"), names().filter { it.startsWith("privacy-") })
    }

    fun testListsASharedNameOnlyOnce() {
        myFixture.addFileToProject("src/once-a.phel", "(ns app\\oncea)\n(defn once-fn [] 1)\n")
        myFixture.addFileToProject("src/once-b.phel", "(ns app\\onceb)\n(defn once-fn [] 2)\n")

        assertEquals(listOf("once-fn"), names().filter { it == "once-fn" })
    }

    fun testItemCanNavigate() {
        myFixture.addFileToProject("src/nav.phel", "(ns app\\nav)\n(defn nav-fn [] 1)\n")

        assertTrue(itemsNamed("nav-fn").single().canNavigateToSource())
    }
}
