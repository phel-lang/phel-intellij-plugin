package org.phellang.integration.php

import com.intellij.codeHighlighting.HighlightDisplayLevel
import com.intellij.codeInsight.daemon.HighlightDisplayKey
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.roots.ModuleRootModificationUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.backend.workspace.WorkspaceModel
import com.intellij.platform.backend.workspace.toVirtualFileUrl
import com.intellij.platform.workspace.storage.MutableEntityStorage
import com.intellij.profile.codeInspection.InspectionProjectProfileManager
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.VfsTestUtil
import com.intellij.workspaceModel.ide.ProjectRootEntity
import com.intellij.workspaceModel.ide.ProjectRootEntitySource
import org.phellang.inspection.PhelUnknownPhpImportInspection

/** A `(:use ...)` of a class that PHP does not have. Phel stops there: `Cannot import unknown PHP symbol`. */
class PhpUnknownImportTest : PhpClassTestCase() {

    fun testAClassThatDoesNotExist() {
        for (name in listOf("App.Nope", "\\App\\Nope", "App\\Nope", "Nope", "nope", "App.Foo.Nope")) {
            assertProblems("(ns a.b (:use $name))", "$name: PHP class '$name' does not exist")
        }
        assertProblems("(ns a.b \"Docs.\" {:a 1} (:use App.Nope))", "App.Nope: PHP class 'App.Nope' does not exist")
        assertProblems("(ns a.b (:use App.Nope :as Foo))", "App.Nope: PHP class 'App.Nope' does not exist")
        assertProblems(
            "(ns a.b (:use App.Foo App.One :as O App.Foo :as F) (:use App.Two))",
            "App.One: PHP class 'App.One' does not exist", "App.Two: PHP class 'App.Two' does not exist",
        )
    }

    fun testTheInspectionIsOnFromTheStart() {
        assertTrue(registeredInspections.single { it.shortName == "PhelUnknownPhpImport" }.enabledByDefault)
    }

    fun testAClassThatExists() {
        myFixture.addFileToProject(
            "src/kinds.php",
            """
                <?php
                namespace App {
                    interface Shape {}
                    trait Named {}
                    enum Suit { case Hearts; }
                    class_alias(Foo::class, 'App\Alias');
                }
                namespace {
                    class Plain {}
                }
            """.trimIndent(),
        )

        for (name in listOf(
            "App.Foo", "App\\Foo", "\\App\\Foo", "App.Foo :as F", "App.Shape", "App.Named", "App.Suit", "App.Alias",
            "Plain", "\\Plain",
        )) {
            assertProblems("(ns a.b (:use $name))")
        }
    }

    /** Phel imports a constant, but no function. */
    fun testWhatIsNoClass() {
        myFixture.addFileToProject(
            "src/more.php",
            "<?php\nnamespace App;\nconst TOP = 5;\ndefine('App\\DEFINED', 1);\ndefine('PLAIN', 1);\nfunction helper() {}\n",
        )

        assertProblems("(ns a.b (:use App.TOP App.DEFINED PLAIN))")
        assertProblems("(ns a.b (:use App.helper))", "App.helper: PHP class 'App.helper' does not exist")
    }

    /** A `(defrecord User [name])` in `my-app.model` becomes such a class, and it may be in a library. */
    fun testATypeOfPhel() {
        assertProblems("(ns a.b (:use my_app.model.User \\my_app\\model\\Point phel.http.request))")
    }

    /** Phel is no part of a project that runs it from elsewhere. */
    fun testAClassOfPhelItself() {
        assertProblems("(ns a.b (:use Phel.Lang.PersistentMapInterface \\Phel\\Compiler\\CompilerFacade Phel))")
        assertProblems("(ns a.b (:use Phelix.Nope))", "Phelix.Nope: PHP class 'Phelix.Nope' does not exist")
    }

    fun testWhatPhelDoesNotRead() {
        for (code in listOf(
            "(ns a.b #_(:use App.Nope))", "(ns a.b (:use #_App.Nope App.Foo))", "(ns a.b #?(:clj (:use App.Nope)))",
            "(ns a.b)\n'(:use App.Nope)", "(ns a.b)\n(defn f [] (:use App.Nope))", "(ns a.b (:require App.Nope))",
            "(in-ns a.b)\n(:use App.Nope)", "(:use App.Nope)", "(ns a.b #?(:phel (:use App.Foo) :default (:use App.Nope)))",
            "(ns a.b (:use))", "(ns a.b (:use App.))",
        )) {
            assertProblems(code)
        }
        for (branch in listOf(":phel", ":default")) {
            assertProblems("(ns a.b #?($branch (:use App.Nope)))", "App.Nope: PHP class 'App.Nope' does not exist")
        }
    }

    fun testTheClassThatWasMeant() {
        for ((name, fixed) in listOf("Foo" to "App.Foo", "App.Old.Foo :as F" to "App.Foo :as F", "\\Other\\Foo" to "App.Foo")) {
            val written = name.substringBefore(' ')
            assertProblems("(ns a.b (:use $name))", "$written: PHP class '$written' does not exist. Did you mean 'App.Foo'?")
            assertFixes("(ns a.b (:use App.Foo :as Bar, $name))\n(def x 1)", "(ns a.b (:use App.Foo :as Bar, $fixed))\n(def x 1)")
        }

        myFixture.addFileToProject("src/Other.php", "<?php\nnamespace Lib;\nclass Foo {}\n")

        assertProblems("(ns a.b (:use Foo))", "Foo: PHP class 'Foo' does not exist")
    }

    /** PHP's extensions bring classes such as `Couchbase\User`. */
    fun testAClassOfTheProjectIsMeantFirst() {
        withLibrary("<?php\nnamespace Vendor;\nclass Foo {}\nclass Thing {}\n") {
            assertProblems("(ns a.b (:use Foo))", "Foo: PHP class 'Foo' does not exist. Did you mean 'App.Foo'?")
            assertProblems("(ns a.b (:use Thing))", "Thing: PHP class 'Thing' does not exist. Did you mean 'Vendor.Thing'?")
            assertProblems("(ns a.b (:use Vendor.Foo Vendor.Thing))")
        }
    }

    /** PhpStorm opens a folder before it indexes it. The editor waits for that, "Inspect Code" does not. */
    fun testAFolderThatIsNotIndexed() {
        val code = "(ns a.b (:use App.Nope))"
        assertSize(1, problemsIn(myFixture.configureByText("main.phel", code), PhelUnknownPhpImportInspection::class.java))

        withFileOutsideTheProject("main.phel", code) { file ->
            val model = WorkspaceModel.getInstance(project)
            val folder = ProjectRootEntity(file.parent.toVirtualFileUrl(model.getVirtualFileUrlManager()), ProjectRootEntitySource)
            fun change(update: (MutableEntityStorage) -> Unit) = runWriteAction { model.updateProjectModel("Test", update) }

            change { it.addEntity(folder) }
            try {
                assertTrue(GlobalSearchScope.projectScope(project).contains(file))
                assertEmpty(problemsIn(psiManager.findFile(file)!!, PhelUnknownPhpImportInspection::class.java))
            } finally {
                change { it.removeEntity(it.entities(ProjectRootEntity::class.java).single { added -> added.root == folder.root }) }
            }
        }
    }

    fun testTheSeverityFromTheSettings() {
        myFixture.enableInspections(PhelUnknownPhpImportInspection::class.java)
        myFixture.configureByText("main.phel", "(ns a.b (:use App.Nope))")
        InspectionProjectProfileManager.getInstance(project).currentProfile
            .setErrorLevel(HighlightDisplayKey.find("PhelUnknownPhpImport")!!, HighlightDisplayLevel.ERROR, project)

        assertEquals("PHP class 'App.Nope' does not exist", myFixture.doHighlighting(HighlightSeverity.ERROR).single().description)
    }

    private fun withLibrary(code: String, check: () -> Unit) {
        withFileOutsideTheProject("classes.php", code) { file ->
            ModuleRootModificationUtil.addModuleLibrary(module, file.parent.url)
            try {
                check()
            } finally {
                ModuleRootModificationUtil.updateModel(module) { it.moduleLibraryTable.run { libraries.forEach(::removeLibrary) } }
            }
        }
    }

    private fun withFileOutsideTheProject(name: String, text: String, check: (VirtualFile) -> Unit) {
        val file = VfsTestUtil.createFile(myFixture.tempDirFixture.getFile("")!!.parent, "elsewhere/$name", text)
        try {
            check(file)
        } finally {
            VfsTestUtil.deleteFile(file.parent)
        }
    }

    private fun assertProblems(code: String, vararg expected: String) {
        val file = myFixture.configureByText("main.phel", code)
        val found = problemsIn(file, PhelUnknownPhpImportInspection::class.java)

        assertEquals(code, expected.toList(), found.map { "${it.psiElement.text}: ${it.descriptionTemplate}" })
    }

    private fun assertFixes(code: String, expected: String) {
        myFixture.configureByText("main.phel", code)
        myFixture.enableInspections(PhelUnknownPhpImportInspection::class.java)
        val fix = myFixture.getAllQuickFixes().single { it.text == "Change to 'App.Foo'" }

        assertEquals(expected, myFixture.getIntentionPreviewText(fix))
        myFixture.launchAction(fix)
        myFixture.checkResult(expected)
    }
}
