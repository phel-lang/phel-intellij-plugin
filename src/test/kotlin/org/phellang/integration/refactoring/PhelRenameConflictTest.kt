package org.phellang.integration.refactoring

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.refactoring.BaseRefactoringProcessor.ConflictsInTestsException
import com.intellij.refactoring.rename.RenamePsiElementProcessor
import com.intellij.refactoring.rename.RenameUtil
import com.intellij.refactoring.rename.UnresolvableCollisionUsageInfo
import com.intellij.testFramework.EditorTestUtil.CARET_TAG
import com.intellij.util.containers.MultiMap
import org.phellang.integration.PhelIntegrationTestCase

/** What the IDE shows before a rename that would break code or change what it means. */
class PhelRenameConflictTest : PhelIntegrationTestCase() {

    fun testALocalThatWouldHideANameInUse() {
        assertConflicts("count", "(defn f [<caret>x] («count» x))", "This count would mean the renamed function parameter")
        assertConflicts("when", "(defn f [<caret>x] («when» x 1))", "This when would mean the renamed function parameter")
        assertConflicts("y", "(let [y 1] (let [<caret>x 2] (+ x «y»)))", "This y would mean the renamed let binding")
        assertConflicts("count", "(defn f [{:keys [user/<caret>id]}] («count» id))", "This count would mean the renamed function parameter")
        assertConflicts(
            "total",
            "(def total 1)\n(defn f [<caret>x] (+ x «total»))\n(println total)",
            "This total would mean the renamed function parameter",
        )
        assertConflicts(
            "welcome",
            "(ns app.main (:require app.other :refer [welcome]))\n(defn f [<caret>x] («welcome» x))",
            "This welcome would mean the renamed function parameter",
        )
        assertConflicts(
            "Bar",
            "(ns app.main (:use Foo.Bar))\n(defn f [<caret>x] (instance? «Bar» («Bar.» x)))",
            "This Bar would mean the renamed function parameter",
            "This Bar. would mean the renamed function parameter",
        )
    }

    fun testALocalWhoseUsesWouldMeanAnotherOne() {
        assertConflicts("y", "(let [<caret>x 1] (let [y 2] (+ «x» y)) x)", "This use of x would mean the let binding y")
        assertConflicts("y", "(let [<caret>x 1 y x] (+ «x» y))", "This use of x would mean the let binding y")
        assertConflicts("b", "(fn [<caret>a b] (+ «a» b))", "This use of a would mean the function parameter b")
        assertConflicts(
            "other",
            "(defrecord P [<caret>name] Q (m [this other] (str «name» other)))",
            "This use of name would mean the function parameter other",
        )
    }

    fun testALocalWithAFreeName() {
        assertNoConflicts("y", "(defn f [<caret>x] x)\n(defn g [y] y)")
        assertNoConflicts("count", "(defn f [<caret>x] x)\n(count [1])")
        assertNoConflicts("count", "(defn f [<caret>x] (println x 'count :count \"count\"))")
        assertNoConflicts("count", "(defn f [<caret>x] #_(count x) (comment (count x)) x)")
        assertNoConflicts("_", "(fn [<caret>x _] 1)")
        // The compiler reads the head of `(if ...)` itself, whatever has the name.
        assertNoConflicts("if", "(defn f [<caret>x] (if x 1 2))")
        // The rename may be there to give `user` a meaning.
        assertNoConflicts("user", "(defn f [<caret>usr] (println user))")
        assertNoConflicts("x", "(defn f [<caret>x] x)")
    }

    fun testADefinitionThatExists() {
        assertConflicts("g", "(defn <caret>f [] 1)\n(defn «g» [] 2)\n(g)", "The name g is already defined here")
        assertConflicts("f", "(def «f» 1)\n(defn g [] 2)\n(<caret>g)", "The name f is already defined here")
        assertConflicts("User", "(defrecord <caret>Person [name])\n(defn «User?» [x] x)", "The name User? is already defined here")
        assertConflicts("->Person", "(defn <caret>person [x] x)\n(defrecord «Person» [name])", "The name ->Person is already defined here")
        assertConflicts("size", "(defprotocol Shape (<caret>area [this]))\n(defn «size» [x] x)", "The name size is already defined here")
    }

    fun testADefinitionThatTheCompilerDoesNotSee() {
        assertNoConflicts("g", "(declare g)\n(defn h [] (g))\n(defn <caret>f [] 1)")
        assertNoConflicts("g", "(defn <caret>f [] 1)\n#_(defn g [] 2)")
        assertNoConflicts("g", "(defn <caret>f [] 1)\n(comment (defn g [] 2))")
        assertNoConflicts("g", "(defn <caret>f [] 1)\n'(defn g [] 2)")
        assertNoConflicts("g", "(defn <caret>f [] 1)\n(defn h [g] (g))")
    }

    fun testANameThatTheNamespaceFormTakes() {
        assertConflicts(
            "welcome",
            "(ns app.main (:require app.other :refer [«welcome»]))\n(defn <caret>greet [x] x)\n(welcome 1)",
            "The name welcome is already referred from app.other",
        )
        assertConflicts(
            "Bar",
            "(ns app.main (:use «Foo.Bar»))\n(defn <caret>greet [x] x)",
            "The name Bar already stands for the class Foo.Bar",
        )
        assertConflicts(
            "B",
            "(ns app.main (:use Foo.Bar :as «B»))\n(defn <caret>greet [x] x)",
            "The name B already stands for the class Foo.Bar",
        )
    }

    /** The code still works then, but the compiler gives a warning each time. */
    fun testAReferredNameThatIsUsedFurtherUpOnly() {
        assertConflicts(
            "welcome",
            "(ns app.main (:require app.other :refer [«welcome»]))\n(welcome 1)\n(defn <caret>greet [x] x)",
            "The name welcome is already referred from app.other",
        )
    }

    /** Phel reads a file from top to bottom, so a definition hides one of `phel.core` only from its place on. */
    fun testADefinitionThatWouldHideACoreFunctionInUse() {
        assertConflicts(
            "count",
            "(count [1])\n(defn <caret>size [x] («count» x))\n(println («count» [2]) 'count)\n(defn f [count] count)",
            "This count would mean the renamed function",
        )
        assertConflicts("count", "(declare <caret>size)\n(«count» [1])\n(defn size [x] x)", "This count would mean the renamed declaration")
        assertConflicts("count", "(declare size)\n(«count» [1])\n(defn <caret>size [x] x)", "This count would mean the renamed function")
        assertNoConflicts("count", "(count [1])\n(defn <caret>size [x] x)")
        assertNoConflicts("count", "(defn <caret>size [x] x)\n(defrecord Bag [x] Countable (count [this] 1))")
        assertNoConflicts("count", "(defn <caret>size [x] x)\n(letfn [(count [x] x)] (count 1))")
        assertNoConflicts("count", "(defn <caret>size [x] x)\n#_(count [1])\n(comment (count [1]))\n#?(:clj (count [1]) :phel 1)")
        assertNoConflicts("count", "(ns app.main (:refer-clojure :only [inc]))\n(defn <caret>size [x] x)\n(count [1])")
        assertNoConflicts("count", "(ns app.main (:refer-clojure :exclude [count]))\n(defn <caret>size [x] x)\n(count [1])")
    }

    fun testADefinitionWhoseUsesWouldMeanALocal() {
        assertConflicts(
            "g",
            "(defn <caret>f [x] x)\n(defn h [g] («f» g))\n(f 1)",
            "This use of f would mean the function parameter g",
        )
        assertConflicts(
            "User",
            "(defrecord <caret>Person [name])\n(let [->User 1] («->Person» 2))",
            "This use of ->Person would mean the let binding ->User",
        )
    }

    fun testATypeTagNeverMeansALocal() {
        assertNoConflicts("User", "(defrecord <caret>Person [name])\n(defn f [User ^Person a ^Person|null b] [User a b])")
        assertConflicts(
            "User",
            "(defrecord <caret>Person [name])\n(defn f [User ^Person a] («Person.» User))",
            "This use of Person. would mean the function parameter User",
        )
    }

    fun testACallThatWouldBecomeASpecialForm() {
        val message = "This call of run would be read as the special form load"

        assertConflicts("load", "(defn <caret>run [x] x)\n(map run [1])\n(«run» 1)\n#(«run» %)\n'(run 1)\n(comment (run 1))", message)
        assertConflicts("load", "(defn f [<caret>run] («run» 1))", message)
        // Not even a local has the name then.
        assertConflicts("load", "(defn f [<caret>run] (let [load 1] («run» 1)))", message)
        assertNoConflicts("load", "(ns app.main)\n(defn <caret>run [x] x)\n(app.main/run 1)")
    }

    fun testOtherFilesOfTheNamespace() {
        assertConflicts(
            "count",
            listOf(
                "(ns app.main)\n(defn <caret>size [x] x)",
                "(in-ns app.main)\n(«count» [1])\n(defn f [count] («size» count))",
            ),
            "This count would mean the renamed function",
            "This use of size would mean the function parameter count",
        )
        assertConflicts(
            "total",
            listOf("(ns app.sum)\n(defn <caret>size [x] x)", "(in-ns app.sum)\n(def «total» 1)"),
            "The name total is already defined here",
        )
    }

    fun testNamespacesThatReferTheName() {
        assertConflicts(
            "g",
            listOf(
                "(ns app.main)\n(defn <caret>f [x] x)",
                "(ns app.a (:require app.main :refer [f]))\n(defn «g» [] (f 1))",
                "(ns app.b (:require app.main :refer [f] app.a :refer [«g»]))\n(g (f 1))",
                "(ns app.c (:require app.main :refer [f]))\n(defn h [g] («f» g))",
                "(ns app.d (:require app.main :as m))\n(defn g [] (m/f 1))",
                "(ns app.e)\n(defn g [] 1)",
            ),
            "The name g is already defined here",
            "The name g is already referred from app.a",
            "This use of f would mean the function parameter g",
        )
    }

    fun testACoreFunctionInANamespaceThatRefersTheName() {
        assertConflicts(
            "count",
            listOf(
                "(ns app.main)\n(defn <caret>size [x] x)",
                "(ns app.a (:require app.main :refer [size]))\n(«count» [1])\n(size 1)",
                "(ns app.b (:require app.main))\n(count [1])\n(main/size 1)",
            ),
            "This count would mean the renamed function",
        )
    }

    fun testOnlyTheReferredFunctionOfATypeMatters() {
        assertConflicts(
            "User",
            listOf(
                "(ns app.main)\n(defrecord <caret>Person [name])",
                "(ns app.a (:require app.main :refer [->Person]))\n(defn User [] 1)\n(defn «->User» [] (->Person 1))",
            ),
            "The name ->User is already defined here",
        )
        assertConflicts(
            "Animal",
            listOf(
                "(ns app.main)\n(defrecord <caret>Person [name])",
                "(ns app.b (:require app.main :refer [Person]))\n(def «Animal» 1)\n[(Person. 1) (Person 2)]",
            ),
            "The name Animal is already defined here",
        )
    }

    fun testAnAliasThatIsTaken() {
        assertConflicts(
            "s",
            "(ns app.main (:require app.util :as <caret>u phel.string :as «s»))\n(u/run (s/trim \"a\"))",
            "The alias s already names phel.string",
        )
        assertConflicts(
            "string",
            "(ns app.main (:require [app.util :as <caret>u] [«phel.string»]))\n(u/run 1)",
            "The alias string already names phel.string",
        )
    }

    fun testAnAliasThatIsFree() {
        assertNoConflicts("s", "(ns app.main (:require app.util :as <caret>u))\n(u/run 1)\n(def s 1)\n(println s :s/a)")
        assertNoConflicts("str", "(ns app.main (:require [phel.string :as <caret>s] [clojure.string :as str]))\n(s/trim \"a\")")
        assertNoConflicts("s", "(ns app.main (:require app.util :as <caret>u))\n(let [{:keys [s/id]} {}] (u/run id))")
    }

    fun testAnAliasThatWouldTakeTheCallsOfANamespace() {
        assertConflicts(
            "config",
            listOf(
                "(ns app.main (:require app.util :as <caret>u))\n(u/run («config/read» 1))\n(comment (config/read 1))",
                "(ns config)\n(defn read [x] x)",
                "(ns app.util)\n(defn run [x] x)",
                "(in-ns app.main)\n(«config/read» 2)",
            ),
            "This config would mean the renamed alias",
        )
    }

    /** The plugin finds the functions, but to Phel nothing is called `util` or `string` here. */
    fun testAnAliasForCallsThatLeadNowhere() {
        assertNoConflicts(
            "util",
            "(ns app.main (:require app.util :as <caret>u))\n(util/run 1)",
            "(ns app.util)\n(defn run [x] x)",
        )
        assertNoConflicts(
            "string",
            "(ns app.main (:require app.util :as <caret>u))\n(u/run (string/trim \"a\"))",
            "(ns app.string)\n(defn trim [x] x)",
        )
    }

    /** Where something is called, Phel takes a qualifier with a capital for a class of PHP, and `php` for PHP itself. */
    fun testAUseThatWouldGoToPhp() {
        val message = "This u/run would go to PHP"

        assertConflicts(
            "Util",
            "(ns app.main (:require app.util :as <caret>u))\n[(«u/run» 1) #(«u/run» %) (map u/run [1]) '(u/run 1)]",
            message,
        )
        assertConflicts("Bar", "(ns app.main (:use Foo.Bar) (:require app.util :as <caret>u))\n(«u/run» (Bar/create 1) (Bar. 2))", message)
        assertConflicts(
            "php",
            "(ns app.main (:require app.util :as <caret>u))\n[(«u/run» 1) (map «u/run» [1]) '(u/run 1) 'u/run (comment (u/run 1))]",
            message,
        )
        assertNoConflicts("Tools", "(ns app.main (:require app.util :as <caret>Util))\n(Util/run 1)")
        assertConflicts(
            "lib.Util",
            listOf("(ns <caret>app.util)\n(defn run [x] x)", "(ns app.a (:require app.util))\n[(«util/run» 1) (app.util/run 2)]"),
            "This util/run would go to PHP",
        )
    }

    fun testANamespaceThatExists() {
        assertConflicts(
            "app.tools",
            listOf("(ns <caret>app.util)\n(defn run [x] x)", "(ns «app.tools»)\n(defn run [x] x)"),
            "The namespace app.tools already exists",
        )
        assertConflicts(
            "app.other",
            listOf(
                "(ns app.a (:require <caret>app.lib))\n(lib/run 1)",
                "(ns app.lib)\n(defn run [x] x)",
                "(ns «app.other»)\n(defn run [x] x)",
            ),
            "The namespace app.other already exists",
        )
        assertConflicts("phel.string", "(ns «<caret>app.own»)", "The namespace phel.string already exists")
        assertNoConflicts("app\\own", "(ns <caret>app.own)")
    }

    fun testTheLastPartOfANamespaceIsAnAlias() {
        assertConflicts(
            "app.string",
            listOf(
                "(ns <caret>app.util)\n(defn run [x] x)",
                "(ns app.a (:require app.util «phel.string»))\n(util/run (string/trim \"a\"))",
                "(ns app.b (:require app.util :as u phel.string))\n(u/run (string/trim \"a\"))",
            ),
            "The alias string already names phel.string",
        )
    }

    fun testThePlatformAsksBeforeItChangesAnything() {
        assertAsks(
            "count",
            "(ns app.main)\n(defn f [<caret>x] (count x))\n",
            "This count would mean the renamed function parameter",
            "(ns app.main)\n(defn f [count] (count count))\n",
        )
        assertAsks(
            "g",
            "(ns app.main)\n(defn <caret>f [] 1)\n(defn g [] (f))\n",
            "The name g is already defined here",
            "(ns app.main)\n(defn g [] 1)\n(defn g [] (g))\n",
        )
        assertAsks(
            "phel.string",
            "(ns <caret>app.main)\n(defn f [] 1)\n(app.main/f)\n",
            "The namespace phel.string already exists",
            "(ns phel.string)\n(defn f [] 1)\n(phel.string/f)\n",
        )
    }

    fun testARenameWithoutAQuestion() {
        myFixture.configureByText("main.phel", "(ns app.main)\n(defn <caret>run [x] x)\n(app.main/run 1)\n")

        myFixture.renameElementAtCaret("load")

        myFixture.checkResult("(ns app.main)\n(defn load [x] x)\n(app.main/load 1)\n")
    }

    /** In a test the platform throws where it would ask. */
    private fun assertAsks(newName: String, source: String, reason: String, renamed: String) {
        myFixture.configureByText("main.phel", source)

        val question = runCatching { myFixture.renameElementAtCaret(newName) }.exceptionOrNull() as ConflictsInTestsException

        assertEquals(listOf(reason), question.messages.toList())
        assertEquals(source.replace(CARET_TAG, ""), myFixture.file.text)

        ConflictsInTestsException.withIgnoredConflicts<Throwable> { myFixture.renameElementAtCaret(newName) }

        assertEquals(renamed, myFixture.file.text)
    }

    private fun assertNoConflicts(newName: String, vararg sources: String) = assertConflicts(newName, sources.toList())

    private fun assertConflicts(newName: String, source: String, vararg reasons: String) =
        assertConflicts(newName, listOf(source), *reasons)

    /**
     * The first of [sources] has the caret. A `«»` is around each place the IDE should show. The [reasons] are in the
     * order of the places, and a reason that several of them share in a row stands there once.
     */
    private fun assertConflicts(newName: String, sources: List<String>, vararg reasons: String) {
        val texts = sources.map { it.replace("«", "").replace("»", "") }
        val others = texts.drop(1).mapIndexed { index, text -> myFixture.addFileToProject("src/$name$newName$index.phel", text) }
        val files = listOf(myFixture.configureByText("main.phel", texts.first())) + others

        val conflicts = conflictsAtCaret(newName)
        val inOrder = files.map { file ->
            conflicts.filter { (place) -> place.containingFile == file }.sortedBy { (place) -> place.textRange.startOffset }
        }

        assertEquals(
            sources.joinToString("\n").replace(CARET_TAG, ""),
            files.zip(inOrder).joinToString("\n") { (file, found) -> marked(file, found.map { (place) -> place.textRange }) },
        )
        val found = inOrder.flatten().map { (_, reason) -> plain(reason) }
        assertEquals(reasons.toList(), found.filterIndexed { index, reason -> reason != found.getOrNull(index - 1) })
    }

    private fun plain(reason: String): String {
        assertFalse("The dialog shows a tag without a space in front of it as text: $reason", Regex("(^|[^ ])<b>") in reason)

        return StringUtil.unescapeXmlEntities(StringUtil.stripHtml(reason, false))
    }

    private fun conflictsAtCaret(newName: String): List<Pair<PsiElement, String>> {
        val element = TargetElementUtil.findTargetElement(myFixture.editor, TargetElementUtil.getInstance().allAccepted)!!
        val conflicts = MultiMap<PsiElement, String>()

        val usages = RenameUtil.findUsages(element, newName, false, false, mapOf(element to newName))
        RenamePsiElementProcessor.forElement(element).findExistingNameConflicts(element, newName, conflicts, mapOf(element to newName))

        assertEmpty(
            "After the rename the platform reports these as uses that kept their name",
            usages.filterIsInstance<UnresolvableCollisionUsageInfo>(),
        )
        return conflicts.entrySet().flatMap { (place, reasons) -> reasons.map { place to it } }
    }

    private fun marked(file: PsiFile, places: List<TextRange>): String =
        places.asReversed().fold(file.text) { text, range -> range.replace(text, "«${range.substring(text)}»") }
}
