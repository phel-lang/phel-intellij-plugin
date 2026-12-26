package org.phellang.integration.psi

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiFile
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.refactoring.BaseRefactoringProcessor.ConflictsInTestsException
import com.intellij.refactoring.safeDelete.SafeDeleteProcessor
import com.intellij.testFramework.EditorTestUtil.CARET_TAG
import org.phellang.annotator.validators.PhelFunctionReferenceValidator
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver
import org.phellang.inspection.PhelArityMismatchInspection
import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.inspection.PhelUnusedLetBindingInspection
import org.phellang.inspection.PhelUnusedParameterInspection
import org.phellang.inspection.PhelUnusedPrivateDefinitionInspection
import org.phellang.inspection.deprecated.PhelDeprecatedFunctionInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

/**
 * `(Person. "a")` calls the `Person` of a `defrecord`, as `(Person "a")` does. With a local it makes an object of the
 * class that the local holds. Any other name is a PHP class.
 */
class PhelConstructorCallTest : PhelIntegrationTestCase() {

    fun testItUsesTheTypeOrTheLocal() {
        assertRenames("(defrecord <caret>Person [name])\n[(Person. \"a\") (->Person \"b\") Person]", "Person", "User")
        assertRenames("(defrecord <caret>Person [name])\n[(-> \"a\" Person.) (cond-> \"a\" true Person.) #(Person. %)]", "Person", "User")
        assertRenames("(defstruct <caret>point [x y])\n[(point. 1 2) (point 1 2)]", "point", "place")
        assertRenames("(defexception <caret>my-error)\n(throw (my-error. \"a\"))", "my-error", "failure")
        assertRenames("(let [<caret>class \"DateTime\"] (class. \"now\"))", "class", "type")
        assertRenames("(defn make [<caret>class] (class. 1))", "class", "type")
    }

    fun testTheUseLeadsToIt() {
        for (use in listOf("(Per<caret>son. \"a\")", "(<caret>Person. \"a\")", "(Person<caret>. \"a\")", "(Person.<caret> \"a\")")) {
            assertRenames("(defrecord Person [name])\n$use", "Person", "User")
        }
    }

    fun testTheDotBelongsToTheNameAnywhereElse() {
        myFixture.configureByText("main.phel", "(ns app.main)\n(defstruct <caret>point [x])\n[(point. 1) (map point. [1]) point.]\n")
        myFixture.renameElementAtCaret("place")
        myFixture.checkResult("(ns app.main)\n(defstruct place [x])\n[(place. 1) (map point. [1]) point.]\n", true)

        assertRenames("(def <caret>x. 1)\n[x. (inc x.) (-> x. inc)]", "x.", "y")
        assertRenames("(let [<caret>x. 1] (inc x.))", "x.", "y")
        assertEmpty(problems("(def- x. 1)\n(println x.)", PhelUnusedPrivateDefinitionInspection()))
        assertEmpty(problems("(def x. 1)\n(println x.)", PhelUnresolvedSymbolInspection()))
        for (call in listOf("(map point. [1])", "(-> point. str)", "(@point. 1)")) {
            assertEquals(
                call,
                listOf("Cannot resolve symbol 'point.'"),
                problems("(defstruct point [x])\n$call", PhelUnresolvedSymbolInspection()),
            )
        }
    }

    fun testInOtherNamespaces() {
        val types = "(ns app.types)\n(defrecord <caret>Person [name])\n"
        val users = listOf(
            "(ns app.a (:require app.types :as t))\n(t/Person. \"a\")\n",
            "(ns app.b (:require app.types))\n[(app.types/Person. \"a\") (types/Person. \"b\")]\n",
            "(ns app.c (:require app.types :refer [Person]))\n(Person. \"a\")\n",
        )
        val files = users.mapIndexed { i, user -> myFixture.addFileToProject("src/user$i.phel", user) }
        val file = myFixture.configureByText("types.phel", types)

        myFixture.renameElementAtCaret("User")

        assertEquals(
            (users + types).joinToString("\n") { it.replace(CARET_TAG, "").replace("Person", "User") },
            (files + file).joinToString("\n", transform = PsiFile::getText),
        )
    }

    /** `Bar` is a class of PHP here, as is `Person`: the records of another namespace are not in reach. */
    fun testAPhpClassIsNoUse() {
        myFixture.addFileToProject("src/types.phel", "(ns app.types)\n(defrecord Person [name])\n(defrecord Bar [name])\n")
        val file = myFixture.configureByText("main.phel", "(ns app.main (:use Foo.Bar))\n[(Bar. 1) (Person. \"a\")]\n") as PhelFile

        for (use in listOf("Bar. ", "Person. ")) assertNull(use, symbolAtLast(file, use).reference!!.resolve())
    }

    fun testARenameOfThePhpClassKeepsTheDot() {
        val file = myFixture.configureByText("main.phel", "(ns app.main (:use Foo.Bar))\n(Bar. 1)\n") as PhelFile

        WriteCommandAction.runWriteCommandAction(project) { symbolAtLast(file, "Bar. ").reference!!.handleElementRename("Baz") }

        assertEquals("(ns app.main (:use Foo.Bar))\n(Baz. 1)\n", file.text)
    }

    fun testNoFalseWarning() {
        for (source in listOf(
            "(defstruct point [x y])\n(point. 1 2)",
            "(defexception my-error)\n(throw (my-error. \"a\"))",
            "(let [class \"DateTime\"] (class. \"now\"))",
            "(defn make [class] (class. 1))",
            "(defstruct ^:private point [x y])\n(point. 1 2)",
            // The compiler takes a name that nothing defines for a class of PHP.
            "[(stdClass.) (new stdClass)]",
        )) {
            for (inspection in listOf(
                PhelUnresolvedSymbolInspection(),
                PhelUnusedLetBindingInspection(),
                PhelUnusedParameterInspection(),
                PhelUnusedPrivateDefinitionInspection(),
            )) {
                assertEquals("$inspection for $source", emptyList<String>(), problems(source, inspection))
            }
        }
    }

    fun testANameThatIsNoClassIsReported() {
        assertEquals(listOf("Cannot resolve symbol 'my-error'"), problems("(my-error. 1)", PhelUnresolvedSymbolInspection()))
        assertEquals(listOf("Cannot resolve symbol 'missing'"), problems("(new Foo missing)", PhelUnresolvedSymbolInspection()))
    }

    fun testATypeOfAnotherNamespaceIsKnown() {
        myFixture.addFileToProject("src/types.phel", "(ns app.types)\n(defstruct point [x y])\n")
        val file = myFixture.configureByText(
            "main.phel",
            "(ns app.main (:require app.types :as t phel.http :as h))\n[(t/point. 1 2) (h/uri. 1 2 3 4 5 6 7) (t/pont. 1 2)]\n",
        ) as PhelFile
        val problemsOf = { call: String ->
            PhelFunctionReferenceValidator.validateFunctionReference(symbolAtLast(file, call)).map { it.message }
        }

        assertEmpty(problemsOf("t/point."))
        assertEmpty(problemsOf("h/uri."))
        assertEquals(listOf("Cannot resolve function 'pont' in namespace 't'"), problemsOf("t/pont."))
    }

    fun testHoverShowsWhatIsCalled() {
        val file = myFixture.configureByText(
            "main.phel",
            "(ns app.main (:require phel.http :as h))\n(defstruct point [x y])\n[(point 1 2) (point. 1 2) h/uri (h/uri. 1 2 3 4 5 6 7)]\n",
        ) as PhelFile
        val hoverOn = { name: String ->
            symbolAtLast(file, name).let { PhelSymbolDocumentationResolver().resolveDocumentation(it, it) }
        }

        assertTrue(hoverOn("point.").orEmpty(), hoverOn("point.").orEmpty().contains("(point x y)"))
        assertEquals(hoverOn("point 1"), hoverOn("point."))
        assertEquals(hoverOn("h/uri "), hoverOn("h/uri."))
    }

    fun testTheArgumentsAreCounted() {
        assertEquals(1, problems("(defstruct point [x y])\n[(point. 1) (point. 1 2)]", PhelArityMismatchInspection()).size)
        assertEquals(1, problems("(inc. 1 2 3)", PhelArityMismatchInspection()).size)
        assertEquals(0, problems("(let [inc \"DateTime\"] (inc. 1 2 3))", PhelArityMismatchInspection()).size)
    }

    fun testAFunctionOfTheFileIsNotTheDeprecatedOne() {
        assertEquals(1, problems("(to-php-array. 1)", PhelDeprecatedFunctionInspection()).size)
        assertEmpty(problems("(defn to-php-array [x] x)\n(to-php-array. 1)", PhelDeprecatedFunctionInspection()))
    }

    fun testSafeDeleteSeesTheUse() {
        myFixture.configureByText("main.phel", "(ns app.main)\n(defrecord <caret>Person [name])\n(Person. \"a\")\n")

        val question = runCatching(::safeDeleteAtCaret).exceptionOrNull()

        assertTrue("$question", question is ConflictsInTestsException)
    }

    fun testSafeDeleteDoesNotAskForAPhpClass() {
        myFixture.addFileToProject("src/other.phel", "(ns app.other (:use App.Person))\n(Person. \"a\")\n")
        myFixture.configureByText("main.phel", "(ns app.main)\n(defrecord <caret>Person [name])\n")

        safeDeleteAtCaret()

        myFixture.checkResult("(ns app.main)\n", true)
    }

    fun testTheUsagesOfATypeHaveIt() {
        myFixture.configureByText("main.phel", "(ns app.main)\n(defrecord <caret>Person [name])\n[(Person. \"a\") (Person. \"b\")]\n")

        assertEquals(listOf("Person.", "Person."), ReferencesSearch.search(elementAtCaret()).findAll().map { it.element.text })
    }

    private fun assertRenames(source: String, name: String, newName: String) {
        myFixture.configureByText("main.phel", "(ns app.main)\n$source\n")

        myFixture.renameElementAtCaret(newName)

        myFixture.checkResult("(ns app.main)\n${source.replace(CARET_TAG, "").replace(name, newName)}\n", true)
    }

    private fun safeDeleteAtCaret() =
        SafeDeleteProcessor.createInstance(project, null, arrayOf(elementAtCaret()), false, false, true).run()

    private fun elementAtCaret() =
        TargetElementUtil.findTargetElement(myFixture.editor, TargetElementUtil.getInstance().allAccepted)!!

    private fun problems(source: String, inspection: LocalInspectionTool): List<String> =
        problemsIn(myFixture.configureByText("main.phel", "(ns app.main)\n$source\n"), inspection).map { it.descriptionTemplate }
}
