package org.phellang.indexing.scanner

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.elementType
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelInteropShorthands.PHP_QUALIFIER
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.PhpClassResolver
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Finds the PHP code that a file uses. The class in a name is written as in the file, as its import may be in another one.
 *
 * | Found                         | Used                                 |
 * |-------------------------------|--------------------------------------|
 * | `App.User`, `User.`           | the class                            |
 * | `User/create`, `User/.getName`| the class, and a member of it        |
 * | `.getName`, `.-email`         | the method or the field of an object |
 * | `php/App.helper`              | the function or the constant         |
 */
internal object PhpUsageScanner {

    private const val CALLABLE = "php/callable"

    /** `App\User` or `App\User::create`. */
    private val NAME_IN_STRING = Regex("""\\?(\w+(?:\\\w+)+(?:::\w+)?)""")

    fun usagesIn(file: PhelFile): Set<String> =
        PsiTreeUtil.collectElements(file) { it is PhelSymbol || it is PhelList || it.elementType == PhelTypes.STRING }
            .flatMap { element ->
                when (element) {
                    is PhelSymbol -> namesIn(element)
                    is PhelList -> methodsNamedIn(element)
                    else -> namesInString(element)
                }
            }
            .filterTo(HashSet(), ::isPhp)

    private fun isPhp(name: String): Boolean =
        name.startsWith('.') || PhelInteropShorthands.isPhpQualified(name) || PhelInteropShorthands.isInteropClassName(name)

    private fun namesIn(symbol: PhelSymbol): List<String> =
        if (PhelTypeTags.isTypeTag(symbol)) classesInTag(symbol.text) else listOf(symbol.text)

    private fun namesInString(string: PsiElement): List<String> {
        // Phel reads a `\` that escapes nothing as it is, so one is as good as two.
        val text = string.text.removeSurrounding("\"").replace("\\\\", "\\")
        if (PhelTypeTags.isTagInString(string)) return classesInTag(text)

        val (name) = NAME_IN_STRING.matchEntire(text)?.destructured ?: return emptyList()
        return listOf("\\" + name.replace("::", "/"))
    }

    /** Only in a tag, `app.User` is a class too. Everywhere else it needs a `\` in front. */
    private fun classesInTag(tag: String): List<String> = PhelTypeTags.members(tag).mapNotNull { (name) ->
        if ('.' in name) PhpClassResolver.phpFqnFromUseEntry(name) else name
    }

    /** Those that a list names on their own, without the class. */
    private fun methodsNamedIn(list: PhelList): List<String> = when (PhelFormWalker.headText(list)) {
        CALLABLE -> listOf(callableOf(PhelPsiUtils.activeForms(list).drop(1).map { it.text }))
        in PhelSpecialForms.METHOD_HOLDING -> methodsIn(PhelPsiUtils.activeForms(list))
        else -> emptyList()
    }

    private fun methodsIn(type: List<PhelForm>): List<String> = type.filterIsInstance<PhelList>().mapNotNull { method ->
        PhelFormWalker.headText(method)?.let { "${typeInFrontOf(method, type)}/$it" }
    }

    /** For `(php/callable helper)`, `(php/callable App.User create)` and `(php/callable user getName)`. */
    private fun callableOf(arguments: List<String>): String {
        val (target, method) = arguments + listOf("", "")

        return when {
            method.isEmpty() -> PHP_QUALIFIER + target
            PhelInteropShorthands.isInteropClassName(target) -> "$target/$method"
            else -> ".$method"
        }
    }

    /** `App.Shape` for the `(area [this] 1)` of `(reify App.Shape (area [this] 1))`. */
    private fun typeInFrontOf(method: PhelList, forms: List<PhelForm>): String =
        forms.takeWhile { it !== method }.mapNotNull(PhelPsiUtils::asSymbol).last().text
}
