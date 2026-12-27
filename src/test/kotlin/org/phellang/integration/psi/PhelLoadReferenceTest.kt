package org.phellang.integration.psi

import com.intellij.psi.PsiManager
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhelLoadReferenceTest : PhelIntegrationTestCase() {
    fun testLoadResolvesCallerRelativeSiblingWithoutExtension() {
        myFixture.addFileToProject("src/main.phel", "(ns app\\main)\n")
        val caller = myFixture.addFileToProject("src/comments.phel", "(ns app\\comments)\n(load \"main\")\n")

        val target = resolveAtMarker(caller, "\"main\"")
        assertNotNull("(load \"main\") should resolve to a file", target)
        assertEquals("main.phel", (target as? PhelFile)?.name)
    }

    fun testLoadResolvesCallerRelativeSubdirectory() {
        myFixture.addFileToProject("src/phel/core/meta.phel", "(ns phel\\core\\meta)\n")
        val caller = myFixture.addFileToProject("src/phel/core.phel", "(ns phel\\core)\n(load \"core/meta\")\n")

        val target = resolveAtMarker(caller, "\"core/meta\"")
        assertNotNull("(load \"core/meta\") should resolve", target)
        assertEquals("meta.phel", (target as? PhelFile)?.name)
    }

    fun testLoadFileResolvesPathWithExtension() {
        myFixture.addFileToProject("src/module.phel", "(ns app\\module)\n")
        val caller = myFixture.addFileToProject("src/app.phel", "(ns app\\app)\n(load-file \"module.phel\")\n")

        val target = resolveAtMarker(caller, "\"module.phel\"")
        assertNotNull("(load-file \"module.phel\") should resolve", target)
        assertEquals("module.phel", (target as? PhelFile)?.name)
    }

    fun testLoadDoesNotResolveWhenTargetMissing() {
        val caller = myFixture.addFileToProject("src/lonely.phel", "(ns app\\lonely)\n(load \"ghost\")\n")
        val target = resolveAtMarker(caller, "\"ghost\"")
        assertNull("missing target should not resolve", target)
    }

    fun testTheLoadsOfARenamedFile() {
        val meta = myFixture.addFileToProject("phel/core/meta.phel", "(ns phel.core.meta)\n")
        val code = { name: String -> "(ns phel.core)\n(load \"core/$name\")\n(load \"/phel/core/$name\")\n(load-file \"core/$name.phel\")\n" }
        val caller = myFixture.addFileToProject("phel/core.phel", code("meta"))

        myFixture.renameElement(meta, "data.phel")

        assertEquals("data.phel", meta.name)
        assertEquals(code("data"), caller.text)
    }

    fun testARenameToAnotherTypeOfFileLeavesTheLoad() {
        val meta = myFixture.addFileToProject("phel/core/meta.phel", "(ns phel.core.meta)\n")
        val caller = myFixture.addFileToProject("phel/core.phel", "(ns phel.core)\n(load \"core/meta\")\n")

        myFixture.renameElement(meta, "meta.txt")

        assertEquals("(ns phel.core)\n(load \"core/meta\")\n", caller.text)
    }

    fun testAPathWithALeadingSlashStartsAtASourceRoot() {
        val meta = myFixture.addFileToProject("lib/meta.phel", "(ns lib.meta)\n")
        myFixture.addFileToProject("phel/lib/meta.phel", "(ns phel.lib.meta)\n")
        val caller = myFixture.addFileToProject("phel/core.phel", "(ns phel.core)\n(load \"/lib/meta\")\n")

        assertEquals(meta, resolveAtMarker(caller, "\"/lib/meta\""))
    }

    fun testThePathOfARenamedPhpFile() {
        val legacy = myFixture.addFileToProject("legacy.php", "<?php\n")
        val caller = myFixture.addFileToProject("app/main.phel", "(ns app.main (:require-file \"../legacy.php\"))\n")

        myFixture.renameElement(legacy, "old.php")

        assertEquals("(ns app.main (:require-file \"../old.php\"))\n", caller.text)
    }

    /** Phel takes no `../`: outside of its folder a path starts at a source root. */
    fun testTheLoadsOfAMovedFile() {
        myFixture.addFileToProject("phel/meta.phel", "(ns phel.meta)\n")
        val caller = myFixture.addFileToProject("phel/core.phel", "(ns phel.core)\n(load \"meta\")\n")
        listOf("phel/core", "lib").forEach(myFixture.tempDirFixture::findOrCreateDir)

        myFixture.moveFile("phel/meta.phel", "phel/core")
        assertEquals("(ns phel.core)\n(load \"core/meta\")\n", caller.text)

        myFixture.moveFile("phel/core/meta.phel", "lib")
        assertEquals("(ns phel.core)\n(load \"/lib/meta\")\n", caller.text)
    }

    fun testADiscardedFormInFrontOfThePath() {
        myFixture.addFileToProject("src/main.phel", "(ns app.main)\n")
        val caller = myFixture.addFileToProject("src/app.phel", "(ns app.app)\n(load #_\"old\" \"main\")\n")

        assertEquals("main.phel", (resolveAtMarker(caller, "\"main\"") as? PhelFile)?.name)
    }

    private fun resolveAtMarker(file: com.intellij.psi.PsiFile, marker: String): com.intellij.psi.PsiElement? {
        val phelFile = PsiManager.getInstance(project).findFile(file.virtualFile) as PhelFile
        val offset = phelFile.text.indexOf(marker) + 1 // inside the opening quote
        return phelFile.findReferenceAt(offset)?.resolve()
    }
}
