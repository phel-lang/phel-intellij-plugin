package org.phellang.run.test

import com.intellij.execution.Location
import com.intellij.execution.PsiLocation
import com.intellij.execution.testframework.sm.runner.SMTestLocator
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.phelFiles
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Finds the `deftest` behind a node of the test tree, for navigation and the state of the gutter icon.
 *
 * The report has no file or line, so this searches by namespace and test name. It walks the files, because
 * [org.phellang.indexing.PhelProjectSymbolIndex] holds no `deftest`.
 */
object PhelTestLocator : SMTestLocator {

    /** The scheme in `locationHint='phel://<namespace>/<test>'`. */
    const val PROTOCOL = "phel"

    override fun getLocation(
        protocol: String,
        path: String,
        project: Project,
        scope: GlobalSearchScope,
    ): List<Location<*>> {
        if (protocol != PROTOCOL) return emptyList()

        val target = resolve(project, scope, path) ?: return emptyList()

        return listOf(PsiLocation.fromPsiElement(target))
    }

    /** `<namespace>` alone locates the file; `<namespace>/<test>` locates the `deftest` inside it. */
    private fun resolve(project: Project, scope: GlobalSearchScope, path: String): PsiElement? {
        val namespace = path.substringBeforeLast('/', missingDelimiterValue = path)
        val testName = path.substringAfterLast('/', missingDelimiterValue = "")

        val files = filesOf(project, scope, namespace)
        if (testName.isNotEmpty()) return files.firstNotNullOfOrNull { findDeftest(it, testName) }

        return files.firstOrNull { PhelNamespaceForm.findNamespaceDeclaration(it) != null } ?: files.firstOrNull()
    }

    /** The files of [namespace], those that join it with `(in-ns ...)` included. */
    private fun filesOf(project: Project, scope: GlobalSearchScope, namespace: String): Sequence<PhelFile> {
        val wanted = PhelNamespaceNames.normalizeNamespace(namespace)

        return phelFiles(project, scope)
            .filter { PhelNamespaceForm.fileNamespace(it)?.let(PhelNamespaceNames::normalizeNamespace) == wanted }
    }

    /** The symbol of the test's name, so that navigation lands there. */
    private fun findDeftest(file: PhelFile, testName: String): PsiElement? =
        file.children
            .filterIsInstance<PhelList>()
            .firstOrNull { PhelTestDetection.deftestName(it) == testName }
            ?.let { PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(it).getOrNull(1)) }
}
