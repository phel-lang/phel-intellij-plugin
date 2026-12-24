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
 * Base class for integration tests that exercise PSI/reference/inspection features.
 *
 * [BasePlatformTestCase] reuses a single light project across every test class in the
 * run, so a project-level service created by one class outlives that class. The
 * [PhelProjectSymbolIndex] service registers a VFS and a PSI-tree-change listener in its
 * constructor; once any test triggers the service (completion, arity resolution, …)
 * those listeners stay attached to the shared project's `PsiManager` and fire during the
 * *next* class's `addFileToProject`, leaving the freshly created file with empty PSI text.
 *
 * Disposing the service in tearDown drops its listeners so each class starts from a clean
 * project; the service is recreated lazily the next time it is needed.
 *
 * The index is also cleared explicitly. `Disposer` will not run `dispose()` a second time on an
 * instance it has already disposed, and `getServiceIfCreated` keeps handing back that same instance,
 * so from the second test method onward disposal alone cleared nothing and one class's definitions
 * turned up in the next class's `getAllSymbols()` (#271).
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

    /** What [inspection] reports in [file], element by element as a real run visits it. */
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

    /** The symbol where [needle] is last written in [file]. */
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
