package org.phellang.integration.run

import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.search.GlobalSearchScope
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.run.test.PhelTestLocator

class PhelTestLocatorTest : PhelIntegrationTestCase() {

    private val testFile = """
        (ns app\core-test
          (:require phel\test :refer [deftest is]))

        (deftest adds
          (is (= 2 (+ 1 1))))

        (deftest subtracts
          (is (= 0 (- 1 1))))
    """.trimIndent()

    private fun locate(path: String) =
        PhelTestLocator.getLocation("phel", path, project, GlobalSearchScope.projectScope(project))

    fun testLocatesADeftestByItsNamespaceAndName() {
        myFixture.addFileToProject("tests/core_test.phel", testFile)

        val locations = locate("app\\core-test/adds")

        assertEquals(1, locations.size)
        val element = locations.single().psiElement
        assertInstanceOf(element, PhelSymbol::class.java)
        assertEquals("adds", element.text)
    }

    fun testLocatesTheNamedTestRatherThanTheFirst() {
        myFixture.addFileToProject("tests/core_test.phel", testFile)

        assertEquals("subtracts", locate("app\\core-test/subtracts").single().psiElement?.text)
    }

    fun testLocatesTheFileForASuiteWithNoTestName() {
        val file = myFixture.addFileToProject("tests/core_test.phel", testFile)

        val locations = locate("app\\core-test")

        assertEquals(1, locations.size)
        assertEquals(file, locations.single().psiElement)
    }

    /** A namespace can go on in more files, which join it with `(in-ns ...)`. */
    fun testLocatesATestInAFileThatJoinsTheNamespace() {
        val joined = myFixture.addFileToProject("tests/a_more.phel", "(in-ns app.core-test)\n(deftest multiplies (is (= 4 (* 2 2))))\n")
        val main = myFixture.addFileToProject("tests/core_test.phel", testFile)

        val test = locate("app\\core-test/multiplies").single().psiElement
        assertEquals("multiplies", test?.text)
        assertEquals(joined, test?.containingFile)
        assertEquals("adds", locate("app\\core-test/adds").single().psiElement?.text)
        assertEquals("a suite opens the file with the ns form", main, locate("app\\core-test").single().psiElement)
    }

    fun testTheFilesOfOtherNamespacesAreNotParsed() {
        myFixture.addFileToProject("tests/core_test.phel", testFile)
        val other = myFixture.addFileToProject("src/other.phel", "(ns app.other)\n(defn adds [] 1)\n") as PsiFileImpl

        assertEmpty(locate("app\\core-test/never-written"))

        assertFalse(other.isContentsLoaded)
    }

    fun testStaysInTheGivenScope() {
        val main = myFixture.addFileToProject("tests/core_test.phel", testFile)
        val elsewhere = GlobalSearchScope.notScope(GlobalSearchScope.fileScope(main))

        assertEmpty(PhelTestLocator.getLocation("phel", "app\\core-test/adds", project, elsewhere))
    }

    fun testReturnsNothingForAnUnknownTest() {
        myFixture.addFileToProject("tests/core_test.phel", testFile)

        assertEmpty(locate("app\\core-test/never-written"))
    }

    fun testReturnsNothingForAnUnknownNamespace() {
        myFixture.addFileToProject("tests/core_test.phel", testFile)

        assertEmpty(locate("app\\nowhere/adds"))
    }

    fun testDeclinesAnotherProtocol() {
        myFixture.addFileToProject("tests/core_test.phel", testFile)

        assertEmpty(
            PhelTestLocator.getLocation("java", "app\\core-test/adds", project, GlobalSearchScope.projectScope(project))
        )
    }
}
