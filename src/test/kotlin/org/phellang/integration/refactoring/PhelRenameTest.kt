package org.phellang.integration.refactoring

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

class PhelRenameTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    fun testRenamingADefinitionWhoseNameCarriesATagRenamesTheName() {
        assertFullRename(
            source = "(ns app\\main)\n(defn ^map build [] {})\n(defn f [] (build))\n",
            symbolText = "build",
            newName = "make",
            expected = "(ns app\\main)\n(defn ^map make [] {})\n(defn f [] (make))\n",
        )
    }

    private fun assertFullRename(source: String, symbolText: String, newName: String, expected: String, occurrence: Int = 0) {
        val file = myFixture.configureByText("rename_full_${name}_${fileIndex++}.phel", source) as PhelFile

        val definition = PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).filter { it.text == symbolText }[occurrence]
        myFixture.renameElement(definition, newName)

        assertEquals(expected, file.text)
    }

    fun testRenamingAProtocolMethodRenamesItsCalls() {
        assertFullRename(
            source = "(ns app.main)\n(defprotocol Shape (area [this]))\n(println (area 1))\n",
            symbolText = "area",
            newName = "surface",
            expected = "(ns app.main)\n(defprotocol Shape (surface [this]))\n(println (surface 1))\n",
        )
    }

    /** Of a member of a PHP class, as in `Foo/$count`, the mark is no part of the name. Here it is. */
    fun testRenamingANameThatStartsWithADollar() {
        val user = myFixture.addFileToProject("src/rename_user.phel", "(ns app.user (:require app.main :as M))\n[M/\$x]\n")

        assertFullRename(
            source = "(ns app.main)\n(declare \$x)\n(def \$x 1)\n[\$x app.main/\$x]\n",
            symbolText = "\$x",
            newName = "\$y",
            expected = "(ns app.main)\n(declare \$y)\n(def \$y 1)\n[\$y app.main/\$y]\n",
        )
        assertEquals("(ns app.user (:require app.main :as M))\n[M/\$y]\n", user.text)
    }

    /** The value of a binding is evaluated before its name exists, so `(inc x)` reads the parameter. */
    fun testRenamingAParameterThatALetShadows() {
        val source = "(defn f [x] (let [x (inc x)] x))"

        assertFormRename(source, expected = "(defn f [y] (let [x (inc y)] x))")
        assertFormRename(source, expected = "(defn f [x] (let [y (inc x)] y))", occurrence = 1)
    }

    fun testRenamingKeepsTheSpaceAroundAName() {
        val source = "(defn   x    [a]   a)\n(let [b     (x    1)\n   c  (x\n 2), d   x   ] [x   b ,  x, x])"

        assertFormRename(source, source.replace("x", "y"))
    }

    fun testADefinitionAndAParameterOfTheSameNameAreRenamedApart() {
        val source = "(def x 1)\n(defn f [x] x)\n(defn g [] x)"

        assertFormRename(source, expected = "(def y 1)\n(defn f [x] x)\n(defn g [] y)")
        assertFormRename(source, expected = "(def x 1)\n(defn f [y] y)\n(defn g [] x)", occurrence = 1)
    }

    private fun assertFormRename(source: String, expected: String, occurrence: Int = 0) {
        val ns = "(ns app.rename$fileIndex)"

        assertFullRename("$ns\n$source\n", "x", "y", "$ns\n$expected\n", occurrence)
    }
}
