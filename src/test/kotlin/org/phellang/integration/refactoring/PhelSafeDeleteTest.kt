package org.phellang.integration.refactoring

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.refactoring.BaseRefactoringProcessor
import com.intellij.refactoring.safeDelete.SafeDeleteProcessor
import com.intellij.refactoring.safeDelete.SafeDeleteProcessorDelegate
import com.intellij.refactoring.safeDelete.usageInfo.SafeDeleteReferenceSimpleDeleteUsageInfo
import com.intellij.usageView.UsageInfo
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.refactoring.safedelete.PhelSafeDeleteTarget

class PhelSafeDeleteTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun configure(source: String): PhelFile {
        return myFixture.configureByText("sd${fileIndex++}.phel", source) as PhelFile
    }

    private fun definitionNamed(file: PhelFile, name: String): PhelSymbol =
        PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).first { it.text == name }

    private fun safeDelete(file: PhelFile, name: String) {
        val target = definitionNamed(file, name)
        SafeDeleteProcessor.createInstance(project, null, arrayOf(target), false, false, true).run()
    }

    /** What the IDE finds before it deletes, and lists when it stops. */
    private fun usagesOf(name: PhelSymbol): List<UsageInfo> = buildList {
        SafeDeleteProcessorDelegate.EP_NAME.extensionList.first { it.handlesElement(name) }.findUsages(name, arrayOf(name), this)
    }

    fun testNotOfferedForWhatIsNoDefinition() {
        for (code in listOf(
            "(defn f [] (let [<caret>x 1] x))", "(defn f [] (let [x 1] <caret>x))", "(defn f [<caret>param] param)",
            "(defn helper [] 1)\n(defn f [] (<caret>helper))", "(defn helper [] 1)\n(println <caret>helper)",
            "(let [x 1] (defn <caret>nested [] x))",
        )) {
            val file = configure("(ns app.m)\n$code\n")
            val name = PsiTreeUtil.getParentOfType(file.findElementAt(myFixture.caretOffset), PhelSymbol::class.java)!!

            assertFalse(code, SafeDeleteProcessor.validElement(name))
        }
    }

    fun testDeletesTheWholeDefinitionForm() {
        val file = configure("(ns app.m)\n(defn un<caret>used [x] x)\n(defn kept [] 1)\n")

        myFixture.performEditorAction("SafeDelete")

        assertEquals("(ns app.m)\n(defn kept [] 1)\n", file.text)
    }

    fun testDeletesADefRatherThanJustItsName() {
        val file = configure("(ns app\\m)\n(def answer 42)\n(defn kept [] 1)\n")

        safeDelete(file, "answer")

        assertEquals("(ns app\\m)\n(defn kept [] 1)\n", file.text)
    }

    fun testDeletesARecursiveFunction() {
        val file = configure("(ns app\\m)\n(defn countdown [n] (if (= n 0) 0 (countdown (- n 1))))\n")

        safeDelete(file, "countdown")

        assertEquals("(ns app\\m)\n", file.text)
    }

    /** The test confirms the "usages found" dialog by itself, so the resulting text alone would not show this. */
    fun testARecursiveCallIsReportedAsSafeToDelete() {
        val file = configure("(ns app\\m)\n(defn countdown [n] (if (= n 0) 0 (countdown (- n 1))))\n")
        val name = definitionNamed(file, "countdown")

        val usages = usagesOf(name)

        assertEquals("the recursive call should be the only usage found", 1, usages.size)
        val recursive = usages.single() as SafeDeleteReferenceSimpleDeleteUsageInfo
        assertTrue(
            "a call inside the form being deleted must not prompt the user",
            recursive.isSafeDelete,
        )
    }

    /** The parameter hides the definition, so nothing uses the definition. */
    fun testAParameterOfTheSameNameIsNotAUsage() {
        val file = configure("(ns app\\m)\n(def amount 1)\n(defn f [amount] amount)\n")
        val name = definitionNamed(file, "amount")

        val usages = usagesOf(name)

        assertEmpty(usages)
    }

    fun testATypeTagOfTheSameNameIsNotAUsage() {
        val file = configure("(ns app\\m)\n(defn- vector [] 1)\n(defn f [^vector v] v)\n")
        val name = definitionNamed(file, "vector")

        val usages = usagesOf(name)

        assertEmpty(usages)
    }

    fun testATypeTagThatNamesARecordIsAUsage() {
        val file = configure("(ns app\\m)\n(defrecord Person [name])\n(defn f [^?Person p] p)\n")
        val name = definitionNamed(file, "Person")

        val usages = usagesOf(name)

        assertEquals(listOf("?Person"), usages.map { it.element!!.text })
        assertFalse((usages.single() as SafeDeleteReferenceSimpleDeleteUsageInfo).isSafeDelete)
    }

    fun testRefusesWhenTheNameIsStillUsed() {
        val file = configure("(ns app\\m)\n(defn helper [] 1)\n(defn caller [] (helper))\n")

        try {
            safeDelete(file, "helper")
            fail("expected safe delete to report the remaining usage, file is now: ${file.text}")
        } catch (expected: BaseRefactoringProcessor.ConflictsInTestsException) {
            assertTrue(expected.messages.toString(), expected.messages.isNotEmpty())
        }

        assertTrue("nothing should have been deleted: ${file.text}", file.text.contains("(defn helper [] 1)"))
    }

    private val prefix: String get() = getTestName(true).lowercase()

    private fun projectFile(short: String, text: String): PhelFile =
        myFixture.addFileToProject("src/sd_$prefix/$short.phel", text) as PhelFile

    fun testAFullyQualifiedUseStopsTheDeletion() {
        val util = projectFile("util", "(ns $prefix.util)\n(defn helper [] 1)\n")
        projectFile("main", "(ns $prefix.main)\n(defn f [] ($prefix.util/helper))\n")

        try {
            safeDelete(util, "helper")
            fail("expected safe delete to report the fully qualified use, util is now: ${util.text}")
        } catch (expected: BaseRefactoringProcessor.ConflictsInTestsException) {
            assertTrue(expected.messages.toString(), expected.messages.isNotEmpty())
        }

        assertTrue("nothing should have been deleted: ${util.text}", util.text.contains("(defn helper [] 1)"))
    }

    /** The file with the `ns` form lacks the `:refer`, so the plugin cannot tell what `helper` means there. */
    fun testANameThatMeansNothingIsReportedAsAPossibleUse() {
        val util = projectFile("util", "(ns $prefix.util)\n(defn helper [] 1)\n")
        val main = projectFile("main", "(ns $prefix.main)\n(defn f [] (helper))\n")

        val usage = usagesOf(definitionNamed(util, "helper")).single() as SafeDeleteReferenceSimpleDeleteUsageInfo

        assertEquals(main, usage.element!!.containingFile)
        assertFalse("it must stop the deletion", usage.isSafeDelete)
    }

    /** The `:refer` stands in the file with the `ns` form. */
    fun testACallInAnInNsFileStopsTheDeletion() {
        val util = projectFile("util", "(ns $prefix.util)\n(defn helper [] 1)\n")
        projectFile("main", "(ns $prefix.main\n  (:require $prefix.util :refer [helper]))\n")
        val extra = projectFile("main_extra", "(in-ns $prefix.main)\n(defn g [] (helper))\n")
        val name = definitionNamed(util, "helper")

        val usages = usagesOf(name)

        val inExtra = usages.filter { it.element?.containingFile == extra }
        assertEquals("the in-ns file's call: $usages", 1, inExtra.size)
        assertFalse("it must stop the deletion", (inExtra.single() as SafeDeleteReferenceSimpleDeleteUsageInfo).isSafeDelete)
    }

    fun testNoPossibleUseWhenEverySameNamedSymbolResolves() {
        val util = projectFile("util", "(ns $prefix.util)\n(defn helper [] 1)\n")
        projectFile("other", "(ns $prefix.other)\n(defn helper [] 2)\n(defn k [] (helper))\n")
        val name = definitionNamed(util, "helper")

        val usages = usagesOf(name)

        assertEmpty(usages)
    }

    /** A use in another file whose offsets fall inside the form's range is not inside the form. */
    fun testAUseInAnotherFileAtOverlappingOffsetsStillStopsTheDeletion() {
        val util = projectFile("util", "(ns $prefix.util)\n(defn helper [] 1)\n")
        // Same `(ns ...)` line in both files, so `(helper)` starts where `(defn` does.
        val main = projectFile("main", "(ns $prefix.util)\n(helper)\n")
        val name = definitionNamed(util, "helper")
        val formRange = PhelSafeDeleteTarget.enclosingFormOf(name)!!.textRange
        val use = PsiTreeUtil.findChildrenOfType(main, PhelSymbol::class.java).last { it.text == "helper" }
        assertTrue("precondition: the use's offsets fall inside the form's range", formRange.contains(use.textRange))

        val usages = usagesOf(name)

        val fromMain = usages.single { it.element === use } as SafeDeleteReferenceSimpleDeleteUsageInfo
        assertFalse("a use in another file is never inside the deleted form", fromMain.isSafeDelete)
    }
}
