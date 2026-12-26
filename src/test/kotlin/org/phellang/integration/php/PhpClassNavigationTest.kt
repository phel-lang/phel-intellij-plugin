package org.phellang.integration.php

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.codeInsight.navigation.actions.GotoDeclarationAction
import com.intellij.psi.PsiElement
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.parents

/** Where a class of PHP leads to from Phel code, and which uses it has there. */
class PhpClassNavigationTest : PhpClassTestCase() {

    fun testGoToDeclaration() {
        myFixture.addFileToProject("src/Other.php", "<?php\nnamespace App;\nclass Other {}\n")
        val foo = phpClass("\\App\\Foo")
        val constructor = memberOfFoo("__construct")

        for ((use, target) in listOf(
            "(<caret>Foo. 1)" to constructor, "(Foo<caret>. 1)" to constructor, "(Foo.<caret> 1)" to constructor,
            "(App.Fo<caret>o. 1)" to constructor, "(Oth<caret>er. 1)" to phpClass("\\App\\Other"),
            "(new <caret>Foo 1)" to foo, "Foo<caret>" to foo, "App.<caret>Foo" to foo, "<caret>App.Foo" to foo,
            "\\App\\Fo<caret>o" to foo, "(<caret>Foo/create)" to foo, "(Foo<caret>/create)" to foo,
            "(Foo/<caret>create)" to memberOfFoo("create"), "Foo/LIM<caret>IT" to memberOfFoo("LIMIT"),
            "Foo/<caret>\$count" to memberOfFoo("\$count"), "\\App\\Foo/\$co<caret>unt" to memberOfFoo("\$count"),
            "Foo<caret>/\$count" to foo, "(set! Foo/co<caret>unt 1)" to memberOfFoo("\$count"),
            "(map Foo/<caret>.area xs)" to memberOfFoo(".area"), "(Foo/.ar<caret>ea x)" to memberOfFoo(".area"),
            "(Foo<caret>/.area x)" to foo,
            "(defn f [^<caret>Foo a] a)" to foo, "(defn f [^?Foo<caret> a] a)" to foo,
            "(defn f [^Foo|<caret>Other a] a)" to phpClass("\\App\\Other"),
            "(defn f [^<caret>Foo|Other a] a)" to foo,
        )) {
            open(use)

            assertEquals(use, target, GotoDeclarationAction.findTargetElement(project, myFixture.editor, myFixture.caretOffset))
        }
    }

    fun testALocalWithTheNameOfTheClass() {
        open("(let [Foo 1] <caret>Foo)")

        val target = GotoDeclarationAction.findTargetElement(project, myFixture.editor, myFixture.caretOffset)!!

        assertEquals(myFixture.file, target.containingFile)
        assertEquals(myFixture.file.text.indexOf("Foo 1]"), target.textOffset)
    }

    /** Rename and Find Usages start from what the platform finds here. */
    fun testTheElementAtTheCaret() {
        val foo = phpClass("\\App\\Foo")

        for (use in listOf(
            "(<caret>Foo. 1)", "(Foo.<caret> 1)", "(\\App\\F<caret>oo. 1)", "(\\A<caret>pp\\Foo. 1)", "(new <caret>Foo 1)",
            "(F<caret>oo/create)", "(defn f [^Other|<caret>Foo a] a)",
        )) {
            open(use)

            assertEquals(use, foo, elementAtCaret())
        }

        open("(Foo/cr<caret>eate)")
        assertEquals(memberOfFoo("create"), elementAtCaret())
        open("Foo/\$co<caret>unt")
        assertEquals(memberOfFoo("\$count"), elementAtCaret())
        open("(Foo/<caret>.area x)")
        assertEquals(memberOfFoo(".area"), elementAtCaret())
    }

    fun testAFieldAndAMethodWithOneName() {
        myFixture.addFileToProject(
            "src/Bar.php",
            """
                <?php
                namespace App;
                class Bar {
                    private static ${'$'}instance;
                    public static function instance() {}
                }
            """.trimIndent(),
        )

        for ((use, target) in listOf(
            "(App.Bar/<caret>instance)" to "public static function", "App.Bar/<caret>instance" to "public static function",
            "App.Bar/<caret>\$instance" to "\$instance", "(set! App.Bar/<caret>instance 1)" to "\$instance",
            "(set! App.Bar/<caret>\$instance 1)" to "\$instance", "(set! x App.Bar/<caret>instance)" to "public static function",
        )) {
            open(use)

            val found = GotoDeclarationAction.findAllTargetElements(project, myFixture.editor, myFixture.caretOffset).single()

            assertTrue("$use: ${found.text}", found.text.startsWith(target))
        }
    }

    fun testUsages() {
        val file = myFixture.addFileToProject(
            "src/main.phel",
            "(ns a.b (:use App.Foo))\n[(Foo. 1) (Foo/create) Foo/LIMIT \\App\\Foo \\Foo]\n(defn f [^Foo|Foo a] a)\n(let [Foo 1] Foo)\n",
        )

        val places = ReferencesSearch.search(phpClass("\\App\\Foo")).findAll()
            .filter { it.element.containingFile == file }
            .map { it.absoluteRange }

        assertEquals(
            listOf("App.Foo", "Foo.", "Foo", "Foo", "\\App\\Foo", "Foo", "Foo"),
            places.sortedBy { it.startOffset }.map { it.substring(file.text) },
        )
        assertEquals(7, places.distinct().size)
    }

    fun testUsagesOfAMember() {
        myFixture.addFileToProject(
            "src/main.phel",
            """
                (ns a.b (:use App.Foo App.Other))
                [Foo/${'$'}count \App\Foo/${'$'}count Foo/count Other/${'$'}count ${'$'}count count]
                (set! Foo/count 1)
                [(map Foo/.area xs) (Foo/area) Other/.area area]
            """.trimIndent(),
        )

        assertSameElements(usesOf("\$count"), "Foo/\$count", "\\App\\Foo/\$count", "(set! Foo/count 1)")
        assertSameElements(usesOf(".area"), "Foo/.area", "Foo/area")
    }

    /** The text of each, or of the `set!` around it. */
    private fun usesOf(member: String): List<String> = ReferencesSearch.search(memberOfFoo(member)).findAll()
        .map { it.element }
        .filter { it.containingFile.name == "main.phel" }
        .map { use -> use.parents(false).firstOrNull { it.text.startsWith("(set!") }?.text ?: use.text }

    private fun open(use: String) {
        myFixture.configureByText("main.phel", "(ns a.b (:use App.Foo App.Other))\n$use\n")
    }

    private fun elementAtCaret(): PsiElement? =
        TargetElementUtil.findTargetElement(myFixture.editor, TargetElementUtil.getInstance().allAccepted)
}
