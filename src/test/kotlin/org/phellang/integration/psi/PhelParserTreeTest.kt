package org.phellang.integration.psi

import com.intellij.lang.ASTNode
import com.intellij.psi.impl.DebugUtil
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.elements.PhelElementType
import org.phellang.language.psi.elements.PhelTokenType
import java.io.File

/**
 * The trees of whole files, which show all that a change of the grammar moves. To accept a new tree, delete its `.txt`
 * and run the test twice: the first run writes the file and fails.
 */
class PhelParserTreeTest : PhelIntegrationTestCase() {

    private val samples = File("src/test/testData/parser").listFiles { file -> file.extension == "phel" }!!.sorted()

    fun testTheTreeOfEverySample() {
        for (sample in samples) {
            val tree = treeOf(sample)

            assertEquals(sample.name, sample.name.startsWith("broken"), PsiTreeUtil.hasErrorElements(tree.psi))
            assertSameLinesWithFile(sample.absolutePath.replace(".phel", ".txt"), DebugUtil.nodeTreeToString(tree, false))
        }
    }

    fun testTheSamplesHaveEveryKindOfNode() {
        val inSamples = samples.flatMapTo(HashSet()) { typesIn(treeOf(it)) }

        assertSameElements(inSamples, IElementType.enumerate(::isPhel).toSet())
    }

    private fun treeOf(sample: File): ASTNode = myFixture.configureByText(sample.name, sample.readText()).node

    private fun typesIn(node: ASTNode): Set<IElementType> =
        node.getChildren(null).flatMapTo(HashSet()) { typesIn(it) + it.elementType }.filterTo(HashSet(), ::isPhel)

    private fun isPhel(type: IElementType): Boolean = type is PhelElementType || type is PhelTokenType
}
