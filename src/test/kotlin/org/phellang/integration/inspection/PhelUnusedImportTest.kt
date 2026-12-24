package org.phellang.integration.inspection

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.analysis.PhelUnusedImportFinder
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

class PhelUnusedImportTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    fun testUsedImportIsNotUnused() {
        assertFalse(isUnused("(ns app\\m\n  (:require phel\\str))\n(str/join \", \" [1 2])\n", "phel\\str"))
    }

    fun testUnusedImportIsUnused() {
        assertTrue(isUnused("(ns app\\m\n  (:require phel\\str))\n(println \"hi\")\n", "phel\\str"))
    }

    fun testImportUsedThroughItsAliasIsNotUnused() {
        assertFalse(isUnused("(ns app\\m\n  (:require phel\\str :as s))\n(s/join \", \" [1 2])\n", "phel\\str"))
    }

    fun testAliasedImportNeverUsedIsUnused() {
        assertTrue(isUnused("(ns app\\m\n  (:require phel\\str :as s))\n(println \"hi\")\n", "phel\\str"))
    }

    fun testReferredImportIsNeverUnused() {
        assertFalse(isUnused("(ns app\\m\n  (:require phel\\str :refer [join]))\n(println \"hi\")\n", "phel\\str"))
    }

    fun testImportUsedThroughAKeywordIsNotUnused() {
        assertFalse(isUnused("(ns app\\m\n  (:require phel\\str :as s))\n(println ::s/key)\n", "phel\\str"))
        assertTrue(isUnused("(ns app\\m\n  (:require phel\\str :as s))\n(println :s/key)\n", "phel\\str"))
    }

    private fun isUnused(text: String, requiredNamespace: String): Boolean {
        // One path per test: the shared light project keeps the files a class adds.
        val vf = myFixture.addFileToProject("src/unused_import_test${fileIndex++}.phel", text).virtualFile
        val phelFile = com.intellij.psi.PsiManager.getInstance(project).findFile(vf) as PhelFile
        val symbol = PsiTreeUtil.findChildrenOfType(phelFile, PhelSymbol::class.java)
            .first { it.text == requiredNamespace && PsiTreeUtil.getParentOfType(it, PhelList::class.java) != null }
        return symbol in PhelUnusedImportFinder.unusedImportsIn(phelFile)
    }
}
