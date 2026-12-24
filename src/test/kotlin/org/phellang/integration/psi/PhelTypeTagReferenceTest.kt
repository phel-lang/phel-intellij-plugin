package org.phellang.integration.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.PhelFile

/** The PHP plugin is not on the test classpath, so here a type tag resolves to nothing. */
class PhelTypeTagReferenceTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    fun testTagDoesNotResolveToADefinitionOfTheSameName() {
        val file = configure("(ns app\\t)\n(defn map [] 1)\n(defn f [^map m] m)\n")

        assertEmpty(targetsOf(tag(file, "map")))
    }

    fun testCallOfTheSameNameStillResolvesToTheDefinition() {
        val file = configure("(ns app\\t)\n(defn map [] 1)\n(defn f [^map m] (map))\n")
        val call = symbols(file, "map").last()

        assertFalse(PhelTypeTags.isTypeTag(call))
        assertEquals(listOf(definition(file, "map")), targetsOf(call))
    }

    fun testTagDoesNotResolveToALetBindingOfTheSameName() {
        val file = configure("(ns app\\t)\n(defn f [] (let [atom 1] (fn [^atom x] x)))\n")

        assertEmpty(targetsOf(tag(file, "atom")))
    }

    fun testDefinitionUsagesLeaveTheTagOut() {
        val file = configure("(ns app\\t)\n(defn map [] 1)\n(defn f [^map m] (map))\n")
        val usages = targetsOf(definition(file, "map"))

        assertEquals(listOf(symbols(file, "map").last()), usages)
    }

    fun testBindingUsagesLeaveTheTagOut() {
        val file = configure("(ns app\\t)\n(defn f [] (let [atom 1] (fn [^atom x] (+ atom x))))\n")
        val binding = symbols(file, "atom").first()
        val usages = targetsOf(binding)

        assertEquals(listOf(symbols(file, "atom").last()), usages)
    }

    /** In `(defn ^map build ...)` the name is `build`, so `(map ...)` must not resolve to the tag. */
    fun testTagOnADefinitionNameIsNotTheDefinedName() {
        val file = configure("(ns app\\t)\n(defn ^map build [] {})\n(defn g [xs] [(build) (map inc xs)])\n")

        assertFalse(PhelSymbolAnalyzer.isDefinition(tag(file, "map")))
        assertTrue(PhelSymbolAnalyzer.isDefinition(definition(file, "build")))
        assertEquals(listOf(definition(file, "build")), targetsOf(symbols(file, "build").last()))
        assertFalse(targetsOf(symbols(file, "map").last()).contains(tag(file, "map")))
    }

    fun testTagOffersNoVariants() {
        val file = configure("(ns app\\t)\n(defn map [] 1)\n(defn f [^map m] m)\n")

        assertEmpty(tag(file, "map").reference!!.variants)
    }

    private fun configure(source: String): PhelFile {
        val file = myFixture.configureByText("tag_ref${fileIndex++}.phel", source) as PhelFile
        PhelProjectSymbolIndex.getInstance(project).refreshFileFromPsi(file)

        return file
    }

    private fun symbols(file: PhelFile, text: String): List<PhelSymbol> =
        PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).filter { it.text == text }

    private fun tag(file: PhelFile, text: String): PhelSymbol =
        symbols(file, text).single(PhelTypeTags::isTypeTag)

    private fun definition(file: PhelFile, text: String): PhelSymbol = symbols(file, text).first()

    private fun targetsOf(symbol: PhelSymbol): List<PsiElement?> =
        (symbol.reference as PsiPolyVariantReference).multiResolve(false).map { it.element }
}
