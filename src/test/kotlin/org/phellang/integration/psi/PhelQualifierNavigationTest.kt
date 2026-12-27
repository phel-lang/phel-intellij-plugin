package org.phellang.integration.psi

import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.psi.PsiElement
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.testFramework.PlatformTestUtil
import org.phellang.integration.PhelIntegrationTestCase

/** Where the part of a name before the `/` leads to. */
class PhelQualifierNavigationTest : PhelIntegrationTestCase() {

    fun testAnAliasLeadsToItsRequire() {
        for (spec in listOf("app.util :as u", "[app.util :as u]")) {
            for (use in listOf("(<caret>u/run 1)", "u<caret>/run", "'<caret>u/run", "::<caret>u/key", "'::<caret>u/key")) {
                assertEquals("$spec $use", "u in caller.phel", targetIn("(ns app.main (:require $spec))\n$use\n"))
            }
        }
    }

    fun testTheAliasOfAnotherFileOfTheNamespace() {
        myFixture.addFileToProject("src/main.phel", "(ns app.main (:require app.util :as u))\n")

        assertEquals("u in main.phel", targetIn("(in-ns app.main)\n(<caret>u/run 1)\n"))
    }

    fun testTheNameOfANamespaceLeadsToItsDeclaration() {
        myFixture.addFileToProject("src/util.phel", "(ns #_old.util app.util)\n(defn run [x] x)\n")

        for (use in listOf("(<caret>util/run 1)", "(app.<caret>util/run 1)", "(app\\<caret>util/run 1)", "::<caret>util/key")) {
            assertEquals(use, "app.util in util.phel", targetIn("(ns app.main (:require app.util))\n$use\n"))
        }
        assertEquals("app.util in util.phel", targetIn("(ns app.main)\n(<caret>app.util/run 1)\n"))
        assertEquals("app.util in util.phel", targetIn("(ns app.main (:require app.util :as u))\n(<caret>app.util/run 1)\n"))
    }

    fun testAClojureNameLeadsToThePhelNamespace() {
        withExcludedPhelFile("string.phel", "(ns phel.string)\n(defn join [] 1)\n") {
            for (use in listOf("(<caret>string/join [])", "(<caret>clojure.string/join [])")) {
                assertEquals(use, "phel.string in string.phel", targetIn("(ns app.main (:require clojure.string))\n$use\n"))
            }
        }
    }

    fun testWhatIsNoNamespaceLeadsNowhere() {
        myFixture.addFileToProject("src/util.phel", "(ns app.util)\n(defn run [x] x)\n")

        for (use in listOf(
            "(<caret>php/strlen \"a\")", "(<caret>DateTime/createFromFormat 1)", "(<caret>\\DateTime/createFromFormat 1)",
            "(let [{:keys [<caret>u/id]} {}] id)", ":<caret>u/key", "::<caret>key", "(<caret>other/run 1)", "::<caret>other/key",
            // The alias takes the place of the last part.
            "(<caret>util/run 1)",
            // A keyword needs the alias.
            "::<caret>app.util/key",
        )) {
            assertNull(use, targetIn("(ns app.main (:require app.util :as u app.php))\n$use\n"))
        }
    }

    fun testGoToDeclarationJumpsToTheAliasOrTheNamespace() {
        val util = myFixture.addFileToProject("src/util.phel", "(ns app.util)\n").virtualFile

        goToDeclarationIn("(ns app.main (:require app.util :as u))\n(<caret>u/run 1)\n")
        assertEquals(myFixture.file.text.indexOf("u))"), myFixture.caretOffset)

        goToDeclarationIn("(ns app.main)\n(<caret>app.util/run 1)\n")
        assertEquals(listOf(util), FileEditorManager.getInstance(project).selectedFiles.toList())
    }

    fun testGoToDeclarationJumpsToANameOfAnotherFile() {
        myFixture.addFileToProject("src/util.phel", "(ns app.util)\n(defn run [x] x)\n(defn walk [y] y)\n(defn stop [z] z)\n")

        for ((code, target) in mapOf(
            "(ns app.main (:require app.util :as u))\n(u/r<caret>un 1)\n" to "run [x] x)",
            "(ns app.main (:require app.util :refer [walk]))\n(w<caret>alk 1)\n" to "walk [y] y)",
            "(in-ns app.util)\n(s<caret>top 1)\n" to "stop [z] z)",
        )) {
            goToDeclarationIn(code)

            assertEquals(code, "util.phel: $target", openedAtCaret())
        }
    }

    fun testGoToDeclarationJumpsToAFunctionOfCore() {
        withExcludedPhelFile("core.phel", "(ns phel.core)\n(defn map [f xs] xs)\n") {
            goToDeclarationIn("(ns app.main)\n(m<caret>ap inc [1])\n")

            assertEquals("core.phel: map [f xs] xs)", openedAtCaret())
        }
    }

    fun testTheUsagesOfAnAlias() {
        myFixture.addFileToProject("src/other.phel", "(in-ns app.main)\n(u/run 1)\n")
        myFixture.addFileToProject("src/stranger.phel", "(ns app.stranger (:require app.util :as u))\n(u/run 1)\n")
        val alias = elementAtCaretOf("(ns app.main (:require app.util :as <caret>u))\n(u/run ::u/key)\n(def u 1)\n")

        assertEquals(listOf("caller.phel: ::u/key", "caller.phel: u/run", "other.phel: u/run"), usagesOf(alias))
    }

    fun testTheUsagesOfANamespace() {
        myFixture.addFileToProject("src/a.phel", "(ns app.a (:require app.util))\n(util/run (app.util/run ::util/key))\n")
        myFixture.addFileToProject("src/b.phel", "(ns app.b (:require lib.util))\n(util/run 1)\n")
        myFixture.addFileToProject("src/c.phel", "(in-ns app.util)\n(run 1)\n")
        val namespace = elementAtCaretOf("(ns <caret>app.util)\n(defn run [x] x)\n")

        assertEquals(
            listOf("a.phel: ::util/key", "a.phel: app.util", "a.phel: app.util/run", "a.phel: util/run", "c.phel: app.util"),
            usagesOf(namespace).filterNot { it.startsWith("caller.phel") },
        )
    }

    /** What the name at the caret leads to, and the file that has it, or null. */
    private fun targetIn(code: String): String? {
        configure(code)

        return myFixture.getReferenceAtCaretPosition()?.resolve()?.let { "${it.text} in ${it.containingFile.name}" }
    }

    private fun goToDeclarationIn(code: String) {
        configure(code)

        myFixture.performEditorAction(IdeActions.ACTION_GOTO_DECLARATION)
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
    }

    /** The file that is open now, and the rest of the line behind the caret. */
    private fun openedAtCaret(): String {
        val editor = FileEditorManager.getInstance(project).selectedTextEditor!!
        val rest = editor.document.text.substring(editor.caretModel.offset).substringBefore('\n')

        return "${editor.virtualFile!!.name}: $rest"
    }

    private fun elementAtCaretOf(code: String): PsiElement {
        configure(code)

        return myFixture.elementAtCaret
    }

    private fun configure(code: String) {
        myFixture.configureByText("caller.phel", code)
    }

    private fun usagesOf(element: PsiElement): List<String> =
        ReferencesSearch.search(element).findAll().map { "${it.element.containingFile.name}: ${it.element.text}" }.sorted()
}
