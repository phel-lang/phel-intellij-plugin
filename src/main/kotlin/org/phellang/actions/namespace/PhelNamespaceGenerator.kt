package org.phellang.actions.namespace

import com.intellij.psi.PsiDirectory

class PhelNamespaceGenerator {

    private companion object {
        val SKIP_COMMON_ROOT_DIRECTORIES = listOf("src", "main", "resources", "phel", "public", "root", "tests")
    }

    fun generateNamespace(dir: PsiDirectory, fileName: String): String {
        val project = dir.project
        val projectBasePath = project.basePath ?: return getFileNameWithoutExtension(fileName)

        val pathParts = extractPathParts(dir, projectBasePath) + getFileNameWithoutExtension(fileName)

        return pathParts.joinToString(".")
    }

    private fun extractPathParts(dir: PsiDirectory, projectBasePath: String): List<String> {
        val currentPath = dir.virtualFile.path
        val relativePath = if (currentPath.startsWith(projectBasePath)) {
            currentPath.substring(projectBasePath.length).trimStart('/')
        } else {
            dir.name
        }

        return relativePath.split('/')
            .filter { it.isNotEmpty() }
            .dropWhile { it in SKIP_COMMON_ROOT_DIRECTORIES }
    }

    private fun getFileNameWithoutExtension(fileName: String): String {
        return fileName.substringBeforeLast('.')
    }
}
