package org.phellang.integration.editor

import com.intellij.icons.AllIcons
import com.intellij.ide.DataManager
import com.intellij.ide.impl.HeadlessDataManager
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.util.OpenSourceUtil
import org.phellang.editor.structure.PhelStructureViewElement
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.files.PhelFile
import javax.swing.Icon

class PhelStructureViewTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun nodesOf(source: String): List<Pair<String?, Icon?>> {
        val file = myFixture.configureByText("structure${fileIndex++}.phel", source) as PhelFile

        return PhelStructureViewElement(file).children.map { it.presentation.presentableText to it.presentation.getIcon(false) }
    }

    private fun namesOf(source: String): List<String?> = nodesOf(source).map { it.first }

    fun testListsTheDefinitionsOfTheFileInOrder() {
        val source = "(ns app.main)\n(def limit 10)\n(defn area [r] (* r (inc limit)))\n(defrecord Point [x y])\n"
        myFixture.configureByText("shapes.phel", source)

        myFixture.testStructureView { view ->
            PlatformTestUtil.expandAll(view.tree)
            PlatformTestUtil.assertTreeEqual(view.tree, "-shapes.phel\n app.main\n limit\n area\n Point\n")
        }
    }

    fun testSortsTheDefinitionsByName() {
        myFixture.configureByText("shapes.phel", "(def limit 10)\n(defn area [r] r)\n(def Zero 0)\n")

        myFixture.testStructureView { view ->
            view.setActionActive(Sorter.ALPHA_SORTER.name, true)
            PlatformTestUtil.expandAll(view.tree)
            PlatformTestUtil.assertTreeEqual(view.tree, "-shapes.phel\n area\n limit\n Zero\n")
        }
    }

    fun testADoubleClickLeadsToTheDefinition() {
        // Without this a test gets no data from the tree.
        HeadlessDataManager.fallbackToProductionDataManager(testRootDisposable)
        myFixture.configureByText("shapes.phel", "(def limit 10)\n(defn area [r] r)\n")

        myFixture.testStructureView { view ->
            PlatformTestUtil.expandAll(view.tree)
            view.tree.selectionPath = view.tree.getPathForRow(2)
            OpenSourceUtil.openSourcesFrom(DataManager.getInstance().getDataContext(view.tree), true)
        }

        // The IDE goes there in the background from 2026.3 on.
        val definition = myFixture.file.text.indexOf("(defn area")
        PlatformTestUtil.waitWithEventsDispatching(
            "The caret is not at the definition", { myFixture.editor.caretModel.offset == definition }, 5,
        )
    }

    fun testListsEveryFormThatDefinesAName() {
        for (form in PhelSpecialForms.NAME_DECLARING) {
            assertEquals(form, listOf("zebra"), namesOf("($form zebra)"))
        }
    }

    fun testAKindHasTheIconOfItsClosestRelative() {
        val icons = mapOf(
            "defonce" to AllIcons.Nodes.Field,
            "deftrace" to AllIcons.Nodes.Function,
            "defmulti" to AllIcons.Nodes.Function,
            "defrecord" to AllIcons.Nodes.Class,
            "deftype" to AllIcons.Nodes.Class,
            "defenum" to AllIcons.Nodes.Class,
            "defprotocol" to AllIcons.Nodes.Interface,
            "defspec" to AllIcons.Nodes.Test,
            "defbench" to AllIcons.Nodes.Test,
        )

        for ((form, icon) in icons) assertSame(form, icon, nodesOf("($form zebra)").single().second)
    }

    fun testADefinitionWithoutANameYetShowsItsKeyword() {
        assertEquals(listOf("defrecord"), namesOf("(defrecord)"))
    }

    fun testWhatDefinesNothingIsNotListed() {
        val sources = listOf(
            "(println zebra)", "(let [zebra 1] zebra)", "(defmethod zebra :small [x] x)", "(do (def zebra 1))",
            "#_(def zebra 1)", "'(def zebra 1)", "[def zebra]", "",
        )

        for (source in sources) assertEquals(source, emptyList<String>(), namesOf(source))
    }

    fun testADiscardedNameOrATagIsNotTheNameOfTheDefinition() {
        assertEquals(listOf("fresh"), namesOf("(defn #_stale fresh [x] x)"))
        assertEquals(listOf("build"), namesOf("(defn ^map build [] {})"))
    }
}
