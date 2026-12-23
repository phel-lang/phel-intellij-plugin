package org.phellang.integration.psi

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.editor.folding.placeholders.PhelPlaceholderGenerator
import org.phellang.editor.structure.PhelStructuralFormRecognizer
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags

/**
 * [PhelTypeTags.isTypeTag] against real PSI: the symbol after `^` is a type tag, whatever it spells, and no
 * other symbol is, including one that merely shares a tag's name.
 */
class PhelTypeTagPsiTest : PhelIntegrationTestCase() {

    fun testShortValueTagOnAParameterIsATag() {
        assertTrue(isTypeTag("(defn f [^map m] m)", "map"))
    }

    fun testTheParameterItTagsIsNotATag() {
        assertFalse(isTypeTag("(defn f [^map m] m)", "m", occurrence = 0))
    }

    fun testNullableSpellingsAreTags() {
        assertTrue(isTypeTag("(defn f [^?map m] m)", "?map"))
        assertTrue(isTypeTag("(defn f [^map|null m] m)", "map|null"))
    }

    fun testReturnTagOnADefinitionNameIsATag() {
        assertTrue(isTypeTag("(defn ^vector f [] [])", "vector"))
    }

    fun testClassTagIsATag() {
        assertTrue(isTypeTag("(defn f [^DateTime d] d)", "DateTime"))
    }

    fun testTagWithNothingAfterItIsStillATag() {
        assertTrue(isTypeTag("(defn f [^map])", "map"))
    }

    fun testCallHeadSharingATagNameIsNotATag() {
        assertFalse(isTypeTag("(map inc [1 2])", "map"))
    }

    /** `^{:tag map}` is the long form of `^map`. What another key of the metadata holds is no tag. */
    fun testTheTagEntryOfMapMetadataIsATag() {
        assertTrue(isTypeTag("(def ^{:tag map} x {})", "map"))
        assertFalse(isTypeTag("(def ^{:doc map} x {})", "map"))
        assertFalse(isTypeTag("(def x {:tag map})", "map"))
    }

    /** A return tag on the name is not the name: the structure view and folding show `build`. */
    fun testTaggedDefinitionIsNamedByItsNameNotItsTag() {
        val file = myFixture.configureByText("tags.phel", "(defn ^map build []\n  {})")
        val list = PsiTreeUtil.findChildOfType(file, PhelList::class.java)!!

        assertEquals("build", PhelStructuralFormRecognizer.definedNameOf(list))
        assertEquals("(defn build...", PhelPlaceholderGenerator.generateListPlaceholder(list))
    }

    private fun isTypeTag(code: String, symbolText: String, occurrence: Int = 0): Boolean {
        val file = myFixture.configureByText("tags.phel", code)
        val symbol = PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)
            .filter { it.text == symbolText }
            .getOrNull(occurrence)
            ?: error("no symbol '$symbolText' (occurrence $occurrence) in: $code")

        return PhelTypeTags.isTypeTag(symbol)
    }
}
