package org.phellang.integration.php

import com.intellij.ide.scratch.ScratchRootType
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.testFramework.EditorTestUtil.CARET_TAG
import org.phellang.language.infrastructure.PhelLanguage
import org.phellang.language.psi.references.PhpIndexBridge

/** What becomes of Phel code when a class of PHP, or one of its members, gets another name. */
class PhpClassRenameTest : PhpClassTestCase() {

    fun testAnImportedClass() {
        for (import in listOf("App.<Foo>", "App\\<Foo>", "\\App\\<Foo>", "App.<Foo> :as <Foo>")) {
            assertRenamesTheClass(
                """
                    (ns a.b (:use Other.Bar $import))
                    [(<Foo>. 1) (new <Foo> 1) (-> 1 <Foo>.) #(<Foo>. %) (instance? <Foo> 1) '<Foo>]
                    [(<Foo>/create) (-> 1 (<Foo>/create)) <Foo>/LIMIT <Foo>/${'$'}count (php/new <Foo> 1)]
                    (try 1 (catch <Foo> e e))
                    (defn ^<Foo> f [^<Foo> a ^?<Foo> b ^<Foo>|null c ^Bar|<Foo> d ^<Foo>&Bar|<Foo> e ^{:tag <Foo>} g] a)
                """
            )
        }
    }

    fun testAFullName() {
        assertRenamesTheClass(
            """
                (ns a.b)
                [(\App\<Foo>. 1) (new \App\<Foo> 1) (\App\<Foo>/create) \App\<Foo>/LIMIT \App\<Foo>]
                [(App.<Foo>. 1) (new App.<Foo> 1) (App.<Foo>/create) App.<Foo>/LIMIT App.<Foo>]
                (defn f [^\App\<Foo> a ^App\<Foo> b ^App.<Foo> c ^?App.<Foo>|null d] a)
            """
        )
    }

    fun testAnAliasStays() {
        assertRenamesTheClass(
            """
                (ns a.b (:use App.<Foo> :as F))
                [(F. 1) (F/create) F/LIMIT F (\App\<Foo>. 1)]
                (defn f [^F a ^?F b] a)
            """
        )
    }

    fun testTheOtherFilesOfANamespaceUseItsImport() {
        assertRenamesTheClass("(ns a.b (:use App.<Foo>))\n(<Foo>. 1)", "(in-ns a.b)\n(<Foo>. 2)", "(in-ns a.c)\n(Foo. 2)")
    }

    fun testAClassWithoutANamespace() {
        myFixture.addFileToProject("src/Top.php", "<?php\nclass Top {}\n")

        assertRenamesTheClass(
            """
                (ns a.b)
                [(<Top>.) (new <Top>) <Top> (<Top>/create) \<Top>]
                (defn f [^<Top> a ^\<Top> b ^App.Top c] a)
            """,
            "(ns a.c (:use App.Top))\n[(Top.) Top (Top/create) \\<Top>]\n(defn f [^Top a] a)",
            "(ns a.d)\n(defrecord Top [])\n[(Top.) (Top) Top]\n(defn f [^Top a] a)",
            name = "\\Top",
        )
    }

    /** Each of these makes a class, which the tags of the namespace mean. A protocol makes none. */
    fun testATypeOfPhelWithTheNameOfTheClass() {
        myFixture.addFileToProject("src/Top.php", "<?php\nclass Top {}\n")
        val types = listOf(
            "(defrecord Top [a])", "(defstruct Top [a])", "(deftype Top [a])", "(definterface Top (a [this]))",
            "(defexception Top)", "(defenum Top :a \"a\")",
        )

        assertRenamesTheClass(
            *types.mapIndexed { index, type ->
                "(ns a.type$index)\n(defn f [^Top a] a)\n$type\n(defn g [^Top a ^\\<Top> b] a)"
            }.toTypedArray(),
            "(ns a.protocol)\n(defprotocol Top (a [this]))\n(defn g [^<Top> a] a)",
            name = "\\Top",
        )
    }

    /** The platform changes them from left to right, and may use what it found before the first change. */
    fun testTwoUsesInOneTag() {
        for (reversed in listOf(false, true)) {
            val file = myFixture.configureByText("main.phel", "(ns a.b (:use App.Foo))\n(defn f [^Foo&Bar|?App.Foo|Foo x] x)\n")
            val uses = ReferencesSearch.search(phpClass("\\App\\Foo")).findAll()
                .filter { it.element.text.startsWith("Foo&") }
                .sortedBy { it.rangeInElement.startOffset }

            WriteCommandAction.runWriteCommandAction(project) {
                (if (reversed) uses.reversed() else uses).forEach { it.handleElementRename("Client") }
            }

            assertEquals("(ns a.b (:use App.Foo))\n(defn f [^Client&Bar|?App.Client|Client x] x)\n", file.text)
        }
    }

    /** Such as `Money.Money`. */
    fun testANamespaceWithTheNameOfTheClass() {
        myFixture.addFileToProject("src/Money.php", "<?php\nnamespace Money;\nclass Money {}\n")

        assertRenamesTheClass(
            """
                (ns Money.main (:use Money.<Money>))
                [(<Money>.) (Money.<Money>.) (\Money\<Money>/of 1) Money.<Money> <Money>/EUR]
                (defn f [^<Money> a ^?Money.<Money>|\Money\<Money> b] a)
            """,
            name = "\\Money\\Money",
        )
    }

    /** Such as one in the tests of a library. */
    fun testAClassThatIsThereTwice() {
        myFixture.addFileToProject("src/old/Foo.php", "<?php\nnamespace App;\nclass Foo { function __construct() {} }\n")
        val file = myFixture.configureByText("main.phel", "(ns a.b (:use App.Foo))\n[(<caret>Foo. 1) ^Foo x]\n")

        assertEquals(Place.EDITOR, pressShiftF6())
        pressEscape()
        myFixture.renameElement(PhpIndexBridge.findClassesByFqn(project, "\\App\\Foo").first(), "Client")

        assertEquals("(ns a.b (:use App.Client))\n[(Client. 1) ^Client x]\n", file.text)
    }

    fun testTheSameNameElsewhere() {
        assertRenamesTheClass(
            "(ns a.b (:use Other.Foo))\n[(Foo. 1) (Foo/create) Foo Other.Foo \\Other\\Foo \\Foo]\n(defn f [^Foo a ^Other.Foo b] a)",
            "(ns a.c)\n[(Foo. 1) (Foo/create) Foo App.Foo.Bar App.FooBar]\n(defn f [^Foo a ^App.FooBar b] a)",
            "(ns a.d)\n(defrecord Foo [a])\n[(Foo. 1) (Foo 1) (->Foo 1) (Foo? 1) Foo]\n(defn f [^Foo a] a)",
            "(ns a.e (:use App.<Foo>))\n[(let [Foo \"DateTime\"] [Foo (Foo.)]) :Foo :Foo/a \"App.Foo\"]\n(defn foo [Foo] Foo)",
            "(ns a.f (:use App.<Foo>))\n(comment (defrecord Foo [a]))\n[(<Foo>. 1) <Foo>]\n(defn f [^<Foo> a] a)",
            "(ns App.Foo)\n(def x 1)",
        )
    }

    fun testAMemberOfTheClass() {
        val source = """
            (ns a.b (:use App.Foo App.Foo :as F))
            [(Foo/create) (F/create) (App.Foo/create) (\App\Foo/create) (-> 1 (Foo/create)) create (create/create)]
            [Foo/LIMIT F/LIMIT App.Foo/LIMIT \App\Foo/LIMIT LIMIT]
            [Foo/${'$'}count F/${'$'}count \App\Foo/${'$'}count (set! Foo/count 1) ${'$'}count count]
            [(map Foo/.area xs) (\App\Foo/.area x) area]
        """.trimIndent()
        val file = myFixture.addFileToProject("src/main.phel", source)

        myFixture.renameElement(memberOfFoo("create"), "make")
        myFixture.renameElement(memberOfFoo("LIMIT"), "MAX")
        myFixture.renameElement(memberOfFoo("\$count"), "total")
        myFixture.renameElement(memberOfFoo(".area"), "surface")

        assertEquals(
            source.replace("Foo/create", "Foo/make").replace("F/create", "F/make").replace("/LIMIT", "/MAX")
                .replace("/\$count", "/\$total").replace("/count", "/total").replace("/.area", "/.surface"),
            file.text,
        )
    }

    fun testAFieldWithTheNameOfAMethod() {
        myFixture.addFileToProject(
            "src/Bar.php",
            "<?php\nnamespace App;\nclass Bar { public static ${'$'}instance; public static function instance() {} }\n",
        )
        val file = myFixture.addFileToProject("src/main.phel", "[(App.Bar/instance) App.Bar/\$instance]\n")

        myFixture.renameElement(PhpIndexBridge.findMemberInClass(phpClass("\\App\\Bar"), "\$instance").single(), "cached")
        assertEquals("[(App.Bar/instance) App.Bar/\$cached]\n", file.text)

        myFixture.renameElement(PhpIndexBridge.findMemberInClass(phpClass("\\App\\Bar"), "instance").single(), "get")
        assertEquals("[(App.Bar/get) App.Bar/\$cached]\n", file.text)
    }

    fun testInTheEditorOfThePhpFile() {
        val file = myFixture.addFileToProject("src/main.phel", "(ns a.b (:use App.Foo))\n[(Foo. 1) Foo/LIMIT ^Foo x]\n")
        myFixture.openFileInEditor(phpClass("\\App\\Foo").containingFile.virtualFile)
        myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf("Foo"))

        assertEquals(Place.EDITOR, pressShiftF6())
        myFixture.type("Client")
        pressEnter()

        assertEquals("(ns a.b (:use App.Client))\n[(Client. 1) Client/LIMIT ^Client x]\n", file.text)
        assertEquals("Client.php", myFixture.file.name)
    }

    fun testAMemberInTheEditorOfThePhpFile() {
        val file = myFixture.addFileToProject("src/main.phel", "(ns a.b (:use App.Foo))\n[Foo/\$count (set! Foo/count 1) (Foo/.area x)]\n")
        myFixture.openFileInEditor(phpClass("\\App\\Foo").containingFile.virtualFile)

        for ((name, newName) in listOf("count" to "total", "area" to "surface")) {
            myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf(name))
            assertEquals(name, Place.EDITOR, pressShiftF6())
            myFixture.type(newName)
            pressEnter()
        }

        assertEquals("(ns a.b (:use App.Foo))\n[Foo/\$total (set! Foo/total 1) (Foo/.surface x)]\n", file.text)
    }

    /** At each place of the caret, for a class without a constructor too. */
    fun testInTheEditor() {
        myFixture.addFileToProject("src/Bare.php", "<?php\nnamespace App;\nclass Bare {}\n")

        for (use in listOf(
            "(<caret>Foo. 1)", "(Foo<caret>. 1)", "(Foo.<caret> 1)", "(new F<caret>oo 1)", "(<caret>Foo/create)",
            "(Foo<caret>/create)", "Fo<caret>o", "\\App\\<caret>Foo", "(\\App\\Foo<caret>. 1)", "(App.Foo.<caret> 1)",
            "(App.<caret>Foo/create)", "(<caret>App.Foo/create)", "App.Foo<caret>", "App<caret>.Foo", "\\<caret>App\\Foo",
            "(A<caret>pp.Foo. 1)", "(defn f [^<caret>Foo a] a)", "(defn f [^Bar|<caret>Foo a] a)",
            "(defn f [^?App.Foo<caret> a] a)", "(defn f [^?A<caret>pp.Foo a] a)", "(<caret>Bare.)", "(Bare.<caret>)", "(new Bare<caret>)", "(App.B<caret>are.)",
        )) {
            val name = if ("Bare" in use.replace(CARET_TAG, "")) "Bare" else "Foo"
            val source = "(ns a.b (:use App.Foo App.Bare Other.Bar))\n[(Foo. 1) App.Foo (Bare.) \\App\\Bare]\n$use\n"
            val renamed = source.replace(CARET_TAG, "").replace(name, "Client")
            myFixture.configureByText("main.phel", source)

            assertEquals(use, Place.EDITOR, pressShiftF6())
            myFixture.type("Client")
            assertEquals(use, renamed, myFixture.editor.document.text)
            pressEnter()

            assertEquals(use, renamed, myFixture.file.text)
            assertEquals(use, "Client.php", phpClass("\\App\\Client").containingFile.name)
            renameBack(name)
        }
    }

    /** The constant by the PHP plugin itself. */
    fun testAMemberInTheEditor() {
        for (use in listOf(
            "(Foo/<caret>create)", "(Foo/cr<caret>eate)", "(App.Foo/create<caret>)", "[(\\App\\Foo/create) (Foo/cr<caret>eate)]",
            "[(map Foo/.create xs) (Foo/cr<caret>eate)]", "[Foo/LIM<caret>IT]",
        )) {
            val member = memberOfFoo(if ("LIMIT" in use.replace(CARET_TAG, "")) "LIMIT" else "create") as PsiNamedElement
            val oldName = member.name!!
            val source = "(ns a.b (:use App.Foo))\n$use\n[(Foo/create) Foo/LIMIT \\App\\Foo/LIMIT (\\App\\Foo/create)]\n"
            myFixture.configureByText("main.phel", source)

            assertEquals(use, Place.EDITOR, pressShiftF6())
            myFixture.type("other")
            pressEnter()

            assertEquals(use, source.replace(CARET_TAG, "").replace(oldName, "other"), myFixture.file.text)
            assertEquals(use, "other", member.name)
            myFixture.renameElement(member, oldName)
        }
    }

    /** Where an alias or an unknown member stands. The dialog tells which class it means. */
    fun testInTheDialog() {
        for (use in listOf(
            "(AppFoo<caret>. 1)", "(<caret>AppFoo/create)", "AppF<caret>oo", "(defn f [^App<caret>Foo a] a)", "(Foo/miss<caret>ing)",
        )) {
            val source = "(ns a.b (:use App.Foo App.Foo :as AppFoo))\n$use\n"
            myFixture.configureByText("main.phel", source)

            assertEquals(use, Place.DIALOG, pressShiftF6())
            assertEquals("Foo" to "Foo", dialogs.last())
            assertEquals(source.replace(CARET_TAG, ""), myFixture.file.text)
        }
    }

    /** The marked text is the name that PHP has, without the `$` or the dot. */
    fun testAMemberWithAMarkInTheEditor() {
        for (use in listOf(
            "Foo/\$co<caret>unt", "Foo/<caret>\$count", "\\App\\Foo/\$count<caret>", "(set! Foo/co<caret>unt 1)",
            "(Foo/.ar<caret>ea x)", "(map Foo/<caret>.area xs)", "\\App\\Foo/.area<caret>", "(Foo/.<caret>area x)",
        )) {
            val name = if ("count" in use.replace(CARET_TAG, "")) "count" else "area"
            val source = "(ns a.b (:use App.Foo))\n$use\n[Foo/\$count (set! Foo/count 2) Foo/.area]\n"
            myFixture.configureByText("main.phel", source)
            val member = memberOfFoo(if (name == "count") "\$count" else ".area")

            assertEquals(use, Place.EDITOR, pressShiftF6())
            myFixture.type("other")
            pressEnter()

            assertEquals(use, source.replace(CARET_TAG, "").replace(name, "other"), myFixture.file.text)
            assertEquals(use, "other", (member as PsiNamedElement).name)
            myFixture.renameElement(member, name)
        }
    }

    fun testTheAliasStaysWhileTyping() {
        val source = "(ns a.b (:use App.Foo :as AppFoo))\n[(AppFoo. 1) \\App\\<caret>Foo AppFoo]\n"
        myFixture.configureByText("main.phel", source)

        pressShiftF6()
        myFixture.type("Client")

        assertEquals(
            source.replace(CARET_TAG, "").replace("App.Foo", "App.Client").replace("\\Foo", "\\Client"),
            myFixture.editor.document.text,
        )
    }

    fun testEscapeBringsTheOldNameBack() {
        val source = "(ns a.b (:use App.Foo))\n[(Foo.<caret> 1) \\App\\Foo]\n"
        myFixture.configureByText("main.phel", source)

        pressShiftF6()
        myFixture.type("Client")
        pressEscape()

        assertEquals(source.replace(CARET_TAG, ""), myFixture.file.text)
        assertEquals("Foo.php", phpClass("\\App\\Foo").containingFile.name)
    }

    fun testInAScratchFile() {
        val source = "(ns a.b (:use App.Foo))\n(Foo. 1)\n"
        val scratch = ScratchRootType.getInstance().createScratchFile(project, "try.phel", PhelLanguage, source)!!
        myFixture.openFileInEditor(scratch)
        myFixture.editor.caretModel.moveToOffset(source.indexOf("Foo. "))

        assertEquals(Place.DIALOG, pressShiftF6())
    }

    private var fileCount = 0

    /** Renames the class [name] to `Client`. In [sources] what has to change is written as `<Foo>`. */
    private fun assertRenamesTheClass(vararg sources: String, name: String = "\\App\\Foo") {
        val shortName = name.substringAfterLast('\\')
        val texts = sources.map(String::trimIndent)
        val files = texts.map { text ->
            myFixture.addFileToProject("src/renamed/file${fileCount++}.phel", text.replace("<$shortName>", shortName))
        }

        myFixture.renameElement(phpClass(name), "Client")

        assertEquals(
            texts.joinToString("\n\n") { it.replace("<$shortName>", "Client") },
            files.joinToString("\n\n") { it.text },
        )
        assertEmpty(PhpIndexBridge.findClassesByFqn(project, name))
        myFixture.renameElement(phpClass(name.substringBeforeLast('\\') + "\\Client"), shortName)
    }

    private fun renameBack(name: String) {
        myFixture.renameElement(phpClass("\\App\\Client"), name)
        myFixture.renameElement(phpClass("\\App\\$name").containingFile, "$name.php")
    }
}
