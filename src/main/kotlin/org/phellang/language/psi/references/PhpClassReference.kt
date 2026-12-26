package org.phellang.language.psi.references

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiPolyVariantReferenceBase
import com.intellij.psi.ResolveResult
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The reference of what names a PHP class: `App.Foo`, the `Foo` of `Foo/create`, and each one of the type tag
 * `^Foo|Bar`, where it can be the class that Phel makes of a `(defrecord Foo ...)`. As in [PhelReference], the dot of
 * `(Foo. 1)` belongs to it.
 */
internal class PhpClassReference private constructor(
    symbol: PhelSymbol,
    private val fqn: String,
    private val rangeIn: (String) -> TextRange,
) : PsiPolyVariantReferenceBase<PhelSymbol>(symbol, /* soft = */ true) {

    private val className: String get() = value.removeSuffix(".")
    private val shortName: String get() = shortNameOf(className)

    /** True for the `F` of a `(:use App.Foo :as F)`, which stays when the class gets another name. */
    val isAlias: Boolean get() = shortName != shortNameOf(fqn)

    /** Not kept: a rename changes the first name of `^Foo|Foo` before it comes to the second one. */
    override fun getRangeInElement(): TextRange = rangeIn(myElement.text)

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> = PsiElementResolveResult.createResults(
        when {
            PhelTypeTags.isTypeTag(myElement) -> findOwnTypes().ifEmpty(::findPhpClasses)
            namesPhpClass() -> findPhpClasses()
            else -> emptyList()
        }
    )

    /** The first one, as in [PhelReference]: a library may bring a class that another has too. */
    override fun resolve(): PsiElement? = multiResolve(false).firstOrNull()?.element

    private fun findPhpClasses(): List<PsiElement> = PhpIndexBridge.findClassesByFqn(myElement.project, fqn)

    /** False when something of Phel has the name. */
    private fun namesPhpClass(): Boolean = '/' in myElement.text ||
            (myElement.reference as PsiPolyVariantReference).multiResolve(false).any { it.element !is PhelSymbol }

    /** For the `^Foo` of a namespace with a `(defrecord Foo ...)`, but neither for `^\Foo` nor for an imported `Foo`. */
    private fun findOwnTypes(): List<PsiElement> {
        val isImported = className in PhelNamespaceUtils.extractUsedClasses(myElement.containingFile as PhelFile)

        return if (isImported || fqn != "\\$className") emptyList()
        else PhelDefinitionSearcher.findOwnTypes(myElement, className)
    }

    override fun isReferenceTo(element: PsiElement): Boolean =
        (element !is PhelSymbol || PhelTypeTags.isTypeTag(myElement)) && super.isReferenceTo(element)

    override fun handleElementRename(newElementName: String): PsiElement {
        if (!isAlias) {
            val end = rangeInElement.startOffset + className.length
            val shortNameRange = TextRange(end - shortName.length, end)
            PhelPsiUtils.changeToken(myElement, shortNameRange.replace(myElement.text, newElementName))
        }

        return myElement
    }

    companion object {
        private fun shortNameOf(name: String): String = PhelNamespaceUtils.extractShortClassName(name).orEmpty()

        /** Without the PHP plugin, which has the classes, only those in type tags. */
        fun allIn(symbol: PhelSymbol): List<PhpClassReference> {
            val file = symbol.containingFile as? PhelFile ?: return emptyList()
            if (PhelTypeTags.isTypeTag(symbol)) return allInTag(symbol, PhelNamespaceUtils.buildUseFqnIndex(file))
            if (!PhpIndexBridge.isAvailable()) return emptyList()

            val fqn = PhpClassResolver.classFqnOf(symbol) ?: return emptyList()
            return listOf(PhpClassReference(symbol, fqn) { TextRange(0, it.substringBeforeLast('/').length) })
        }

        private fun allInTag(tag: PhelSymbol, useFqnIndex: Map<String, String>): List<PhpClassReference> =
            PhelTypeTags.members(tag.text).mapIndexedNotNull { index, member ->
                PhpClassResolver.typeTagFqn(member.name, useFqnIndex)?.let { fqn ->
                    PhpClassReference(tag, fqn) {
                        PhelTypeTags.members(it).getOrNull(index)?.range ?: TextRange.EMPTY_RANGE
                    }
                }
            }
    }
}
