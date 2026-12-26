package org.phellang.integration.php

import com.intellij.openapi.command.undo.UndoManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.ui.TestDialog
import com.intellij.openapi.ui.TestDialogManager
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.SearchScope
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.refactoring.BaseRefactoringProcessor
import org.phellang.language.psi.references.PhpIndexBridge

/** What becomes of Phel code when a class of PHP gets another namespace. */
class PhpClassMoveTest : PhpClassTestCase() {

    fun testFullNamesChangeAndShortOnesStay() {
        val source = """
            (ns a.b (:use Other.Bar App.Foo))
            [(Foo. 1) (new Foo 1) (Foo/create) Foo/LIMIT Foo (map Foo/.area xs)]
            [(App.Foo. 1) (new App.Foo 1) (App.Foo/create) App.Foo/LIMIT App.Foo (map App.Foo/.area xs)]
            [(\App\Foo. 1) (new \App\Foo 1) (\App\Foo/create) \App\Foo/${'$'}count \App\Foo]
            (try 1 (catch Foo e e) (catch \App\Foo e e))
            (defn ^App.Foo f [^Foo a ^App.Foo b ^?App.Foo|null c ^Bar|\App\Foo|Foo|App.Foo d ^{:tag App.Foo} e] a)
        """.trimIndent()

        assertChanges(source to source.replace("App.Foo", "Lib.Deep.Foo").replace("\\App\\Foo", "\\Lib\\Deep\\Foo")) {
            moveClass("\\App\\Foo", "Lib\\Deep")
        }
    }

    fun testEachImport() {
        assertChanges(
            "(ns a.b (:use App.Foo :as F))\n[(F/create) ^F x]" to "(ns a.b (:use Lib.Foo :as F))\n[(F/create) ^F x]",
            "(ns a.c (:use App.Foo :as Foo Bar))\n(Foo/create)" to "(ns a.c (:use Lib.Foo :as Foo Bar))\n(Foo/create)",
            "(ns a.d (:use App\\Foo))\n(Foo/create)" to "(ns a.d (:use Lib\\Foo))\n(Foo/create)",
            "(ns a.e (:use \\App\\Foo))\n(Foo/create)" to "(ns a.e (:use \\Lib\\Foo))\n(Foo/create)",
            "(ns a.f (:use App.Foo))\n(load \"g\")" to "(ns a.f (:use Lib.Foo))\n(load \"g\")",
            "(in-ns a.f)\n[(Foo/create) (App.Foo/create)]" to "(in-ns a.f)\n[(Foo/create) (Lib.Foo/create)]",
        ) { moveClass("\\App\\Foo", "Lib") }
    }

    /** Without a `\`, the last two would name the `Foo` of the import. */
    fun testIntoNoNamespace() {
        assertChanges(
            "(ns a.b (:use App.Foo))\n(Foo/create)" to "(ns a.b (:use Foo))\n(Foo/create)",
            "(ns a.c (:use Other.Foo))\n[(App.Foo/create) ^App.Foo x]" to "(ns a.c (:use Other.Foo))\n[(\\Foo/create) ^\\Foo x]",
        ) { moveClass("\\App\\Foo", "") }
    }

    fun testOutOfNoNamespace() {
        myFixture.addFileToProject("src/Top.php", "<?php\nclass Top {}\n")

        assertChanges(
            "(ns a.b)\n[(Top.) (Top/create) \\Top ^Top x ^?\\Top y]" to
                    "(ns a.b)\n[(Lib.Top.) (Lib.Top/create) \\Lib\\Top ^Lib.Top x ^?\\Lib\\Top y]",
            "(ns a.c (:use Top))\n[(Top.) (Top/create) ^Top x]" to "(ns a.c (:use Lib.Top))\n[(Top.) (Top/create) ^Top x]",
            "(ns a.d (:use Top :as Top))\n(Top.)" to "(ns a.d (:use Lib.Top :as Top))\n(Top.)",
            unchanged("(ns a.e)\n(defrecord Top [a])\n[(Top. 1) Top (->Top 1) ^Top x]"),
            "(ns a.g)\n(defrecord Top [a])\n[^Top|\\Top x]" to "(ns a.g)\n(defrecord Top [a])\n[^Top|\\Lib\\Top x]",
            unchanged("(ns a.f)\n(let [Top 1] [Top (Top.)])"),
        ) { moveClass("\\Top", "Lib") }
    }

    /** `lib.Foo` is a class in a tag and in an import. Everywhere else Phel needs the `\`, and then no dots. */
    fun testIntoANamespaceInLowerCase() {
        assertChanges(
            "(ns a.b (:use App.Foo))\n[(App.Foo/create) (App.Foo.) ^App.Foo x ^\\App\\Foo y]" to
                    "(ns a.b (:use lib.deep.Foo))\n[(\\lib\\deep\\Foo/create) (\\lib\\deep\\Foo.) ^lib.deep.Foo x ^\\lib\\deep\\Foo y]",
            "(ns a.c (:use App\\Foo))\n[^App\\Foo x]" to "(ns a.c (:use lib\\deep\\Foo))\n[^lib\\deep\\Foo x]",
        ) { moveClass("\\App\\Foo", "lib\\deep") }
    }

    fun testWhatIsNoUseOfTheClass() {
        myFixture.addFileToProject("src/FooBar.php", "<?php\nnamespace App;\nclass FooBar {}\n")

        assertChanges(
            unchanged("(ns App.Foo)\n(def x 1)"),
            unchanged("(ns a.b (:require App.Foo) (:use App.FooBar Other.Foo))\n[(App.FooBar.) (Foo/create) Other.Foo App.Foo.Bar]"),
            unchanged("(ns a.c)\n; App.Foo\n[\"App.Foo\" \"App\\\\Foo\" :App.Foo :App.Foo/create '(1 App.Fo)]"),
        ) { moveClass("\\App\\Foo", "Lib") }
    }

    /** The most common move, as a namespace has a folder of its own. */
    fun testAClassThatGoesToAnotherFolder() {
        assertChanges(
            "(ns a.b (:use App.Foo))\n[(Foo.) (App.Foo/create) ^App.Foo x]" to
                    "(ns a.b (:use App.Model.Foo))\n[(Foo.) (App.Model.Foo/create) ^App.Model.Foo x]",
        ) { moveClass("\\App\\Foo", "App\\Model", newFile("Model", "Foo.php")) }
        assertEquals("Model", phpClass("\\App\\Model\\Foo").containingFile.containingDirectory.name)
    }

    /** PHP deletes it, and writes a new one into the new file. */
    fun testAClassThatGetsAFileOfItsOwn() {
        myFixture.addFileToProject("src/shapes.php", "<?php\nnamespace App;\ninterface Shape {}\nclass Circle {}\nenum Kind {}\n")

        assertChanges(
            "(ns a.b (:use App.Shape App.Circle App.Kind))\n(App.Circle.)" to
                    "(ns a.b (:use Lib.Shape App.Circle Lib.Kind))\n(App.Circle.)",
        ) {
            moveClass("\\App\\Shape", "Lib", newFile("lib", "Shape.php"))
            moveClass("\\App\\Kind", "Lib", newFile("lib", "Kind.php"))
        }
    }

    fun testSeveralClasses() {
        myFixture.addFileToProject("src/Bar.php", "<?php\nnamespace App;\nclass Bar {}\n")
        myFixture.addFileToProject("src/Baz.php", "<?php\nnamespace App;\nclass Baz {}\n")

        assertChanges(
            "(ns a.b (:use App.Foo App.Bar App.Baz))\n(App.Bar.)" to "(ns a.b (:use Lib.Foo Lib.Bar App.Baz))\n(Lib.Bar.)",
        ) {
            val moves = listOf("\\App\\Foo", "\\App\\Bar").associateWith { moveOf(it, "Lib") }
            run(
                "move.dnd.PhpMoveClassesDragAndDropProcessor",
                project, emptyList<PsiDirectory>(), moves.keys.map(::phpClass), moves, emptyMap<PsiFile, Any>(),
                GlobalSearchScope.projectScope(project) as SearchScope, false, false,
            )
        }
    }

    /** The one inside it goes along. The two that are called `Foo` do not get mixed up. */
    fun testAWholeNamespace() {
        myFixture.addFileToProject("src/Admin/Foo.php", "<?php\nnamespace App\\Admin;\nclass Foo {}\n")

        assertChanges(
            "(ns a.b (:use App.Foo App.Admin.Foo :as AdminFoo))\n[(Foo.) (AdminFoo.)]" to
                    "(ns a.b (:use Lib.Foo Lib.Admin.Foo :as AdminFoo))\n[(Foo.) (AdminFoo.)]",
        ) {
            val namespaces = listOf(namespaceIn("src/Foo.php"))
            run("move.namespace.PhpMoveNamespaceProcessor", project, namespaces, "Lib", emptyMap<String, Any>(), false, false)
        }
    }

    /** So does the one inside it. */
    fun testANamespaceGetsAnotherName() {
        myFixture.addFileToProject("src/Bar.php", "<?php\nnamespace App;\nclass Bar {}\n")
        myFixture.addFileToProject("src/Admin/Foo.php", "<?php\nnamespace App\\Admin;\nclass Foo {}\n")

        assertChanges(
            "(ns a.b (:use App.Foo App.Bar App.Admin.Foo :as AdminFoo))\n[(App.Bar.) (App.Admin.Foo.)]" to
                    "(ns a.b (:use Lib.Foo Lib.Bar Lib.Admin.Foo :as AdminFoo))\n[(Lib.Bar.) (Lib.Admin.Foo.)]",
        ) { myFixture.renameElement(namespaceIn("src/Foo.php"), "Lib") }
        assertNotNull(phpClass("\\Lib\\Admin\\Foo"))
    }

    fun testUndo() {
        val source = "(ns a.b (:use App.Foo))\n[(App.Foo/create) (Foo/create)]"
        val file = myFixture.configureByText("main.phel", source)
        moveClass("\\App\\Foo", "Lib")
        assertEquals("(ns a.b (:use Lib.Foo))\n[(Lib.Foo/create) (Foo/create)]", file.text)

        TestDialogManager.setTestDialog(TestDialog.OK, testRootDisposable)
        UndoManager.getInstance(project).undo(FileEditorManager.getInstance(project).selectedEditor)
        PsiDocumentManager.getInstance(project).commitAllDocuments()

        assertEquals(source, file.text)
        assertEquals("\\App\\Foo", PhpIndexBridge.fqnOf(phpClass("\\App\\Foo")))
    }

    private fun assertChanges(vararg files: Pair<String, String>, refactoring: () -> Unit) {
        val phelFiles = files.mapIndexed { index, (before, _) -> myFixture.addFileToProject("src/main$index.phel", before) }

        refactoring()

        phelFiles.zip(files).forEach { (file, change) -> assertEquals(change.second, file.text) }
    }

    private fun unchanged(source: String): Pair<String, String> = source to source

    private fun namespaceIn(path: String): PsiElement {
        val file = PsiManager.getInstance(project).findFile(myFixture.findFileInTempDir(path))!!
        return PsiTreeUtil.collectElements(file, phpType("lang.psi.elements.PhpNamespace")::isInstance).single()
    }

    /** What F6 on a class does. With a [newFile] the class goes there, without one it stays in its file. */
    private fun moveClass(name: String, namespace: String, newFile: Any? = null) =
        run("move.clazz.PhpMoveClassProcessor", project, moveOf(name, namespace, newFile), false, false)

    private fun moveOf(name: String, namespace: String, newFile: Any? = null): Any {
        val isOneOfSeveral = phpType("refactoring.move.clazz.PhpMoveClassDialog").methods
            .single { it.name == "isScopeHolderContainsMultipleClasses" }
            .invoke(null, phpClass(name))

        return create("move.clazz.PhpMoveClassSettings", phpClass(name), namespace, newFile, isOneOfSeveral, newFile != null)
    }

    private fun newFile(directory: String, name: String): Any {
        val source = PsiManager.getInstance(project).findDirectory(myFixture.findFileInTempDir("src"))

        return create("PhpFileCreationInfo", source, directory, name)
    }

    private fun run(processor: String, vararg arguments: Any?) {
        (create(processor, *arguments) as BaseRefactoringProcessor).apply { setPreviewUsages(false) }.run()
    }

    private fun create(name: String, vararg arguments: Any?): Any =
        phpType("refactoring.$name").declaredConstructors.single { it.parameterCount == arguments.size }
            .apply { isAccessible = true }
            .newInstance(*arguments)

    /** The program files of the PHP plugin are no compile-time dependency, see [PhpIndexBridge]. */
    private fun phpType(name: String): Class<*> = phpClass("\\App\\Foo").javaClass.classLoader.loadClass("com.jetbrains.php.$name")
}
