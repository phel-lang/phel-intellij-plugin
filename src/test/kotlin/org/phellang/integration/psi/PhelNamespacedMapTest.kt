package org.phellang.integration.psi

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.editor.folding.collectors.PhelFoldingCollector
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.analysis.PhelNamespacedMap

/** `#:foo{...}` parses as the map it reads as. */
class PhelNamespacedMapTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun mapIn(source: String): PhelMap {
        myFixture.configureByText("nsmap${fileIndex++}.phel", source)
        assertEmpty(PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java))

        return PsiTreeUtil.findChildrenOfType(myFixture.file, PhelMap::class.java).first()
    }

    fun testTheNamespaceIsRead() {
        assertEquals("foo", PhelNamespacedMap.namespaceOf(mapIn("#:foo{:a 1}\n")))
        assertEquals("app.user", PhelNamespacedMap.namespaceOf(mapIn("(def m #:app.user{:a 1 :b 2})\n")))
        assertNull(PhelNamespacedMap.namespaceOf(mapIn("{:a 1}\n")))
    }

    fun testItHoldsTheSameEntriesAsAPlainMap() {
        assertEquals(listOf(":a", "1", ":b", "[2]"), mapIn("#:foo{:a 1 :b [2]}\n").forms.map { it.text })
        assertEmpty(mapIn("#:foo{}\n").forms)
    }

    fun testAKeyWithoutANamespaceTakesTheOneOfTheMap() {
        val expected = mapOf(
            ":a" to ":foo/a", ":bar/a" to ":bar/a", ":_/a" to ":a", "::a" to "::a", "a" to "foo/a", "bar/a" to "bar/a", "/" to "foo//",
        )

        assertEquals(expected, expected.keys.associateWith { PhelNamespacedMap.qualified(it, "foo") })
        assertEquals(":a", PhelNamespacedMap.qualified(":a", null))
    }

    fun testAFoldedMapKeepsItsNamespace() {
        myFixture.configureByText("folded.phel", "(ns app.main)\n#:app{:a 1\n  :b 2}\n")
        val folds = PhelFoldingCollector().collectFoldingDescriptors(myFixture.file.node, myFixture.editor.document)

        assertEquals(listOf("#:app{...}"), folds.map { it.placeholderText })
    }
}
