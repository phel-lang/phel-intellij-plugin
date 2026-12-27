package org.phellang.integration.psi

import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.files.PhelFile

class PhelNamespaceFilesTest : PhelIntegrationTestCase() {

    private val prefix: String get() = getTestName(true).lowercase()

    private fun ns(short: String) = "$prefix.$short"

    private fun phel(short: String, text: String): PhelFile =
        myFixture.addFileToProject("src/$prefix/$short.phel", text) as PhelFile

    private fun paths(files: List<PsiFile>): Set<String> = files.mapNotNull { it.virtualFile?.path }.toSet()

    private fun edit(file: PsiFile, from: String, to: String) {
        val documentManager = PsiDocumentManager.getInstance(project)
        val document = documentManager.getDocument(file)!!
        WriteCommandAction.runWriteCommandAction(project) {
            val at = document.text.indexOf(from)
            document.replaceString(at, at + from.length, to)
        }
        documentManager.commitDocument(document)
    }

    fun testEveryFileThatDeclaresANamespaceIsOneOfItsFiles() {
        val main = phel("d", "(ns ${ns("d")})\n")
        val extra = phel("d_extra", "(in-ns ${ns("d")})\n")
        phel("other", "(ns ${ns("other")})\n")

        assertEquals(paths(listOf(main, extra)), paths(PhelNamespaceFiles.filesOf(project, ns("d"))))
    }

    fun testANewFileJoinsItsNamespace() {
        val first = phel("e", "(ns ${ns("e")})\n")
        assertEquals(paths(listOf(first)), paths(PhelNamespaceFiles.filesOf(project, ns("e"))))

        val second = phel("e_extra", "(in-ns ${ns("e")})\n")

        assertEquals(paths(listOf(first, second)), paths(PhelNamespaceFiles.filesOf(project, ns("e"))))
    }

    fun testChangingTheNsFormMovesTheFile() {
        val file = phel("f", "(ns ${ns("f")})\n")
        assertEquals(paths(listOf(file)), paths(PhelNamespaceFiles.filesOf(project, ns("f"))))

        edit(file, ns("f"), ns("g"))

        assertEmpty(PhelNamespaceFiles.filesOf(project, ns("f")))
        assertEquals(paths(listOf(file)), paths(PhelNamespaceFiles.filesOf(project, ns("g"))))
    }

    fun testADeletedFileLeavesItsNamespace() {
        val file = phel("h", "(ns ${ns("h")})\n")
        assertEquals(paths(listOf(file)), paths(PhelNamespaceFiles.filesOf(project, ns("h"))))

        WriteAction.runAndWait<Throwable> { file.virtualFile.delete(this) }

        assertEmpty(PhelNamespaceFiles.filesOf(project, ns("h")))
    }

    fun testTheImportersOfANamespaceAreTheFilesThatRequireIt() {
        val aliased = phel("j_alias", "(ns ${ns("j_alias")}\n  (:require ${ns("j")} :as j))\n")
        val referring = phel("j_refer", "(ns ${ns("j_refer")}\n  (:require ${ns("j")} :refer [x]))\n")
        phel("j_unrelated", "(ns ${ns("j_unrelated")}\n  (:require ${ns("k")} :as k))\n")

        assertEquals(paths(listOf(aliased, referring)), paths(PhelNamespaceFiles.importersOf(project, ns("j"))))
    }

    fun testFilesAreFoundByShortNamespace() {
        val one = phel("l1", "(ns $prefix.one.l$prefix)\n")
        val two = phel("l2", "(ns $prefix.two.l$prefix)\n")

        assertEquals(paths(listOf(one, two)), paths(PhelNamespaceFiles.filesWithShortNamespace(project, "l$prefix")))
    }

    /** `schema/coercer.phel` declares `phel.schema.coercer`: it is no file of `phel.schema`. */
    fun testAStandardLibraryNamespaceLeavesOutItsSubNamespaces() {
        myFixture.addFileToProject("composer.json", "{}")
        val schema = myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/schema.phel", "(ns phel.schema)\n")
        myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/schema/coercer.phel", "(ns phel.schema.coercer)\n")

        assertEquals(listOf(schema.virtualFile.path), PhelNamespaceFiles.filesOf(project, "phel.schema").map { it.virtualFile.path })
    }

    fun testPhelCoreIncludesItsInNsBuckets() {
        myFixture.addFileToProject("composer.json", "{}")
        val core = myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/core.phel", "(ns phel.core)\n")
        val bucket = myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/core/defs.phel", "(in-ns phel.core)\n")

        val found = paths(PhelNamespaceFiles.filesOf(project, "phel.core"))
        assertTrue("both the root file and the in-ns bucket: $found", found.containsAll(paths(listOf(core, bucket))))
    }

    /** Vendor files are found by path, so an excluded `vendor/` still has them; listed once either way. */
    fun testAStandardLibraryNamespaceIncludesItsVendorFilesOnce() {
        myFixture.addFileToProject("composer.json", "{}")
        val string = myFixture.addFileToProject("vendor/phel-lang/phel-lang/src/phel/string.phel", "(ns phel.string)\n")

        assertEquals(listOf(string.virtualFile.path), PhelNamespaceFiles.filesOf(project, "phel.string").map { it.virtualFile.path })
    }

    fun testAClojureNameStandsForThePhelNamespaceOfTheProject() {
        val string = myFixture.addFileToProject("src/phel/string.phel", "(ns phel.string)\n")

        assertEquals(listOf(string.virtualFile.path), PhelNamespaceFiles.filesOf(project, "clojure.string").map { it.virtualFile.path })
    }
}
