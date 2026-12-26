package org.phellang.integration.refactoring

import com.intellij.codeInsight.template.TemplateManager
import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.codeInsight.template.impl.TextExpression
import com.intellij.ide.scratch.ScratchRootType
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.application.impl.NonBlockingReadActionImpl
import com.intellij.openapi.util.registry.Registry
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.refactoring.BaseRefactoringProcessor.ConflictsInTestsException
import com.intellij.refactoring.rename.RenameDialog
import com.intellij.refactoring.rename.RenameRefactoringDialog
import com.intellij.refactoring.util.CommonRefactoringUtil.RefactoringErrorHintException
import com.intellij.testFramework.EditorTestUtil.CARET_TAG
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.ui.UiInterceptors
import com.intellij.ui.awt.RelativePoint
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.infrastructure.PhelLanguage
import org.phellang.language.psi.PhelSymbol

/** Shift+F6 as a user presses it: the name changes in the editor, and in the other files once Enter is pressed. */
class PhelInplaceRenameTest : PhelIntegrationTestCase() {

    private enum class Place { EDITOR, DIALOG, NOWHERE }

    /** What each dialog renames, and the new name it offers. */
    private val dialogs = ArrayList<Pair<String?, String>>()

    override fun setUp() {
        super.setUp()
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
        UiInterceptors.registerPersistent(testRootDisposable, object :
            UiInterceptors.PersistentUiInterceptor<RenameRefactoringDialog>(RenameRefactoringDialog::class.java) {
            override fun shouldIntercept(component: RenameRefactoringDialog): Boolean = true

            override fun doIntercept(component: RenameRefactoringDialog, owner: RelativePoint?) {
                component as RenameDialog
                dialogs += (component.psiElement as PhelSymbol).name to component.suggestedNames.first()
                component.close()
            }
        })
    }

    fun testTheUsesInTheFileChangeWhileYouType() {
        open("(ns app.main)\n(defn <caret>greet [x] x)\n[(greet 1) (app.main/greet 2)]\n")

        assertEquals(Place.EDITOR, pressShiftF6())
        myFixture.type("welcome")

        myFixture.checkResult("(ns app.main)\n(defn welcome<caret> [x] x)\n[(welcome 1) (app.main/welcome 2)]\n")
    }

    fun testADefinition() {
        val util = "(ns app.util)\n(defn greet [x] x)\n(greet 1)\n"
        val main = "(ns app.main (:require app.util :as u :refer [greet]))\n[(u/greet 1) (greet 2) (app.util/greet 3)]\n"

        for ((from, to) in listOf(
            util.replace("(greet", "(<caret>greet") to main,
            util.replace("defn greet", "defn gre<caret>et") to main,
            util to main.replace("u/greet", "u/greet<caret>"),
            util to main.replace("u/greet", "u/<caret>greet"),
            util to main.replace("[greet]", "[gr<caret>eet]"),
            util to main.replace("app.util/greet", "app.util/g<caret>reet"),
        )) {
            assertRenamed("welcome", from, to) { it.replace("greet", "welcome") }
        }
    }

    fun testADefinitionThatIsDeclaredFirst() {
        val source = "(ns app.main)\n(declare greet)\n(defn both [] (greet 1))\n(defn greet [x] x)\n"

        for (atCaret in listOf("(declare greet", "(greet", "(defn greet")) {
            assertRenamed("welcome", source.replace(atCaret, atCaret.replace("greet", "<caret>greet"))) {
                it.replace("greet", "welcome")
            }
        }
    }

    fun testARecordThatIsMadeWithADot() {
        val source = "(ns app.main)\n(defrecord Person [name])\n[(Person. 1) (Person 2)]\n"

        for (atCaret in listOf("(defrecord <caret>Person", "(<caret>Person.", "(Person<caret>.", "(Person.<caret>")) {
            assertRenamed("User", source.replace(atCaret.replace("<caret>", ""), atCaret)) { it.replace("Person", "User") }
        }
    }

    fun testALocal() {
        for (source in listOf(
            "(defn f [<caret>x] (let [y x] (+ x y)))",
            "(defn f [x] (let [y x] (+ <caret>x y)))",
            "(defn f [x] (let [y x<caret>] (+ x y)))",
            "(let [{:keys [a <caret>x]} {}] (println x))",
            "(let [[a & <caret>x] []] (println x))",
        )) {
            assertRenamed("size", "(ns app.main)\n$source\n") { it.replace("x", "size") }
        }
    }

    fun testANamespace() {
        val util = "(ns app.util)\n(defn run [x] x)\n(app.util/run 1)\n"
        val main = "(ns app.main (:require app.util))\n[(app.util/run 1) (util/run 2) ::util/key]\n"
        val rename = { text: String -> text.replace("app.util", "lib.tools").replace("util", "tools") }

        for ((from, to) in listOf(
            util.replace("(ns app", "(ns <caret>app") to main,
            util.replace("(app.util", "(app.<caret>util") to main,
            util to main.replace("require app.util", "require app.util<caret>"),
            util to main.replace("(app.util/", "(app.util<caret>/"),
        )) {
            assertRenamed("lib.tools", from, to, renamed = rename)
        }
    }

    fun testAnAlias() {
        val main = "(ns app.main (:require app.util :as u))\n[(u/run 1) ::u/key 'u/run]\n"

        for (source in listOf(
            main.replace(":as u", ":as <caret>u"),
            main.replace("(u/", "(<caret>u/"),
            main.replace("::u/", "::u<caret>/"),
        )) {
            assertRenamed("tools", source) { it.replace("u/", "tools/").replace(":as u", ":as tools") }
        }
    }

    fun testAKeyWithANamespace() {
        val source = "(ns app.main)\n(let [{:keys [user/id user/name]} {}] [id id name])\n"

        for (atCaret in listOf(
            source.replace("user/id", "user/<caret>id"),
            source.replace("user/id", "user/id<caret>"),
            source.replace("user/id", "us<caret>er/id"),
            source.replace("[id", "[<caret>id"),
        )) {
            assertRenamed("key", atCaret) { it.replace("id", "key") }
        }
    }

    fun testATypeAndTheFunctionsItDefines() {
        val source = "(ns app.main)\n(defrecord Person [name])\n[(->Person 1) (map->Person {}) (Person? 1) Person]\n"

        for (atCaret in listOf(
            source.replace("defrecord ", "defrecord <caret>"),
            source.replace("(->Person", "(->Per<caret>son"),
            source.replace("(->Person", "(<caret>->Person"),
            source.replace("(->Person", "(->Person<caret>"),
            source.replace("map->Person", "ma<caret>p->Person"),
            source.replace("Person?", "Person<caret>?"),
            source.replace("Person?", "<caret>Person?"),
        )) {
            assertRenamed("User", atCaret) { it.replace("Person", "User") }
        }
    }

    fun testANameThatIsAlsoAPartOfWhatStandsBesideIt() {
        val util = "(ns app.util)\n(defn u [x] x)\n"
        val main = "(ns app.main (:require app.util :as u))\n(u/u 1)\n"

        assertRenamed("key", "(ns app.main)\n(let [{:keys [id/<caret>id]} {}] (str id))\n") {
            it.replace("id/id", "id/key").replace("str id", "str key")
        }
        assertRenamed("tools", util, main.replace("(u/", "(<caret>u/")) {
            it.replace("(u/", "(tools/").replace(":as u", ":as tools")
        }
        assertRenamed("run", util, main.replace("(u/", "(u/<caret>")) {
            it.replace("(u/u", "(u/run").replace("defn u", "defn run")
        }
        assertRenamed("q", "(ns app.main)\n(defrecord p [x])\n[(->p 1) (map-><caret>p {}) (p? 1)]\n") {
            it.replace("->p", "->q").replace("p?", "q?").replace("defrecord p", "defrecord q")
        }
    }

    fun testTheFunctionsOfATypeChangeWhileYouType() {
        open("(ns app.main)\n(defrecord <caret>Person [name])\n[(->Person 1) (map->Person {}) (Person? 1) Person]\n")

        pressShiftF6()
        myFixture.type("User")

        myFixture.checkResult("(ns app.main)\n(defrecord User<caret> [name])\n[(->User 1) (map->User {}) (User? 1) User]\n")
    }

    fun testTheCaretStaysInTheNameWhenTheOldOneIsNotSelected() {
        for ((atCaret, typed) in listOf(
            "[(->Per<caret>son 1)]" to "[(->PerXson 1)]",
            "[(<caret>->Person 1)]" to "[(->XPerson 1)]",
            "[(ma<caret>p->Person 1)]" to "[(map->XPerson 1)]",
            "[(Person?<caret> 1)]" to "[(PersonX? 1)]",
        )) {
            open("(ns app.main)\n$atCaret\n(defrecord Person [name])\n")
            myFixture.editor.settings.isPreselectRename = false

            pressShiftF6()
            myFixture.type("X")

            assertEquals(typed, myFixture.editor.document.text.lines()[1])
        }
    }

    /** Typing there would change something else than the name: `util/run` has only a part of `app.util`. */
    fun testTheDialogOpensWhereTheNameIsWrittenInAnotherWay() {
        myFixture.addFileToProject("src/util.phel", "(ns app.util)\n(defn run [x] x)\n")

        for (use in listOf("(<caret>util/run 1)", "(util<caret>/run 1)", "::u<caret>til/key", "(app\\<caret>util/run 1)")) {
            val source = "(ns app.main (:require app.util))\n$use\n"
            open(source)

            assertEquals(use, Place.DIALOG, pressShiftF6())
            assertEquals(source.replace(CARET_TAG, ""), myFixture.file.text)
        }
    }

    /** The IDE has a limit for the places that change while you type. */
    fun testTheDialogOpensForANameWithVeryManyUses() {
        val uses = "(greet 1)\n".repeat(Registry.intValue("inplace.rename.segments.limit"))
        open("(ns app.main)\n(defn <caret>greet [x] x)\n$uses")

        assertEquals(Place.DIALOG, pressShiftF6())
        myFixture.checkResult("(ns app.main)\n(defn <caret>greet [x] x)\n$uses")

        // A live template is no such rename, although the caret is in a name there too.
        val template = TemplateManager.getInstance(project).createTemplate("", "", "(defn \$NAME$ [x] x)")
        template.addVariable("NAME", TextExpression("shout"), true)
        myFixture.editor.caretModel.moveToOffset(myFixture.file.textLength)
        TemplateManager.getInstance(project).startTemplate(myFixture.editor, template)

        assertEquals(Place.EDITOR, pressShiftF6())
    }

    fun testTheDialogOpensWhenTheSettingsSaySo() {
        open("(ns app.main)\n(defn <caret>greet [x] x)\n")
        myFixture.editor.settings.isVariableInplaceRenameEnabled = false

        assertEquals(Place.DIALOG, pressShiftF6())
    }

    fun testTheDialogOpensWhenPressedAgain() {
        val util = "(ns app.util)\n(defn greet [x] x)\n(defn shout [x] x)\n"
        val inUtil = myFixture.addFileToProject("src/util.phel", util)

        for ((atCaret, names) in listOf(
            "(defn <caret>run [x] x)\n(run 1)" to ("run" to "start"),
            "(let [{:keys [user/<caret>id]} {}] [id (->id)])\n(defrecord id [a])" to ("id" to "key"),
            "(<caret>u/greet 1)" to ("u" to "tools"),
            // From here on the typed name leads nowhere, or to another definition.
            "(u/gr<caret>eet 1)" to ("greet" to "welcome"),
            "(u/<caret>greet 1)" to ("greet" to "shout"),
            "(app.<caret>util/greet 1)" to ("app.util" to "lib.tools"),
        )) {
            val source = "(ns app.main (:require app.util :as u))\n$atCaret\n"
            open(source)

            assertEquals(atCaret, Place.EDITOR, pressShiftF6())
            myFixture.type(names.second)
            assertEquals(atCaret, Place.DIALOG, pressShiftF6())

            assertEquals(names, dialogs.last())
            assertEquals(source.replace(CARET_TAG, "") + util, myFixture.file.text + inUtil.text)
        }
    }

    fun testAnotherNameWaitsUntilTheRenameHasEnded() {
        open("(ns app.main)\n(defn <caret>greet [x] x)\n(defn shout [x] x)\n")
        pressShiftF6()
        myFixture.type("welcome")

        myFixture.editor.caretModel.moveToOffset(myFixture.editor.document.text.indexOf("shout"))
        val hint = runCatching { pressShiftF6() }.exceptionOrNull()

        assertTrue("$hint", hint is RefactoringErrorHintException)
        myFixture.checkResult("(ns app.main)\n(defn welcome [x] x)\n(defn <caret>shout [x] x)\n")
    }

    fun testTheDialogOpensForANameOfALibrary() {
        withExcludedPhelFile("string.phel", "(ns phel.string)\n(defn join [x] x)\n") {
            for (use in listOf("(s/<caret>join 1)", "(phel.string/<caret>join 1)", "(<caret>phel.string/join 1)")) {
                open("(ns app.main (:require phel.string :as s))\n$use\n")

                assertEquals(use, Place.DIALOG, pressShiftF6())
            }
        }
    }

    fun testTheDialogOpensInAScratchFile() {
        myFixture.addFileToProject("src/util.phel", "(ns app.util)\n(defn run [x] x)\n")
        val source = "(ns app.main (:require app.util :as u))\n(defn greet [x] x)\n[(u/run 1) (greet 2)]\n"
        val scratch = ScratchRootType.getInstance().createScratchFile(project, "try.phel", PhelLanguage, source)!!
        myFixture.openFileInEditor(scratch)

        for (name in listOf("run 1", "greet [", "greet 2", "u/")) {
            myFixture.editor.caretModel.moveToOffset(source.indexOf(name))

            assertEquals(name, Place.DIALOG, pressShiftF6())
        }
    }

    fun testEscapeBringsTheOldNameBack() {
        myFixture.addFileToProject("src/util.phel", "(ns app.util)\n(defn run [x] x)\n")

        for (body in listOf(
            "(defn <caret>greet [x] x)\n(greet 1)",
            "(let [{:keys [user/<caret>id]} {}] id)",
            "(let [{:keys [user/id]} {}] <caret>id)",
            "(let [{:keys [id/<caret>id]} {}] id)",
            "(defrecord p [])\n[(->p) (map-><caret>p {}) (p? 1)]",
            "(defrecord <caret>Person [])\n[(->Person) (Person? 1)]",
            "(defrecord Person [])\n[(-><caret>Person) (Person? 1)]",
            "[(<caret>app.util/run 1) (util/run 2) ::util/key]",
            "[(util/r<caret>un 1) (app.util/run 2)]",
        )) {
            val source = "(ns app.main (:require app.util))\n$body\n"
            open(source)

            assertEquals(body, Place.EDITOR, pressShiftF6())
            myFixture.type("other")
            assertFalse(body, source.replace(CARET_TAG, "") == myFixture.editor.document.text)
            pressEscape()

            assertEquals(source.replace(CARET_TAG, ""), myFixture.file.text)
        }
    }

    fun testANameThatIsNoneChangesNothing() {
        for (name in listOf("two words", "1st", ":key", "")) {
            val source = "(ns app.main)\n(defn <caret>greet [x] x)\n(greet 1)\n"
            open(source)

            pressShiftF6()
            if (name.isEmpty()) myFixture.type('\b') else myFixture.type(name)
            pressEnter()

            assertEquals(name, source.replace(CARET_TAG, ""), myFixture.file.text)
        }
    }

    /** In a test the platform throws where it would ask. */
    fun testItAsksBeforeANameThatIsTaken() {
        open("(ns config)\n(defn port [] 80)\n", "config.phel")

        for ((newName, source) in listOf(
            "s" to "(ns app.main (:require app.util :as u phel.string :as s))\n(<caret>u/run (s/trim \"a\"))\n",
            "config" to "(ns app.main (:require app.util :as u))\n[(<caret>u/run 1) (config/port)]\n",
            "count" to "(ns app.main)\n(defn <caret>size [xs] xs)\n[(size [1]) (count [2])]\n",
            "count" to "(ns app.main)\n(defn total [<caret>xs] (+ xs (count [2])))\n",
        )) {
            open(source)

            assertEquals(source, Place.EDITOR, pressShiftF6())
            myFixture.type(newName)
            val question = runCatching { pressEnter() }.exceptionOrNull()

            assertTrue("$source: $question", question is ConflictsInTestsException)
            assertEquals(source.replace(CARET_TAG, ""), myFixture.file.text)
        }
    }

    private fun open(source: String, name: String = "main.phel"): PsiFile = myFixture.configureByText(name, source)

    /** Renames what is at the caret in one of the [sources], and compares each with what [renamed] makes of it. */
    private fun assertRenamed(newName: String, vararg sources: String, renamed: (String) -> String) {
        // The file with the caret goes last, so that it is the one in the editor.
        val files = sources.sortedBy { CARET_TAG in it }.mapIndexed { i, source -> open(source, "file$i.phel") }
        val message = sources.single { CARET_TAG in it }

        assertEquals(message, Place.EDITOR, pressShiftF6())
        myFixture.type(newName)
        pressEnter()

        val expected = sources.sortedBy { CARET_TAG in it }.map { renamed(it.replace(CARET_TAG, "")) }
        assertEquals(message, expected.joinToString("\n"), files.joinToString("\n") { it.text })
        val beforeCaret = myFixture.file.text.take(myFixture.caretOffset)
        assertTrue("$message -> $beforeCaret|", beforeCaret.endsWith(newName))
    }

    private fun pressShiftF6(): Place {
        PsiDocumentManager.getInstance(project).commitAllDocuments()
        val dialogsBefore = dialogs.size
        myFixture.performEditorAction(IdeActions.ACTION_RENAME)

        return when {
            dialogs.size > dialogsBefore -> Place.DIALOG
            TemplateManagerImpl.getTemplateState(myFixture.editor) != null -> Place.EDITOR
            else -> Place.NOWHERE
        }
    }

    private fun pressEnter() {
        myFixture.type('\n')
        waitForTheRename()
    }

    private fun pressEscape() {
        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_ESCAPE)
        waitForTheRename()
    }

    private fun waitForTheRename() {
        NonBlockingReadActionImpl.waitForAsyncTaskCompletion()
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue()
    }
}
