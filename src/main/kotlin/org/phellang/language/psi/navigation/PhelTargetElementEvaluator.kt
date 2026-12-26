package org.phellang.language.psi.navigation

import com.intellij.codeInsight.TargetElementEvaluatorEx
import com.intellij.codeInsight.TargetElementEvaluatorEx2
import com.intellij.codeInsight.TargetElementUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.impl.PsiMultiReference
import com.intellij.util.BitUtil
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelSymbolChars
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.references.PhpClassReference

/** Finds the definition at the caret. The platform alone misses `{:keys [user/id]}`, where only `id` is the name. */
class PhelTargetElementEvaluator : TargetElementEvaluatorEx2(), TargetElementEvaluatorEx {

    override fun getNamedElement(element: PsiElement): PsiElement? =
        (element.parent as? PhelSymbol)?.takeIf(PhelSymbolAnalyzer::isDefinition)

    /** Without it, Rename at the unknown `Foo` of `^Foo|Bar` would change the whole tag. */
    override fun isAcceptableNamedParent(parent: PsiElement): Boolean =
        parent !is PhelSymbol || !PhelTypeTags.isTypeTag(parent)

    /**
     * Go to Declaration at `(Foo. 1)` opens the constructor. Rename and Find Usages, which also take a name for an
     * element, are for the class.
     */
    override fun getElementByReference(ref: PsiReference, flags: Int): PsiElement? {
        if (ref !is PsiMultiReference || !BitUtil.isSet(flags, TargetElementUtil.ELEMENT_NAME_ACCEPTED)) return null

        return ref.references.firstNotNullOfOrNull { (it as? PhpClassReference)?.resolve() }
    }

    /** The platform alone finds no name when the caret is right behind `valid?`, as no name in Java ends like that. */
    override fun isIdentifierPart(file: PsiFile, text: CharSequence, offset: Int): Boolean =
        PhelSymbolChars.isSymbolPart(text[offset])
}
