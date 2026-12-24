package org.phellang.language.psi

import com.intellij.openapi.project.Project
import org.phellang.language.psi.files.PhelFile

object PhelNamespaceImporter {
    fun ensureNamespaceImported(file: PhelFile, namespace: String): Boolean {
        if (PhelNamespaceNames.isNeverRequired(namespace)) {
            return true
        }

        val nsDeclaration = targetDeclaration(file) ?: return false
        val phelNamespace = PhelNamespaceNames.toPhelNamespace(namespace)

        if (PhelNamespaceUtils.isNamespaceRequired(nsDeclaration, phelNamespace)) {
            return true
        }

        return addRequireToNamespace(file.project, nsDeclaration, phelNamespace)
    }

    /** Requires [fullNamespace] unless it already is, with `:as` [alias] when one is given. */
    fun ensureNamespaceImportedByFullName(file: PhelFile, fullNamespace: String, alias: String? = null): Boolean {
        val nsDeclaration = targetDeclaration(file) ?: return false

        if (PhelNamespaceUtils.isNamespaceRequired(nsDeclaration, fullNamespace)) {
            return true
        }

        val namespace = PhelNamespaceNames.normalizeNamespace(fullNamespace)
        val spec = if (alias != null) "$namespace :as $alias" else namespace
        return addRequireToNamespace(file.project, nsDeclaration, spec)
    }

    /**
     * The `(ns ...)` form that a require for [file] goes into. For an `in-ns` file it is in another file of the
     * namespace.
     *
     * Null when there is none, or when that other file must not change: it is read-only, or [file] is the copy that a
     * quick-fix preview runs on.
     */
    private fun targetDeclaration(file: PhelFile): PhelList? {
        val declaration = PhelNamespaceUtils.environmentDeclaration(file) ?: return null
        val target = declaration.containingFile
        if (target == file) return declaration

        return declaration.takeIf { file.isPhysical && target.isWritable }
    }

    private fun addRequireToNamespace(project: Project, nsDeclaration: PhelList, namespace: String): Boolean {
        // No catch: when this fails, the platform rolls back the whole write action, the inserted name included.
        addNewRequireForm(project, nsDeclaration, namespace)
        return true
    }

    private fun addNewRequireForm(project: Project, nsDeclaration: PhelList, namespace: String) {
        val requireForm = PhelPsiFactory.createList(project, "(:require $namespace)")

        val closingParen = nsDeclaration.lastChild

        val whitespace = PhelPsiFactory.createWhitespace(project, "\n  ")
        nsDeclaration.addBefore(whitespace, closingParen)
        nsDeclaration.addBefore(requireForm, closingParen)
    }
}
