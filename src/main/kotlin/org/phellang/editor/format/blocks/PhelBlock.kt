package org.phellang.editor.format.blocks

import com.intellij.formatting.Alignment
import com.intellij.formatting.Block
import com.intellij.formatting.Indent
import com.intellij.formatting.Spacing
import com.intellij.formatting.Wrap
import com.intellij.lang.ASTNode
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.formatter.common.AbstractBlock
import org.phellang.language.psi.PhelTypes

/**
 * One node of the formatting tree. Each bracketed form indents by one level, as the Enter handler does
 * (`PhelLineIndentProvider`): the two have to agree about a line. Arguments are not aligned.
 */
class PhelBlock(
    node: ASTNode,
    wrap: Wrap?,
    alignment: Alignment?,
    private val indent: Indent,
    private val rules: PhelFormattingRules,
) : AbstractBlock(node, wrap, alignment) {

    /** Read once, because [getSpacing] runs for every pair of siblings. */
    private val isFileRoot: Boolean = node.elementType is IFileElementType

    override fun buildChildren(): List<Block> {
        val childIndent = if (myNode.isBracketed()) Indent.getNormalIndent() else Indent.getNoneIndent()

        val children = mutableListOf<Block>()
        var child = myNode.firstChildNode
        var isInsideBrackets = false

        while (child != null) {
            if (!child.isWhitespaceOrEmpty()) {
                // Brackets stay at the outer level, and so does what stands before them, as in `'(a b)`.
                val isBracket = child.elementType in BRACKETS
                val indentForChild = if (isBracket || !isInsideBrackets) Indent.getNoneIndent() else childIndent
                if (isBracket) isInsideBrackets = true
                children += PhelBlock(child, null, null, indentForChild, rules)
            }
            child = child.treeNext
        }

        return children
    }

    override fun getIndent(): Indent = indent

    /** One space between forms, none next to a bracket. The author's line breaks stay. */
    override fun getSpacing(child1: Block?, child2: Block): Spacing? {
        if (child1 == null) return null

        // Each top-level form starts a line. Zero blank lines, the default, keeps the author's spacing.
        if (isFileRoot) {
            val lineFeeds = rules.blankLinesBetweenTopLevelForms + 1
            return Spacing.createSpacing(0, 0, lineFeeds, true, rules.keepBlankLines)
        }

        val hugsBracket = child1.isBracket() || child2.isBracket()
        val maxSpaces = if (hugsBracket || child1.isPrefix()) 0 else 1
        val minSpaces = if (child1.isFormComment()) 0 else maxSpaces
        if (child1.wouldJoin(child2)) return Spacing.createSpacing(1, 1, 0, true, rules.keepBlankLines)

        return Spacing.createSpacing(minSpaces, maxSpaces, 0, true, rules.keepBlankLines)
    }

    override fun isLeaf(): Boolean = myNode.firstChildNode == null

    private fun Block.isBracket(): Boolean = this is PhelBlock && node?.elementType in BRACKETS

    /** What belongs to the form right after it: `'x`, `^:a`, and `#"` with the pattern, which a space would change. */
    private fun Block.isPrefix(): Boolean {
        val node = (this as? PhelBlock)?.node ?: return false

        return node.elementType in PREFIXES ||
                node.elementType == PhelTypes.READER_MACRO && node.firstChildNode?.elementType != PhelTypes.TAG
    }

    /** `~ @x` unquotes what `x` holds, whereas `~@x` splices it. */
    private fun Block.wouldJoin(next: Block): Boolean =
        this is PhelBlock && next is PhelBlock && node?.elementType == PhelTypes.READER_MACRO &&
                node?.firstChildNode?.elementType == PhelTypes.TILDE && next.node?.chars?.startsWith("@") == true

    /** `#_x` and `#_ x` are both common, so either stays as written. */
    private fun Block.isFormComment(): Boolean = this is PhelBlock && node?.elementType == PhelTypes.FORM_COMMENT

    /** The tree also has wrapper nodes, such as the `form` around an element. They add no level. */
    private fun ASTNode.isBracketed(): Boolean = elementType in CONTAINERS

    private fun ASTNode.isWhitespaceOrEmpty(): Boolean =
        elementType == TokenType.WHITE_SPACE || textRange.isEmpty

    private companion object {
        /** Every form with brackets, the same ones as in `PhelPareditContainers.isContainer`. */
        val CONTAINERS = setOf(
            PhelTypes.LIST, PhelTypes.VEC, PhelTypes.MAP, PhelTypes.SET,
            PhelTypes.HASH_FN, PhelTypes.READER_CONDITIONAL, PhelTypes.READER_CONDITIONAL_SPLICE,
        )

        val PREFIXES = setOf(PhelTypes.HAT, PhelTypes.REGEX_START)

        val BRACKETS = setOf(
            PhelTypes.PAREN1, PhelTypes.PAREN2,
            PhelTypes.BRACKET1, PhelTypes.BRACKET2,
            PhelTypes.BRACE1, PhelTypes.BRACE2,
            PhelTypes.HASH_BRACE, PhelTypes.HASH_PAREN,
            PhelTypes.READER_COND, PhelTypes.READER_COND_SPLICE,
            PhelTypes.NS_MAP_PREFIX,
        )
    }
}
