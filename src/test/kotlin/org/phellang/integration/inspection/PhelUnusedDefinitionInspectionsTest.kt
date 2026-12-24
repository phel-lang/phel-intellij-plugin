package org.phellang.integration.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import org.phellang.inspection.PhelUnusedImportInspection
import org.phellang.inspection.PhelUnusedParameterInspection
import org.phellang.inspection.PhelUnusedPrivateDefinitionInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhelUnusedDefinitionInspectionsTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun inspect(tool: LocalInspectionTool, source: String): List<String> {
        val file = myFixture.configureByText("u${fileIndex++}.phel", source) as PhelFile

        return problemsIn(file, tool).map { it.descriptionTemplate }
    }

    private fun privateDefinitions(source: String) = inspect(PhelUnusedPrivateDefinitionInspection(), source)

    fun testReportsAPrivateDefinitionNothingCalls() {
        val problems = privateDefinitions("(ns app\\a)\n(defn- helper [x] (* x 2))\n")

        assertEquals(listOf("Private definition 'helper' is never used."), problems)
    }

    fun testDoesNotReportAPrivateDefinitionThatIsCalled() {
        assertEmpty(privateDefinitions("(ns app\\a)\n(defn- helper [x] (* x 2))\n(defn run [] (helper 1))\n"))
    }

    /** Each definition's name is another symbol spelling the other's, which counts as a use. */
    fun testDoesNotReportAPrivateDefinitionDeclaredTwice() {
        assertEmpty(privateDefinitions("(ns app\\a)\n(def- x 1)\n(def- x 2)\n"))
    }

    /** `^vector` names a type, so it is no call of a private definition called `vector`. */
    fun testReportsAPrivateDefinitionOnlyATypeTagSpells() {
        val problems = privateDefinitions("(ns app\\a)\n(defn- vector [] 1)\n(defn run [^vector v] v)\n")

        assertEquals(listOf("Private definition 'vector' is never used."), problems)
    }

    /**
     * A return tag on the name, as in phel-lang's `docs/examples/04_functions-recursion.phel`: the name is `shout`.
     */
    fun testDoesNotReportACalledPrivateDefinitionWhoseNameCarriesATag() {
        assertEmpty(privateDefinitions("(ns app\\a)\n(defn- ^string shout [^string m] (str m \"!\"))\n(defn run [] (shout \"hi\"))\n"))
    }

    fun testReportsAnUncalledPrivateDefinitionByItsNameNotItsTag() {
        val problems = privateDefinitions("(ns app\\a)\n(defn- ^string shout [^string m] (str m \"!\"))\n")

        assertEquals(listOf("Private definition 'shout' is never used."), problems)
    }

    fun testDoesNotReportAPublicDefinition() {
        assertEmpty(privateDefinitions("(ns app\\a)\n(defn helper [x] (* x 2))\n"))
    }

    fun testRecognisesThePrivateMetadataFlag() {
        val problems = privateDefinitions("(ns app\\a)\n(def ^:private limit 10)\n")

        assertEquals(listOf("Private definition 'limit' is never used."), problems)
    }

    fun testDoesNotReportARecursivePrivateDefinition() {
        assertEmpty(privateDefinitions("(ns app\\a)\n(defn- countdown [n] (if (zero? n) 0 (countdown (dec n))))\n"))
    }

    fun testDoesNotReportAPrivateDefinitionThatAnotherFileOfTheNamespaceUses() {
        myFixture.addFileToProject("shape/more.phel", "(in-ns app.shape)\n(defn run [] (helper 1))\n")
        assertEmpty(privateDefinitions("(ns app.shape)\n(defn- helper [x] (* x 2))\n"))

        myFixture.addFileToProject("colour.phel", "(ns app.colour)\n(defn run [] (helper 1))\n")
        assertEmpty(privateDefinitions("(in-ns app.colour)\n(defn- helper [x] (* x 2))\n"))
    }

    fun testReportsAPrivateDefinitionOnceTheOtherFileNoLongerUsesIt() {
        val other = myFixture.addFileToProject("shape/more.phel", "(in-ns app.shape)\n(defn run [] (helper 1))\n")
        val file = myFixture.configureByText("shape.phel", "(ns app.shape)\n(defn- helper [x] (* x 2))\n")
        val inspection = PhelUnusedPrivateDefinitionInspection()
        assertEmpty(problemsIn(file, inspection))

        val documents = PsiDocumentManager.getInstance(project)
        WriteCommandAction.runWriteCommandAction(project) {
            documents.getDocument(other)!!.setText("(in-ns app.shape)\n(defn run [] 1)\n")
            documents.commitAllDocuments()
        }

        assertSize(1, problemsIn(file, inspection))
    }

    fun testReportsAPrivateDefinitionThatOnlyAnotherNamespaceMentions() {
        myFixture.addFileToProject("other.phel", "(ns app.other)\n(defn run [helper] (helper 1))\n")
        val problems = privateDefinitions("(ns app.shape)\n(defn- helper [x] (* x 2))\n")

        assertEquals(listOf("Private definition 'helper' is never used."), problems)
    }

    fun testDoesNotReportWhatTheCompilerDoesNotDefine() {
        assertEmpty(privateDefinitions("(ns app\\a)\n#_(defn- old [x] x)\n'(defn- quoted [x] x)\n"))
    }

    fun testDoesNotReportADefinitionWithoutANameYet() {
        assertEmpty(privateDefinitions("(ns app\\a)\n(defn-)\n(defn- )\n(defn)\n(def )\n(defn- 1)\n()\n"))
    }

    fun testDoesNotReportANestedDefinition() {
        assertEmpty(privateDefinitions("(ns app\\a)\n(defn run [] (let [helper 1] helper))\n"))
    }

    private fun parameters(source: String) = inspect(PhelUnusedParameterInspection(), source)

    fun testReportsAParameterTheBodyNeverReads() {
        val problems = parameters("(defn greet [name greeting] (println name))\n")

        assertEquals(listOf("Parameter 'greeting' is never used."), problems)
    }

    fun testDoesNotReportAParameterTheBodyReads() {
        assertEmpty(parameters("(defn greet [name] (println name))\n"))
    }

    fun testReportsAParameterOnlyATypeTagSpells() {
        val problems = parameters("(defn greet [vector] (fn [^vector v] (println v)))\n")

        assertEquals(listOf("Parameter 'vector' is never used."), problems)
    }

    fun testDoesNotReportAParameterReadByADefaultOfALaterOne() {
        assertEmpty(parameters("(defn greet [name {:keys [title] :or {title name}}] (println title))\n"))
    }

    fun testReportsAParameterThatOnlyHasADefault() {
        val problems = parameters("(defn greet [{:keys [title] :or {title 1}}] (println 1))\n")

        assertEquals(listOf("Parameter 'title' is never used."), problems)
    }

    fun testReportsAnUnusedParameterOfADeftrace() {
        assertEquals(listOf("Parameter 'y' is never used."), parameters("(deftrace f [x y] x)\n"))
        assertEmpty(parameters("(deftrace f [x y] (+ x y))\n"))
    }

    fun testDoesNotReportAVectorOfAFormWithoutParameters() {
        assertEmpty(parameters("(println [x y] 1)\n"))
        assertEmpty(parameters("(defstruct point [x y] 1)\n"))
    }

    fun testDoesNotReportAnUnderscoreParameter() {
        assertEmpty(parameters("(defn greet [_ignored name] (println name))\n"))
    }

    fun testDoesNotReportARestMarker() {
        assertEmpty(parameters("(defn greet [name & rest] (println name rest))\n"))
    }

    fun testReportsInsideAnAnonymousFunction() {
        val problems = parameters("(defn run [] (map (fn [x y] x) []))\n")

        assertEquals(listOf("Parameter 'y' is never used."), problems)
    }

    fun testDoesNotReportWhenThereIsNoBody() {
        assertEmpty(parameters("(defn greet [name])\n"))
    }

    fun testReportsAnUnusedParameterOfEachArity() {
        val problems = parameters("(defn greet ([name] 1) ([name greeting] (println name)))\n")

        assertEquals(listOf("Parameter 'name' is never used.", "Parameter 'greeting' is never used."), problems)
    }

    fun testDoesNotReportTheUsedParametersOfSeveralArities() {
        assertEmpty(parameters("(defn greet ([name] (greet name 1)) ([name greeting] (println name greeting)))\n"))
        assertEmpty(parameters("(defn greet ([name]) ([name greeting] (println name greeting)))\n"))
    }

    fun testReportsEveryUnusedParameterInOrder() {
        val problems = parameters("(defn greet [a b c] (println b))\n")

        assertEquals(
            listOf("Parameter 'a' is never used.", "Parameter 'c' is never used."),
            problems,
        )
    }

    private fun imports(source: String) = inspect(PhelUnusedImportInspection(), source)

    fun testReportsAnUnusedImport() {
        val problems = imports("(ns app\\a\n  (:require phel\\str))\n(println \"hi\")\n")

        assertEquals(listOf("Unused import"), problems)
    }

    fun testDoesNotReportAUsedImport() {
        assertEmpty(imports("(ns app\\a\n  (:require phel\\str))\n(str/join \", \" [1 2])\n"))
    }

    fun testDoesNotReportOutsideTheNamespaceDeclaration() {
        assertEmpty(imports("(ns app\\a)\n(println \"phel\\str\")\n"))
    }
}
