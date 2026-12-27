package org.phellang.integration.psi

import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.files.PhelFile

class PhelUseClauseTest : PhelIntegrationTestCase() {

    private fun classesUsedBy(clauses: String): Map<String, String> {
        val file = myFixture.configureByText("use.phel", "(ns app.main\n  $clauses)\n") as PhelFile
        val index = PhelNamespaceUtils.buildUseFqnIndex(file)
        assertEquals(index.keys, PhelNamespaceUtils.extractUsedClasses(file))

        return index
    }

    fun testADottedClassIsCalledByItsLastPart() {
        assertEquals(mapOf("EntityManager" to "\\Doctrine\\ORM\\EntityManager"), classesUsedBy("(:use Doctrine.ORM.EntityManager)"))
        assertEquals(mapOf("DocBlock" to "\\phpDocumentor\\Reflection\\DocBlock"), classesUsedBy("(:use phpDocumentor.Reflection.DocBlock)"))
    }

    fun testTheBackslashMeansTheSame() {
        assertEquals(mapOf("Keyword" to "\\Phel\\Lang\\Keyword"), classesUsedBy("(:use Phel\\Lang\\Keyword)"))
        assertEquals(mapOf("Keyword" to "\\Phel\\Lang\\Keyword"), classesUsedBy("(:use \\Phel\\Lang\\Keyword)"))
    }

    fun testAnAliasNamesTheClassBeforeIt() {
        assertEquals(
            mapOf("K" to "\\Phel\\Lang\\Keyword", "Symbol" to "\\Phel\\Lang\\Symbol", "date" to "\\DateTime"),
            classesUsedBy("(:use Phel.Lang.Keyword :as K Phel.Lang.Symbol)\n  (:use DateTime :as date)"),
        )
    }

    /** Other classes are known by their uppercase letter. */
    fun testAClassWithALowercaseNameIsKnown() {
        myFixture.enableInspections(PhelUnresolvedSymbolInspection::class.java)
        myFixture.configureByText("use.phel", "(ns app.main\n  (:use stdClass DateTime :as date))\n(println (instance? stdClass 1) (instance? date 1))\n")

        assertEmpty(myFixture.doHighlighting(HighlightSeverity.WARNING))
    }

    fun testADiscardedClassIsNotImported() {
        assertEquals(mapOf("DateTime" to "\\DateTime"), classesUsedBy("(:use #_ArrayObject DateTime)"))
    }
}
