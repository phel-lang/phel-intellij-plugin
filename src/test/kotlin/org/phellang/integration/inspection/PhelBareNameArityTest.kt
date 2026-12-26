package org.phellang.integration.inspection

import org.phellang.inspection.PhelArityMismatchInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhelBareNameArityTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    override fun setUp() {
        super.setUp()
        myFixture.addFileToProject(
            "src/lib/b.phel",
            "(ns lib.b)\n(defn helper [a b c] a)\n(defn only-in-lib [a b] a)\n(defn count [a b c] a)\n",
        )
    }

    private fun warnings(source: String): List<String> {
        val file = myFixture.configureByText("bare${fileIndex++}.phel", source) as PhelFile
        return problemsIn(file, PhelArityMismatchInspection()).map { it.descriptionTemplate }
    }

    fun testTheFilesOwnDefinitionIsUsedNotANamesakes() {
        assertEmpty(warnings("(ns app.a)\n(defn helper [x] x)\n(helper 1)\n"))
    }

    fun testTheFilesOwnDefinitionFlagsAWrongCall() {
        val warnings = warnings("(ns app.a)\n(defn helper [x] x)\n(helper 1 2)\n")

        assertEquals(listOf("Wrong number of args (2) passed to 'helper'. Expected: 1."), warnings)
    }

    fun testAPrivateDefinitionIsChecked() {
        val warnings = warnings("(ns app.a)\n(defn- helper [x] x)\n(helper 1 2)\n")

        assertEquals(listOf("Wrong number of args (2) passed to 'helper'. Expected: 1."), warnings)
    }

    fun testTaggedParametersCountOnce() {
        val source = "(ns app.a)\n(defn- tagged [^string s] s)\n(defstruct point [^{:tag int} x ^{:tag int} y])\n" +
            "(tagged \"a\")\n(point 1 2)\n"

        assertEmpty(warnings(source))
    }

    /** Without its `]` a parameter vector takes the body as one more parameter. */
    fun testAParameterVectorThatIsNotClosedTellsNoArity() {
        for (definition in listOf(
            "(defn f [x (g x))", "(defn f [x) x)", "(defn f ([x] x) ([x y (g x)))", "(defn f [{:keys [a b] c] a)", "(defstruct f [x)",
            "(defrecord f [x)", "(deftype f [x)",
        )) {
            assertEmpty(definition, warnings("(ns app.a)\n$definition\n(f 1 2 3 4)\n"))
        }
        myFixture.addFileToProject("src/lib/c.phel", "(ns lib.c)\n(defn broken [a (g a))\n(defn whole [a] a)\n")

        assertEquals(
            listOf("Wrong number of args (2) passed to 'c/whole'. Expected: 1."),
            warnings("(ns app.a (:require lib.c :as c))\n(c/broken 1)\n(c/whole 1 2)\n"),
        )
    }

    fun testAFunctionOfATypeWhoseVectorIsNotClosedTellsNoArity() {
        for ((definition, call) in listOf(
            "(defrecord P [x y Shape (area [this] x))" to "(->P 1 2)", "(deftype P [x y Shape (area [this] x))" to "(->P 1 2)",
            "(defprotocol P (area [this) (edge [this n]))" to "(area 1 2)", "(defprotocol P (area [{:a a] n]))" to "(area 1 2)",
        )) {
            assertEmpty(definition, warnings("(ns app.a)\n$definition\n$call\n"))
        }
        myFixture.addFileToProject("src/lib/t.phel", "(ns lib.t)\n(defrecord P [x y Shape (area [this] x))\n(defrecord Q [x])\n")

        assertEquals(
            listOf("Wrong number of args (2) passed to 't/->Q'. Expected: 1."),
            warnings("(ns app.a (:require lib.t :as t))\n(t/->P 1 2)\n(t/map->P 1)\n(t/->Q 1 2)\n"),
        )
    }

    fun testAnOwnDefinitionShadowsCore() {
        assertEmpty(warnings("(ns app.a)\n(defn count [a b c] a)\n(count 1 2 3)\n"))
    }

    /** Phel reads a file from top to bottom. */
    fun testAnOwnDefinitionDoesNotShadowCoreAboveIt() {
        assertEmpty(warnings("(ns app.a)\n(count [1])\n(defn count [a b c] a)\n(count 1 2 3)\n"))
    }

    fun testADeclaredFunctionIsCheckedAboveItsDefinition() {
        val source = "(ns app.a)\n(declare count)\n(count 1 2 3)\n(count [1])\n(defn count [a b c] a)\n"

        assertEquals(listOf("Wrong number of args (1) passed to 'count'. Expected: 3."), warnings(source))
    }

    fun testAnotherFileOfTheSameNamespaceIsUsed() {
        myFixture.addFileToProject("src/app/a_more.phel", "(ns app.a)\n(defn pair [x y] x)\n")

        assertEmpty(warnings("(ns app.a)\n(pair 1 2)\n"))
        assertEquals(
            listOf("Wrong number of args (1) passed to 'pair'. Expected: 2."),
            warnings("(ns app.a)\n(pair 1)\n"),
        )
    }

    fun testAnInNsFileOfTheSameNamespaceIsUsed() {
        myFixture.addFileToProject("src/app/a_bucket.phel", "(in-ns app.a)\n(defn triple [x y z] x)\n")

        assertEmpty(warnings("(ns app.a)\n(triple 1 2 3)\n"))
    }

    fun testAReferredNameUsesTheReferringNamespace() {
        val source = "(ns app.main\n  (:require lib.b :refer [helper]))\n(defn f [] (helper 1 2 3))\n"

        assertEmpty(warnings(source))
    }

    fun testAReferredNameFlagsAWrongCall() {
        val warnings = warnings("(ns app.main\n  (:require lib.b :refer [helper]))\n(helper 1)\n")

        assertEquals(listOf("Wrong number of args (1) passed to 'helper'. Expected: 3."), warnings)
    }

    fun testANameReferredFromTheStdlibUsesItsArity() {
        val source = "(ns app.main\n  (:require phel.string :refer [join]))\n(join [1])\n(join \",\" [1])\n(join)\n"

        assertEquals(listOf("Wrong number of args (0) passed to 'join'. Expected: 1 or 2."), warnings(source))
    }

    fun testTheFilesOwnDefinitionHidesAReferredOne() {
        val project = "(ns app.main\n  (:require lib.b :refer [helper]))\n(defn helper [x] x)\n(helper 1)\n(helper 1 2 3)\n"
        val stdlib = "(ns app.main\n  (:require phel.string :refer [join]))\n(defn join [] 1)\n(join)\n(join [1])\n"

        assertEquals(listOf("Wrong number of args (3) passed to 'helper'. Expected: 1."), warnings(project))
        assertEquals(listOf("Wrong number of args (1) passed to 'join'. Expected: 0."), warnings(stdlib))
    }

    fun testAnotherNamespacesDefinitionIsNotBorrowed() {
        assertEmpty(warnings("(ns app.main)\n(only-in-lib 1)\n"))
    }

    fun testAFunctionHeldByADefIsNotChecked() {
        assertEmpty(warnings("(ns app.a)\n(def add (fn [a b] a))\n(add 1 2)\n"))
    }

    fun testAQualifiedCallToAFunctionHeldByADefIsNotChecked() {
        myFixture.addFileToProject("src/app/vals.phel", "(ns app.vals)\n(def add (fn [a b] a))\n")

        assertEmpty(warnings("(ns app.main\n  (:require app.vals :as v))\n(v/add 1 2)\n"))
    }

    fun testATagOnTheParameterVectorKeepsItsParameters() {
        val source = "(ns app.a)\n(defn- fmt ^string [row] row)\n(defn nullable ^{:tag ?int} [b] b)\n" +
            "(fmt 1)\n(nullable true)\n"

        assertEmpty(warnings(source))
    }

    fun testTaggedArityClausesKeepTheirParameters() {
        val source = "(ns app.a)\n(defn g (^int [x] x) (^int [x y] x))\n(g 1)\n(g 1 2)\n(g 1 2 3)\n"

        assertEquals(listOf("Wrong number of args (3) passed to 'g'. Expected: 1 or 2."), warnings(source))
    }

    fun testADefinitionWithoutParametersIsNotChecked() {
        assertEmpty(warnings("(ns app.a)\n(defn h)\n(h 1)\n"))
    }

    fun testADraftInACommentIsNoDefinition() {
        val source = "(ns app.a)\n(comment (defn helper [a b c] a))\n(defn helper [x] x)\n(helper 1)\n"

        assertEmpty(warnings(source))
    }

    fun testADiscardedDraftIsNoDefinition() {
        assertEmpty(warnings("(ns app.a)\n#_(defn helper [a b c] a)\n(defn helper [x] x)\n(helper 1)\n"))
    }

    fun testAMacroTemplateIsNoDefinition() {
        val source = "(ns app.a)\n(defmacro defpage [name & body] `(defn ~name [] ~@body))\n(defn f [k] (name k))\n"

        assertEmpty(warnings(source))
    }

    fun testANameReferredFromAHyphenatedStdlibNamespaceUsesItsArity() {
        val source = "(ns app.main\n  (:require phel.http-client :refer [get]))\n(get \"https://example.com\")\n"

        assertEmpty(warnings(source))
    }

    fun testAMethodInsidePhpArrowIsNoPhelCall() {
        val source = "(ns app.main)\n(defn f [obj m] (php/-> obj (count)) (php/-> m (put :doc 1)) (php/:: Foo (get 1)))\n"

        assertEmpty(warnings(source))
    }

    fun testTheObjectOfAPhpArrowIsStillChecked() {
        val warnings = warnings("(ns app.main)\n(php/-> (inc 1 2) (format))\n")

        assertEquals(warnings.toString(), 1, warnings.size)
        assertTrue(warnings.toString(), warnings.single().contains("'inc'"))
    }

    fun testACoreFunctionIsStillChecked() {
        val warnings = warnings("(ns app.main)\n(inc 1 2)\n")

        assertEquals(warnings.toString(), 1, warnings.size)
        assertTrue(warnings.toString(), warnings.single().contains("'inc'"))
    }

    fun testAFunctionOfATypeIsChecked() {
        val types = "(ns app.t)\n(defrecord Person [name age])\n(defprotocol Shape (area [this] [this unit]))\n"

        assertEmpty(warnings(types + "(->Person \"a\" 1)\n(map->Person {})\n(Person? 1)\n(area 1)\n(area 1 2)\n"))
        assertEquals(
            listOf(
                "Wrong number of args (1) passed to '->Person'. Expected: 2.",
                "Wrong number of args (2) passed to 'Person?'. Expected: 1.",
                "Wrong number of args (3) passed to 'area'. Expected: 1 or 2.",
            ),
            warnings(types + "(->Person \"a\")\n(Person? 1 2)\n(area 1 2 3)\n"),
        )
    }

    fun testTheFieldsOfARecordAndATypeAreCounted() {
        val types = "(ns app.t)\n(defrecord Person [name age])\n(deftype Box [^:volatile-mutable v] Shape (area [this] [1 2 3]))\n(defrecord Nobody [])\n"

        assertEmpty(
            warnings(types + "(Person \"a\" 1)\n(Person. \"a\" 1)\n(Box 1)\n(Box. 1)\n(Nobody)\n"),
        )
        assertEquals(
            listOf(
                "Wrong number of args (1) passed to 'Person'. Expected: 2.",
                "Wrong number of args (3) passed to 'Person.'. Expected: 2.",
                "Wrong number of args (0) passed to 'Box'. Expected: 1.",
                "Wrong number of args (1) passed to 'Nobody'. Expected: 0.",
            ),
            warnings(types + "(Person \"a\")\n(Person. \"a\" 1 2)\n(Box)\n(Nobody 1)\n"),
        )
    }

    fun testTheFieldsOfARecordInAnotherNamespaceAreCounted() {
        myFixture.addFileToProject("src/lib/r.phel", "(ns lib.r)\n(defrecord Person [name age])\n(deftype Box [v])\n")

        assertEquals(
            listOf(
                "Wrong number of args (1) passed to 'r/Person'. Expected: 2.",
                "Wrong number of args (1) passed to 'r/Person.'. Expected: 2.",
                "Wrong number of args (2) passed to 'Box'. Expected: 1.",
            ),
            warnings("(ns app.a (:require lib.r :as r :refer [Box]))\n(r/Person 1)\n(r/Person. 1)\n(r/Person 1 2)\n(Box 1 2)\n(Box 1)\n"),
        )
    }

    /** `(defn my-error [& args] ...)` is what a `defexception` makes. */
    fun testTheArgumentsOfAnExceptionAreNotCounted() {
        assertEmpty(warnings("(ns app.e)\n(defexception my-error)\n(my-error)\n(my-error \"a\" 1)\n(my-error. \"a\" 1 nil)\n"))
    }

    fun testTheDeclarationOfAMethodIsNoCall() {
        assertEmpty(warnings("(ns app.r)\n(reify Countable (count [this] 3))\n(defenum E :a Sized (count [this] (let [n 3] n)))\n"))
        assertEmpty(warnings("(ns app.l)\n(letfn [(count [a b] a)] (count 1 2))\n"))
    }

    fun testSpecialFormsAreChecked() {
        assertEmpty(
            warnings("(ns app.s)\n(if 1 2)\n(if 1 2 3)\n(def a)\n(def b 1)\n(def c \"doc\" 1)\n(quote x)\n(when 1)\n(when 1 2 3)\n"),
        )
        assertEquals(
            listOf("if", "if", "def", "quote", "throw"),
            warnings("(ns app.s)\n(if 1)\n(if 1 2 3 4)\n(def a \"d\" 1 2)\n(quote a b)\n(throw)\n")
                .map { it.substringAfter('\'').substringBefore('\'') },
        )
    }
}
