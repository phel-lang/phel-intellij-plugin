package org.phellang.integration.registry

import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile
import org.phellang.indexing.scanner.PhelDefinitionScanner

/**
 * Phel marks a definition private by `defn-`, a `^` flag on the name, or a keyword or map between name and
 * value (`DefSymbol.php`). A `:private` in the body says nothing.
 */
class PhelDefinitionScannerPrivacyTest : PhelIntegrationTestCase() {

    fun testBodyReferencingPrivateKeywordStaysIndexed() =
        assertIndexed("(defn parse-flags [] (get opts :private-mode))", "parse-flags")

    fun testDocstringMentioningPrivateStaysIndexed() =
        assertIndexed("""(defn visibility-of "Returns :public or :private for x." [x] x)""", "visibility-of")

    /** The map is the value here: no form follows it. */
    fun testMapValueMentioningPrivateStaysIndexed() =
        assertIndexed("(def defaults {:visibility :private-ish})", "defaults")

    fun testExplicitlyNonPrivateMetadataStaysIndexed() =
        assertIndexed("(def ^{:private false} z 1)", "z")

    fun testPlainDefinitionIsIndexed() = assertIndexed("(defn plain [x] x)", "plain")

    fun testCaretKeywordFlagIsPrivate() = assertIndexed("(def ^:private a 1)")

    fun testCaretMapFlagIsPrivate() = assertIndexed("(def ^{:private true} b 1)")

    fun testCaretFlagOnDefmacroIsPrivate() = assertIndexed("(defmacro ^:private m [] 1)")

    fun testDefnDashIsPrivate() = assertIndexed("(defn- c [] 1)")

    fun testDefDashIsPrivate() = assertIndexed("(def- d 1)")

    fun testDefmacroDashIsPrivate() = assertIndexed("(defmacro- e [] 1)")

    /** A bare keyword in the metadata slot, as in Phel's own `def` fixtures. */
    fun testPositionalKeywordFlagIsPrivate() = assertIndexed("(def f :private 1)")

    /** The form `phel.core` itself uses. */
    fun testPositionalMapFlagIsPrivate() = assertIndexed("""(def g {:private true :doc "d"} 1)""")

    /** `:private` is the value of `:kind` first, and a key of its own after it. */
    fun testAKeyThatIsAlsoAValueIsReadAsAKey() {
        assertIndexed("(def i {:kind :private :private true} 1)")
        assertIndexed("(def j {:kind :private :private false} 1)", "j")
    }

    fun testPositionalMapFlagOnDefnIsPrivate() = assertIndexed("(defn h {:private true} [x] x)")

    fun testPrivateDefinitionDoesNotHideItsNeighbours() = assertIndexed(
        """
        (def ^:private secret 1)
        (defn public-one [] secret)
        (defn- hidden [] 1)
        (defn public-two [] 2)
        """.trimIndent(),
        "public-one", "public-two"
    )

    private fun assertIndexed(source: String, vararg expected: String) {
        val file = myFixture.configureByText("a.phel", "(ns my\\app)\n$source") as PhelFile
        val actual = PhelDefinitionScanner.definitionsIn(file).map { it.definition.name }
        assertEquals("indexed symbols for `$source`", expected.toList(), actual)
    }
}
