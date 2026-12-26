package org.phellang.integration.php

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.codeInsight.navigation.actions.GotoDeclarationAction
import com.intellij.psi.PsiElement
import com.intellij.psi.search.searches.ReferencesSearch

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

    private fun open(use: String) {
        myFixture.configureByText("main.phel", "(ns a.b (:use App.Foo App.Other))\n$use\n")
    }

    private fun elementAtCaret(): PsiElement? =
        TargetElementUtil.findTargetElement(myFixture.editor, TargetElementUtil.getInstance().allAccepted)
}
