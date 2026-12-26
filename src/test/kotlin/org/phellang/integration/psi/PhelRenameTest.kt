package org.phellang.integration.psi

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiManager
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

class PhelRenameTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    fun testQualifiedSymbolRenamesOnlyTheNamePart() {
        assertRename(
            source = "(ns app\\main)\n(defn f [] (math/square 5))\n",
            symbolText = "math/square",
            newName = "cube",
            expected = "math/cube",
        )
    }

    fun testAliasedQualifierIsPreserved() {
        assertRename(
            source = "(ns app\\main (:require phel\\string :as s))\n(defn f [t] (s/upper-case t))\n",
            symbolText = "s/upper-case",
            newName = "trim",
            expected = "s/trim",
        )
    }

    fun testUnqualifiedSymbolIsRenamedWhole() {
        assertRename(
            source = "(ns app\\main)\n(defn f [] (helper 5))\n",
            symbolText = "helper",
            newName = "worker",
            expected = "worker",
        )
    }

    fun testBackslashPhpQualifierIsPreserved() {
        // `\` separates the parts of a PHP class name; only the part after `/` renames.
        assertRename(
            source = "(ns app\\main (:use \\DateTime))\n(defn f [] (DateTime/createFromFormat))\n",
            symbolText = "DateTime/createFromFormat",
            newName = "now",
            expected = "DateTime/now",
        )
    }

    /** Runs the whole rename refactoring: the reference search decides which occurrences change. */
    fun testRenamingADefinitionLeavesATagOfTheSameNameAlone() {
        assertFullRename(
            source = "(ns app\\main)\n(defn map [] 1)\n(defn f [^map m] (map))\n",
            symbolText = "map",
            newName = "build-map",
            expected = "(ns app\\main)\n(defn build-map [] 1)\n(defn f [^map m] (build-map))\n",
        )
    }

    fun testRenamingABindingLeavesATagOfTheSameNameAlone() {
        assertFullRename(
            source = "(ns app\\main)\n(defn f [] (let [vector 1] (fn [^vector v] (+ vector v))))\n",
            symbolText = "vector",
            newName = "n",
            expected = "(ns app\\main)\n(defn f [] (let [n 1] (fn [^vector v] (+ n v))))\n",
        )
    }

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

    private fun assertRename(source: String, symbolText: String, newName: String, expected: String) {
        // One path per class: files of other classes stay in the shared light project.
        val vFile = myFixture.addFileToProject("src/rename_test.phel", source).virtualFile
        val phelFile = PsiManager.getInstance(project).findFile(vFile) as PhelFile

        val symbol = PsiTreeUtil.findChildrenOfType(phelFile, PhelSymbol::class.java)
            .first { it.text == symbolText }
        val reference = symbol.reference ?: error("symbol '$symbolText' has no reference")

        WriteCommandAction.runWriteCommandAction(project) {
            reference.handleElementRename(newName)
        }

        val renamed = PsiTreeUtil.findChildrenOfType(phelFile, PhelSymbol::class.java)
            .map { it.text }
        assertTrue(
            "expected a symbol named '$expected' after rename, got: $renamed",
            renamed.contains(expected),
        )
        assertFalse(
            "the original '$symbolText' should be gone after rename, got: $renamed",
            renamed.contains(symbolText),
        )
    }

    fun testRenamingATypeRenamesTheFunctionsItDefines() {
        assertFullRename(
            source = "(ns app.main)\n(defrecord Person [name])\n(println (->Person \"a\") (map->Person {}) (Person? 1) Person)\n",
            symbolText = "Person",
            newName = "User",
            expected = "(ns app.main)\n(defrecord User [name])\n(println (->User \"a\") (map->User {}) (User? 1) User)\n",
        )
    }

    /** The editor renames what the reference at the caret leads to, and that of a definition leads to its uses. */
    fun testRenamingATypeAtTheCaretWithOneUseOfItsName() {
        myFixture.configureByText(
            "rename_at_caret.phel",
            "(ns app.main)\n(defrecord <caret>Person [name])\n(println (->Person \"a\") (map->Person {}) (Person? 1) Person)\n",
        )
        myFixture.renameElementAtCaret("User")

        assertEquals(
            "(ns app.main)\n(defrecord User [name])\n(println (->User \"a\") (map->User {}) (User? 1) User)\n",
            myFixture.file.text,
        )
    }

    fun testRenamingAProtocolMethodRenamesItsCalls() {
        assertFullRename(
            source = "(ns app.main)\n(defprotocol Shape (area [this]))\n(println (area 1))\n",
            symbolText = "area",
            newName = "surface",
            expected = "(ns app.main)\n(defprotocol Shape (surface [this]))\n(println (surface 1))\n",
        )
    }

    fun testRenamingANamespaceLeavesADefinitionOfItsNameAlone() {
        assertFullRename(
            source = "(ns config)\n(def config 1)\n(println config)\n",
            symbolText = "config",
            newName = "settings",
            expected = "(ns settings)\n(def config 1)\n(println config)\n",
        )
    }

    fun testRenamingARequiredNamespaceLeavesADefinitionOfItsNameAlone() {
        assertFullRename(
            source = "(ns app.main (:require [loader :as l]))\n(def loader 1)\n(println loader)\n",
            symbolText = "loader",
            newName = "reader",
            expected = "(ns app.main (:require [reader :as l]))\n(def loader 1)\n(println loader)\n",
        )
    }

    fun testRenamingADefinitionLeavesANamespaceOfItsNameAlone() {
        assertFullRename(
            source = "(ns config (:require loader))\n(def config 1)\n(println config)\n",
            symbolText = "config",
            newName = "settings",
            expected = "(ns config (:require loader))\n(def settings 1)\n(println settings)\n",
            occurrence = 1,
        )
    }

    fun testRenamingAKeyWithANamespaceKeepsTheNamespace() {
        assertFullRename(
            source = "(ns app.main)\n(let [{:keys [user/id]} {:user/id 1}] (println id))\n",
            symbolText = "user/id",
            newName = "uid",
            expected = "(ns app.main)\n(let [{:keys [user/uid]} {:user/id 1}] (println uid))\n",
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

    fun testRenamingALetfnFunctionRenamesItsCalls() {
        assertFullRename(
            source = "(ns app.main)\n(letfn [(twice [x] (* 2 x))] (twice 1))\n",
            symbolText = "twice",
            newName = "double",
            expected = "(ns app.main)\n(letfn [(double [x] (* 2 x))] (double 1))\n",
        )
    }

    fun testRenamingAParameterLeavesOtherFunctionsAlone() {
        assertFormRename(
            source = "(defn f [x] x)\n(defn g [] (let [x 1] x))",
            expected = "(defn f [y] y)\n(defn g [] (let [x 1] x))",
        )
    }

    /** `:reduce [acc init]` evaluates `init` in front of the loop, so its `x` is the parameter. */
    fun testRenamingAParameterThatTheStartOfAReduceReads() {
        assertFormRename(
            source = "(defn f [x xs] (for [x :in xs :reduce [acc x]] (+ acc x)))",
            expected = "(defn f [y xs] (for [x :in xs :reduce [acc y]] (+ acc x)))",
        )
    }

    fun testRenamingAParameterLeavesTheOtherAritiesAlone() {
        assertFormRename(source = "(defn f ([x] x) ([x z] (+ x z)))", expected = "(defn f ([y] y) ([x z] (+ x z)))")
    }

    /** The value of a binding is evaluated before its name exists, so `(inc x)` reads the parameter. */
    fun testRenamingAParameterThatALetShadows() {
        val source = "(defn f [x] (let [x (inc x)] x))"

        assertFormRename(source, expected = "(defn f [y] (let [x (inc y)] x))")
        assertFormRename(source, expected = "(defn f [x] (let [y (inc x)] y))", occurrence = 1)
    }

    fun testRenamingANameThatTheSameLetBindsAgain() {
        val source = "(defn f [] (let [x 1 x (inc x)] x))"

        assertFormRename(source, expected = "(defn f [] (let [y 1 x (inc y)] x))")
        assertFormRename(source, expected = "(defn f [] (let [x 1 y (inc x)] y))", occurrence = 1)
    }

    fun testRenamingAParameterThatALoopShadows() {
        assertFormRename(
            source = "(defn f [x] (for [x :in x :let [z x] :when x] x))",
            expected = "(defn f [y] (for [x :in y :let [z x] :when x] x))",
        )
        assertFormRename(source = "(defn f [x] (foreach [k x x] x))", expected = "(defn f [y] (foreach [k x y] x))")
    }

    /** The `else` of an `if-let` runs without the binding. */
    fun testRenamingAParameterThatAnIfLetShadows() {
        for (form in listOf("if-let", "if-some")) {
            assertFormRename(
                source = "(defn f [x] ($form [x (first x)] x (count x)))",
                expected = "(defn f [y] ($form [x (first y)] x (count y)))",
            )
        }
    }

    fun testRenamingAParameterThatAThreadedNameShadows() {
        assertFormRename(source = "(defn f [x] (as-> x x (inc x)))", expected = "(defn f [y] (as-> y x (inc x)))")
    }

    fun testRenamingACaughtExceptionLeavesTheOtherCatchAlone() {
        assertFormRename(
            source = "(defn f [] (try 1 (catch Exception x x)) (try 2 (catch Exception x x)))",
            expected = "(defn f [] (try 1 (catch Exception y y)) (try 2 (catch Exception x x)))",
        )
    }

    fun testRenamingAParameterThatATemplateDefines() {
        assertFormRename(
            source = "(defmacro m [x] `(def ~x (g ~x)))\n(def x 1)",
            expected = "(defmacro m [y] `(def ~y (g ~y)))\n(def x 1)",
        )
    }

    fun testRenamingAFieldThatAMethodReads() {
        assertFormRename(
            source = "(defstruct s [x] Shape (area [this] (* x x)) (width [x] x))\n(def x 1)",
            expected = "(defstruct s [y] Shape (area [this] (* y y)) (width [x] x))\n(def x 1)",
        )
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
