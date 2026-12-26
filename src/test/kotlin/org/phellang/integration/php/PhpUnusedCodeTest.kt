package org.phellang.integration.php

import com.intellij.analysis.AnalysisScope
import com.intellij.codeInspection.GlobalInspectionTool
import com.intellij.codeInspection.ex.GlobalInspectionToolWrapper
import com.intellij.codeInspection.ex.InspectionToolRegistrar
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.InspectionTestUtil
import com.intellij.testFramework.createGlobalContextForTool
import com.intellij.util.indexing.FileBasedIndexExtension
import org.phellang.indexing.PhelDefinitionIndex
import org.phellang.indexing.PhpUsageIndex

/** PhpStorm marks the PHP code that nothing uses. What Phel code uses is none of it. */
class PhpUnusedCodeTest : PhpClassTestCase() {

    private val inspection by lazy {
        InspectionToolRegistrar.getInstance().createTools().first { it.shortName == "PhpUnused" }.tool as GlobalInspectionTool
    }

    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(inspection)
        myFixture.addFileToProject("src/$USER", CODE)
    }

    fun testWithoutAUse() {
        assertUses("")
    }

    fun testAClass() {
        for (use in listOf(
            "(App.User. 1)", "(new App.User 1)", "(\\App\\User. 1)", "App.User", "(instance? \\App\\User x)",
            "(defn f [^App.User u] u)", "(defn f [^?App.User|null u] u)", "(defn f [^{:tag App.User} u] u)",
            "(try 1 (catch \\App\\User e e))", "(hydrate \"App\\\\User\" {})", "(new \"\\App\\User\")",
        )) {
            assertUses(use, "User")
        }
        assertUses("(ns a.b (:use App.User))", "User")
        assertUses("(ns a.b (:use App.User :as U))\n(U. 1)", "User")
    }

    fun testAStaticMember() {
        assertUses("(App.User/create)", "User", "create")
        assertUses("(map \\App\\User/create [1])", "User", "create")
        assertUses("App.User/LIMIT", "User", "LIMIT")
        assertUses("App.User/${'$'}count", "User", "${'$'}count")
        assertUses("(set! App.User/count 1)", "User", "${'$'}count")
        assertUses("(php/callable App.User create)", "User", "create")
        assertUses("(php/call_user_func \"App\\\\User::create\")", "User", "create")
        assertUses("(ns a.b (:use App.User :as U))\n(U/create)", "User", "create")
    }

    fun testTheImportOfAnotherFile() {
        myFixture.addFileToProject("src/more.phel", "(in-ns a.b)\nUser/LIMIT\n")

        assertUses("(ns a.b (:use App.User))\n(load \"more\")", "User", "LIMIT")
    }

    fun testAnInheritedMember() {
        myFixture.addFileToProject("src/Admin.php", "<?php\nnamespace App;\nclass Admin extends User {}\n")

        assertUses("(App.Admin/create)", "User", "create")
    }

    /** Nothing in Phel code tells the class of the object. */
    fun testAMemberOfAnObject() {
        for (use in listOf(
            "(.getName u)", "(-> u .getName)", "(-> u (.getName))", "(doto u (.getName))", "(php/callable u getName)",
            "#(.getName %)",
        )) {
            assertUses(use, "getName")
        }
        assertUses("(App.User/.getName u)", "User", "getName")
        assertUses("(map App.User/.getName [u])", "User", "getName")
        assertUses("(.-email u)", "${'$'}email")
        assertUses("(set! (.-email u) 1)", "${'$'}email")
    }

    fun testAFunctionAndAConstant() {
        for (use in listOf(
            "(php/App.helper)", "(php/App\\helper)", "(php/\\App\\helper)", "(map php/App.helper [1])",
            "(php/callable \\App\\helper)", "(php/call_user_func \"App\\\\helper\")",
        )) {
            assertUses(use, "helper")
        }
        assertUses("php/App.TOP", "TOP")
    }

    fun testAFunctionWithoutANamespace() {
        myFixture.addFileToProject("src/functions.php", "<?php\nfunction helper() {}\nfunction other() {}\n")

        for (use in listOf("(php/helper)", "(map php/helper [1])", "(php/callable helper)")) {
            myFixture.configureByText("main.phel", "(ns a.b)\n$use\n")

            assertEquals(use, setOf("other"), marksIn("functions.php"))
        }
    }

    /** As in PHP, where an interface with a class that implements it is not marked, and neither are its methods. */
    fun testAnInterfaceThatPhelImplements() {
        for (use in listOf(
            "(reify App.Shape (area [this] 1))", "(defrecord Square [a] App.Shape (area [this] a))",
            "(deftype Square [a] App.Shape (area [this] a))",
        )) {
            assertUses(use, "Shape", "area")
        }
    }

    fun testWhatUsesNoPhpCode() {
        for (code in listOf(
            "[User create LIMIT getName email helper TOP area]", "(getName u)", "(:getName u)", "\"getName\"", "\"User\"",
            "; (.getName u) App.User", "(.-getName u)", "(.email u)", "(.create-all u)", "(x.create)", "(.guarded u)",
            "(php/helper)", "(php/Other.helper)", "(Other.User. 1)", "(Other.User/create)", "\"Other\\\\User\"",
        )) {
            assertUses(code)
        }
    }

    fun testTheSameNamesInAnotherClass() {
        myFixture.addFileToProject("src/main.phel", "(ns a.b (:use App.User))\n[(User/create) User/LIMIT User/${'$'}count (.getName u)]\n")
        myFixture.addFileToProject("src/Other.php", CODE.replace("namespace App", "namespace Other"))

        assertEquals(ALL - setOf("getName"), marksIn("Other.php"))
    }

    fun testInspectCode() {
        myFixture.addFileToProject("src/main.phel", "(ns a.b (:use App.User))\n[(User/create) (.getName u) (php/App.helper)]\n")
        val tool = GlobalInspectionToolWrapper(inspection)
        val scope = AnalysisScope(phpClass("\\App\\User").containingFile)
        val context = createGlobalContextForTool(scope, project, listOf(tool))

        InspectionTestUtil.runTool(tool, scope, context)
        val unused = context.getPresentation(tool).apply { updateContent() }.content.values.flatten().map { it.name }

        assertSameElements(unused, "TOP", "Shape", "area", "LIMIT", "count", "email", "guarded")
    }

    /** An edit in the body of a function concerns no other form of Phel, but the open file of PHP. */
    fun testAfterAnEditOfPhelCode() {
        assertEquals(ALL, marksIn(USER))
        val main = myFixture.addFileToProject("src/main.phel", "(ns a.b)\n(defn f [u] (str u))\n").virtualFile
        myFixture.openFileInEditor(main)
        myFixture.doHighlighting()

        for ((from, to) in listOf("str" to ".getName", ".getName" to ".-email", ".-email" to "App.User/create", "App.User/create" to "str")) {
            edit(from, to)
            val expected = when (to) {
                ".getName" -> ALL - "getName"
                ".-email" -> ALL - "${'$'}email"
                "App.User/create" -> ALL - setOf("User", "create")
                else -> ALL
            }

            assertEquals(to, expected, marksIn(USER))
            myFixture.openFileInEditor(main)
            myFixture.doHighlighting()
        }
    }

    /** Otherwise the IDE keeps what an older release has read from a file until somebody edits it. */
    fun testTheIndexTakesItsVersionFromThePlugin() {
        val versions = FileBasedIndexExtension.EXTENSION_POINT_NAME.extensionList
            .filter { it is PhpUsageIndex || it is PhelDefinitionIndex }
            .map { it.version }

        assertSize(2, versions)
        assertEquals(1, versions.distinct().size)
    }

    private fun edit(from: String, to: String) {
        val document = myFixture.editor.document
        WriteCommandAction.runWriteCommandAction(project) {
            val at = document.text.indexOf(from)
            document.replaceString(at, at + from.length, to)
        }
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    /** With [code] in a Phel file, PhpStorm marks [used] no more, and all the rest still. */
    private fun assertUses(code: String, vararg used: String) {
        myFixture.configureByText("main.phel", if (code.startsWith("(ns")) code else "(ns a.b)\n$code\n")

        assertEquals(code, ALL - used.toSet(), marksIn(USER))
    }

    private fun marksIn(name: String): Set<String> {
        myFixture.openFileInEditor(myFixture.findFileInTempDir("src/$name"))

        return myFixture.doHighlighting()
            .filter { it.description?.startsWith("Unused element") == true }
            .mapTo(sortedSetOf()) { it.text }
    }

    private companion object {
        const val USER = "User.php"

        val CODE = """
            <?php
            namespace App;
            const TOP = 1;
            function helper() {}
            interface Shape { public function area(); }
            class User {
                const LIMIT = 1;
                public static ${'$'}count = 0;
                public ${'$'}email;
                public static function create() {}
                public function getName() {}
                protected function guarded() {}
            }
        """.trimIndent()

        val ALL: Set<String> = sortedSetOf(
            "TOP", "helper", "Shape", "area", "User", "LIMIT", "${'$'}count", "${'$'}email", "create", "getName", "guarded",
        )
    }
}
