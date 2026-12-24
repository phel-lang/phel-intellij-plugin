package org.phellang.integration

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiRecursiveElementVisitor
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.PsiTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

/**
 * All test classes share one light project, so the [PhelProjectSymbolIndex] service and its listeners outlive
 * a class: live listeners can leave the next class's new files with empty PSI text. tearDown disposes the
 * service, and clears it too because `Disposer` will not run `dispose()` twice on one instance.
 */
abstract class PhelIntegrationTestCase : BasePlatformTestCase() {

    /** Runs [check] with a file of the Phel package in a `vendor/` that the project excludes, as most do. */
    protected fun withExcludedPhelFile(name: String, text: String, check: () -> Unit) {
        myFixture.addFileToProject("composer.json", "{}")
        val file = myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/$name", text).virtualFile
        val vendor = generateSequence(file) { it.parent }.first { it.name == "vendor" }
        PsiTestUtil.addExcludedRoot(module, vendor)

        try {
            check()
        } finally {
            PsiTestUtil.removeExcludedRoot(module, vendor)
        }
    }

    protected fun problemsIn(file: PsiFile, inspection: LocalInspectionTool): List<ProblemDescriptor> {
        val holder = ProblemsHolder(InspectionManager.getInstance(project), file, true)
        val visitor = inspection.buildVisitor(holder, true)
        file.accept(object : PsiRecursiveElementVisitor() {
            override fun visitElement(element: PsiElement) {
                element.accept(visitor)
                super.visitElement(element)
            }
        })

        return holder.results
    }

    protected fun symbolAtLast(file: PhelFile, needle: String): PhelSymbol =
        PsiTreeUtil.findElementOfClassAtOffset(file, file.text.lastIndexOf(needle), PhelSymbol::class.java, false)!!

    override fun tearDown() {
        try {
            project.getServiceIfCreated(PhelProjectSymbolIndex::class.java)?.let { index ->
                index.clear()
                Disposer.dispose(index)
            }
        } finally {
            super.tearDown()
        }
    }
}
