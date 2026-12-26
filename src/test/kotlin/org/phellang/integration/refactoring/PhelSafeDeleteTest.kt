package org.phellang.integration.refactoring

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.refactoring.BaseRefactoringProcessor
import com.intellij.refactoring.safeDelete.SafeDeleteProcessor
import com.intellij.refactoring.safeDelete.usageInfo.SafeDeleteReferenceSimpleDeleteUsageInfo
import com.intellij.usageView.UsageInfo
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.refactoring.PhelRefactoringSupportProvider
import org.phellang.refactoring.safedelete.PhelSafeDeleteProcessor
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

    private val provider = PhelRefactoringSupportProvider()

    fun testOfferedForATopLevelDefinition() {
        val file = configure("(ns app\\m)\n(defn greet [name] name)\n")

        assertTrue(provider.isSafeDeleteAvailable(definitionNamed(file, "greet")))
    }

    fun testNotOfferedForALetBinding() {
        val file = configure("(ns app\\m)\n(defn f [] (let [x 1] x))\n")

        assertFalse(provider.isSafeDeleteAvailable(definitionNamed(file, "x")))
    }

    fun testNotOfferedForAFunctionParameter() {
        val file = configure("(ns app\\m)\n(defn f [param] param)\n")

        assertFalse(provider.isSafeDeleteAvailable(definitionNamed(file, "param")))
    }

    fun testNotOfferedForACallInsideABody() {
        val file = configure("(ns app\\m)\n(defn helper [] 1)\n(defn f [] (helper))\n")

        val usage = PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).last { it.text == "helper" }
        assertFalse(provider.isSafeDeleteAvailable(usage))
    }

    fun testDeletesTheWholeDefinitionForm() {
        val file = configure("(ns app\\m)\n(defn unused [x] x)\n(defn kept [] 1)\n")

        safeDelete(file, "unused")

        assertEquals("(ns app\\m)\n(defn kept [] 1)\n", file.text)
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

        val usages = mutableListOf<UsageInfo>()
        PhelSafeDeleteProcessor().findUsages(name, arrayOf(name), usages)

        assertEquals("the recursive call should be the only usage found", 1, usages.size)
        val recursive = usages.single() as SafeDeleteReferenceSimpleDeleteUsageInfo
        assertTrue(
            "a call inside the form being deleted must not prompt the user",
            recursive.isSafeDelete,
        )
    }

    fun testACallFromAnotherFormIsReportedAsUnsafe() {
        val file = configure("(ns app\\m)\n(defn helper [] 1)\n(defn caller [] (helper))\n")
        val name = definitionNamed(file, "helper")

        val usages = mutableListOf<UsageInfo>()
        PhelSafeDeleteProcessor().findUsages(name, arrayOf(name), usages)

        assertEquals(1, usages.size)
        assertFalse(
            "a usage outside the deleted form must still stop the refactoring",
            (usages.single() as SafeDeleteReferenceSimpleDeleteUsageInfo).isSafeDelete,
        )
    }

    /** The parameter hides the definition, so nothing uses the definition. */
    fun testAParameterOfTheSameNameIsNotAUsage() {
        val file = configure("(ns app\\m)\n(def amount 1)\n(defn f [amount] amount)\n")
        val name = definitionNamed(file, "amount")

        val usages = mutableListOf<UsageInfo>()
        PhelSafeDeleteProcessor().findUsages(name, arrayOf(name), usages)

        assertEmpty(usages)
    }

    fun testATypeTagOfTheSameNameIsNotAUsage() {
        val file = configure("(ns app\\m)\n(defn- vector [] 1)\n(defn f [^vector v] v)\n")
        val name = definitionNamed(file, "vector")

        val usages = mutableListOf<UsageInfo>()
        PhelSafeDeleteProcessor().findUsages(name, arrayOf(name), usages)

        assertEmpty(usages)
    }

    fun testATypeTagThatNamesARecordIsAUsage() {
        val file = configure("(ns app\\m)\n(defrecord Person [name])\n(defn f [^?Person p] p)\n")
        val name = definitionNamed(file, "Person")

        val usages = mutableListOf<UsageInfo>()
        PhelSafeDeleteProcessor().findUsages(name, arrayOf(name), usages)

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

    /** An `in-ns` file calling a name the `ns` file refers: unresolved, and it still stops the deletion. */
    fun testAnUnresolvedSameNamedSymbolIsReportedAsAPossibleUse() {
        val util = projectFile("util", "(ns $prefix.util)\n(defn helper [] 1)\n")
        projectFile("main", "(ns $prefix.main\n  (:require $prefix.util :refer [helper]))\n")
        val extra = projectFile("main_extra", "(in-ns $prefix.main)\n(defn g [] (helper))\n")
        val name = definitionNamed(util, "helper")

        val usages = mutableListOf<UsageInfo>()
        PhelSafeDeleteProcessor().findUsages(name, arrayOf(name), usages)

        val inExtra = usages.filter { it.element?.containingFile == extra }
        assertEquals("the in-ns file's call: $usages", 1, inExtra.size)
        assertFalse("it must stop the deletion", (inExtra.single() as SafeDeleteReferenceSimpleDeleteUsageInfo).isSafeDelete)
    }

    fun testNoPossibleUseWhenEverySameNamedSymbolResolves() {
        val util = projectFile("util", "(ns $prefix.util)\n(defn helper [] 1)\n")
        projectFile("other", "(ns $prefix.other)\n(defn helper [] 2)\n(defn k [] (helper))\n")
        val name = definitionNamed(util, "helper")

        val usages = mutableListOf<UsageInfo>()
        PhelSafeDeleteProcessor().findUsages(name, arrayOf(name), usages)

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

        val usages = mutableListOf<UsageInfo>()
        PhelSafeDeleteProcessor().findUsages(name, arrayOf(name), usages)

        val fromMain = usages.single { it.element === use } as SafeDeleteReferenceSimpleDeleteUsageInfo
        assertFalse("a use in another file is never inside the deleted form", fromMain.isSafeDelete)
    }
}
