package org.phellang.integration.refactoring

import com.intellij.codeInsight.navigation.actions.GotoDeclarationAction
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.testFramework.EditorTestUtil.CARET_TAG
import org.phellang.language.psi.PhelSymbol

/** Phel makes a PHP class of a `defrecord` and its siblings, and a type tag further down can name it. */
class PhelTypeTagRenameTest : PhelEditorRenameTestCase() {

    private var fileCount = 0

    fun testEachKindOfType() {
        listOf(
            "(defrecord <Person> [name])", "(defstruct <Person> [name])", "(deftype <Person> [name])",
            "(definterface <Person> (name [this]))", "(defexception <Person>)", "(defenum <Person> :a \"a\")",
        ).forEachIndexed { index, definition ->
            assertRenames(
                """
                    (ns app.type$index)
                    $definition
                    (defn ^<Person> f [^<Person> a ^?<Person> b ^<Person>|null c ^int|<Person>&<Person> d ^{:tag <Person>} e] a)
                    (defn g ^<Person> [x ^{:tag (<Person> int)} y] (let [^<Person> z x] z))
                """,
            )
        }
    }

    fun testATypeThatNamesItself() {
        assertRenames(
            "(ns app.main)\n(defrecord <Person> [^?<Person> parent])\n[(<Person>. nil) (-><Person> nil) (<Person>? 1)]\n",
        )
    }

    /** An app of `phel build` finds the class there. */
    fun testATagAboveItsType() {
        assertRenames("(ns app.main)\n(defn f [^<Person> a] a)\n(defrecord <Person> [name])\n")
    }

    fun testInTheOtherFilesOfTheNamespace() {
        assertRenames(
            "(ns app.main)\n(defrecord <Person> [name])\n",
            "(in-ns app.main)\n(defn f [^<Person> a] a)\n",
            "(ns app.other)\n(defn f [^Person a] a)\n",
        )
    }

    /** Phel takes each `Person` that stays here for a class of PHP. */
    fun testATagThatMeansAnotherClass() {
        assertRenames("(ns app.a)\n(defrecord <Person> [name])\n(defn f [^\\Person a ^Lib.Person b] a)\n")
        assertRenames("(ns app.b (:use Lib.Person))\n(defrecord <Person> [name])\n(defn f [^Person a] a)\n")
        assertRenames("(ns app.c (:use Lib.Human :as Person))\n(defrecord <Person> [name])\n(defn f [^Person a] a)\n")
        assertRenames("(ns app.d)\n(comment (defrecord <Person> [name]))\n(defn f [^Person a] a)\n")
    }

    /** Phel makes no class of these. */
    fun testATagWithTheNameOfSomethingElse() {
        assertRenames("(ns app.a)\n(defprotocol <Person> (name [this]))\n(defn f [^Person a] a)\n")
        assertRenames("(ns app.b)\n(defn <Person> [name] name)\n(defn f [^Person a] a)\n")
        assertRenames("(ns app.c)\n(defn f [<Person> ^Person a] <Person>)\n")
        assertRenames("(ns app.d)\n(defrecord <Person> [name])\n(defn f [^Person? a ^->Person b] a)\n")
    }

    fun testInTheEditor() {
        for (tag in listOf(
            "^<caret>Person", "^Per<caret>son", "^Person<caret>", "^?<caret>Person", "^Team|Person<caret>",
            "^{:tag P<caret>erson}",
        )) {
            val source = "(ns app.main)\n(defrecord Person [name])\n(defn f [^Person|Person a $tag b] (Person. a))\n"
            myFixture.configureByText("main.phel", source)

            assertEquals(tag, Place.EDITOR, pressShiftF6())
            myFixture.type("Human")
            val typed = myFixture.editor.document.text
            pressEnter()

            val renamed = source.replace(CARET_TAG, "").replace("Person", "Human")
            assertEquals(tag, renamed, typed)
            assertEquals(tag, renamed, myFixture.file.text)
        }
    }

    fun testGoToDeclaration() {
        for (tag in listOf("^<caret>Person", "^?Per<caret>son", "^Team|Person<caret>")) {
            myFixture.configureByText("main.phel", "(ns app.main)\n(defrecord Person [name])\n(defn f [$tag a] a)\n")

            val target = GotoDeclarationAction.findTargetElement(project, myFixture.editor, myFixture.caretOffset)

            assertEquals(tag, symbolAt("Person [name]"), target)
        }
    }

    fun testUsages() {
        val source = "(ns app.main)\n(defrecord Person [name])\n(defn f [^Person|null a ^map b ^Person|Person c] (Person. 1))\n"
        myFixture.configureByText("main.phel", source)
        val person = symbolAt("Person [name]")

        val found = ReferencesSearch.search(person).findAll().map { it.absoluteRange }.sortedBy { it.startOffset }
        val fromTheName = (person.reference as PsiPolyVariantReference).multiResolve(false).map { it.element!!.text }

        assertEquals(listOf("Person", "Person", "Person", "Person."), found.map { it.substring(source) })
        assertEquals(listOf("Person.", "Person|null", "Person|Person"), fromTheName)
    }

    private fun symbolAt(text: String): PsiElement =
        myFixture.file.findElementAt(myFixture.file.text.indexOf(text))!!.parent as PhelSymbol

    /** Renames `Person` to `Human`, from its first place. In [sources] what has to change is written as `<Person>`. */
    private fun assertRenames(vararg sources: String) {
        val texts = sources.map(String::trimIndent)
        val files = texts.map { myFixture.addFileToProject("src/file${fileCount++}.phel", it.replace("<Person>", "Person")) }
        val definition = files.first().findElementAt(texts.first().indexOf("<Person>"))!!.parent

        myFixture.renameElement(definition, "Human")

        assertEquals(
            texts.joinToString("\n\n") { it.replace("<Person>", "Human") },
            files.joinToString("\n\n") { it.text },
        )
    }
}
