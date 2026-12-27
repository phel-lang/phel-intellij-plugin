package org.phellang.integration

import com.intellij.codeInsight.intention.EmptyIntentionAction
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.codeInspection.InspectionEngine
import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.LocalInspectionEP
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ex.LocalInspectionToolWrapper
import com.intellij.lang.documentation.ide.IdeDocumentationTargetProvider
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.text.StringUtil
import com.intellij.platform.backend.documentation.DocumentationTarget
import com.intellij.platform.backend.documentation.impl.computeDocumentationBlocking
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.InspectionTestUtil
import com.intellij.testFramework.PsiTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import java.io.File

abstract class PhelIntegrationTestCase : BasePlatformTestCase() {

    /**
     * Runs [check] with a file of the Phel package in a `vendor/` that the project excludes, as most do.
     * [root] is the folder of the `composer.json`: empty, or a path that ends with a slash.
     */
    protected fun withExcludedPhelFile(name: String, text: String, root: String = "", check: () -> Unit) {
        myFixture.addFileToProject("${root}composer.json", "{}")
        val file = myFixture.addFileToProject("${root}vendor/phel-lang/phel-lang/src/phel/$name", text).virtualFile
        val vendor = generateSequence(file) { it.parent }.first { it.name == "vendor" }
        PsiTestUtil.addExcludedRoot(module, vendor)

        try {
            check()
        } finally {
            PsiTestUtil.removeExcludedRoot(module, vendor)
        }
    }

    /** Puts a shell script in the place of the project's `phel` until the test ends. */
    protected fun installPhel(script: String): File {
        val base = File(project.basePath!!)
        val phel = File(base, "bin/phel")
        phel.parentFile.mkdirs()
        phel.writeText("#!/bin/sh\n$script\n")
        phel.setExecutable(true)
        Disposer.register(testRootDisposable) {
            phel.parentFile.deleteRecursively()
            base.delete()
        }

        return phel
    }

    protected val registeredInspections: List<LocalInspectionEP>
        get() = LocalInspectionEP.LOCAL_INSPECTION.extensionList.filter { it.language == "Phel" }

    /** What the inspection says about [file]. Fails when the plugin does not register it. */
    protected fun problemsIn(file: PsiFile, inspection: Class<out LocalInspectionTool>): List<ProblemDescriptor> {
        val tool = LocalInspectionToolWrapper(InspectionTestUtil.instantiateTool(inspection))
        val context = InspectionManager.getInstance(project).createNewGlobalContext()

        return InspectionEngine.runInspectionOnFile(file, tool, context).sortedBy { it.psiElement.textOffset }
    }

    /** The text of the popup that the IDE shows on hover at [offset] of the open file, or null without one. */
    protected fun hoverAt(offset: Int): String? =
        hoverHtmlAt(offset)?.let { StringUtil.removeHtmlTags(it).replace(Regex("\\s+"), " ").trim() }

    protected fun hoverHtmlAt(offset: Int): String? =
        hoverTargetAt(offset)?.let { computeDocumentationBlocking(it.createPointer()) }?.html

    /** The HTML of the short text on Ctrl and hover. */
    protected fun hintAt(offset: Int): String? = hoverTargetAt(offset)?.computeDocumentationHint()

    private fun hoverTargetAt(offset: Int): DocumentationTarget? =
        IdeDocumentationTargetProvider.getInstance(project)
            .documentationTargets(myFixture.editor, myFixture.file, offset).firstOrNull()

    /** The quick fixes for everything that is marked in the open file. */
    protected fun quickFixes(): List<IntentionAction> =
        // A mark without a fix has an empty one, to which the IDE attaches the options of the inspection.
        myFixture.getAllQuickFixes().filterNot { it is EmptyIntentionAction }

    /** The IDs of the actions and groups in the [menu]. */
    protected fun actionsIn(menu: String): List<String> {
        val actions = ActionManager.getInstance()

        return (actions.getAction(menu) as DefaultActionGroup).getChildren(actions).mapNotNull(actions::getId)
    }

    protected fun symbolAtLast(file: PhelFile, needle: String): PhelSymbol =
        PsiTreeUtil.findElementOfClassAtOffset(file, file.text.lastIndexOf(needle), PhelSymbol::class.java, false)!!
}
