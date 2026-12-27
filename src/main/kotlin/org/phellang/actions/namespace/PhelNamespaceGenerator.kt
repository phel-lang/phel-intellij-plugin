package org.phellang.actions.namespace

import com.intellij.psi.PsiDirectory

class PhelNamespaceGenerator {

    private companion object {
        val SKIP_COMMON_ROOT_DIRECTORIES = listOf("src", "main", "resources", "phel", "public", "root", "tests")
    }

    fun generateNamespace(dir: PsiDirectory, fileName: String): String =
        generateNamespace(dir.project.basePath, dir.virtualFile.path, fileName)

    fun generateNamespace(projectPath: String?, directoryPath: String, fileName: String): String {
        val name = fileName.removeSuffix(".phel")
        if (projectPath == null) return name

        return (extractPathParts(projectPath, directoryPath) + name).joinToString(".")
    }

    private fun extractPathParts(projectPath: String, directoryPath: String): List<String> {
        val project = projectPath.trimEnd('/') + "/"
        val directory = "$directoryPath/"
        val relativePath =
            if (directory.startsWith(project)) directory.removePrefix(project) else directoryPath.substringAfterLast('/')

        return relativePath.split('/')
            .filter { it.isNotEmpty() }
            .dropWhile { it in SKIP_COMMON_ROOT_DIRECTORIES }
    }
}
