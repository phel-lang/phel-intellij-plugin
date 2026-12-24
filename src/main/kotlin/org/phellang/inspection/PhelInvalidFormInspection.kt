package org.phellang.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiFile
import org.phellang.inspection.analysis.PhelAliasConflictFinder
import org.phellang.inspection.analysis.PhelDuplicateDefinitionFinder
import org.phellang.inspection.analysis.PhelDuplicateKeyFinder
import org.phellang.inspection.analysis.PhelLoopHeadFinder
import org.phellang.inspection.analysis.PhelNsClauseFinder
import org.phellang.inspection.analysis.PhelPatternProblemFinder
import org.phellang.inspection.analysis.PhelRecurTarget
import org.phellang.inspection.analysis.PhelUnknownTypeTagFinder
import org.phellang.inspection.quickfixes.PhelReplaceTypeTagQuickFix
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelPhpNames
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelLocalBindingScope
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.analysis.PhelThreadedSteps
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.PhelDefinitionSearcher
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Reports special forms and core macros the compiler refuses because of how they are put together. The table in
 * `PhelInvalidForm.html` lists what is checked, with the code the compiler gives each.
 */
class PhelInvalidFormInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitFile(file: PsiFile) {
                for (problem in PhelDuplicateDefinitionFinder.problemsIn(file as? PhelFile ?: return)) {
                    val line = file.fileDocument.getLineNumber(problem.first.textOffset) + 1
                    val message = if (problem.isSameClassOnly) {
                        "'${problem.name}' and '${problem.first.text}' (line $line) become the same PHP class"
                    } else {
                        "'${problem.name}' is already defined on line $line"
                    }
                    report(problem.element, "PHEL004", message)
                }
            }

            override fun visitList(list: PhelList) {
                val forms = PhelPsiUtils.activeForms(list)
                val head = PhelPsiUtils.asSymbol(forms.firstOrNull()) ?: return
                val name = head.text
                if (forms.any(::mayStandForSeveralForms)) return
                if (PhelFormWalker.isInQuoteContext(list)) return
                if (isNameOfTheFile(head)) return

                if (name in PhelBindingVector.LOOPS && isBrokenLoop(name, forms)) return
                for (problem in PhelPatternProblemFinder.problemsIn(list)) report(problem.element, "PHEL008", problem.message)
                if (name !in CHECKED_HEADS || PhelLocalBindingScope.resolvesToLocalBinding(head, name)) return
                if (name in PhelSpecialForms.DEFINITION_FORMS) checkDefinedNames(name, forms)

                val isThreaded = PhelThreadedSteps.isStep(list)
                if (name in PhelSpecialForms.CONDITIONAL_THREADING) checkClauses(head, if (isThreaded) forms.size else forms.size - 1)
                if (isThreaded) return

                when (name) {
                    RECUR -> checkRecur(list, head, forms.size - 1)
                    CASE -> checkCaseConstants(forms)
                    NS -> for (problem in PhelNsClauseFinder.problemsIn(forms) + PhelAliasConflictFinder.problemsIn(forms)) {
                        report(problem.element, problem.code, problem.message)
                    }

                    in PhelSpecialForms.WITH_FIELDS -> checkFields(forms)
                    DECLARE -> checkDeclaredNames(forms)
                    PROTOCOL -> checkMethods(forms, "PHEL005", "Give all its arities in one form")
                    INTERFACE -> checkMethods(forms, "PHEL009", "Give each arity a name of its own")
                    else -> checkBindings(name, forms.getOrNull(1) as? PhelVec ?: return)
                }
            }

            /** `(:refer-clojure :exclude [for])` lets a file have a `for` of its own, with rules of its own. */
            private fun isNameOfTheFile(head: PhelSymbol): Boolean {
                val name = head.text
                if (name !in CHECKED_HEADS && name !in PhelSpecialForms.LET_LIKE) return false
                val file = head.containingFile as? PhelFile ?: return false

                return PhelNamespaceUtils.isReferredSymbol(file, name) || PhelDefinitionSearcher.findInCurrentFile(head, name).isNotEmpty()
            }

            override fun visitSymbol(symbol: PhelSymbol) {
                checkPhpName(symbol)
                for (type in PhelUnknownTypeTagFinder.unknownTypesIn(symbol)) {
                    val fix = PhelUnknownTypeTagFinder.suggestionFor(type)?.let { PhelReplaceTypeTagQuickFix(type, it) }
                    val isCertain = PhelUnknownTypeTagFinder.isCertain(type)
                    holder.registerProblem(
                        symbol,
                        "[PHEL001] '$type' is no type" + if (isCertain) "" else ", unless PHP has a class of that name",
                        if (isCertain) ProblemHighlightType.GENERIC_ERROR_OR_WARNING else ProblemHighlightType.WARNING,
                        *listOfNotNull(fix).toTypedArray(),
                    )
                }
            }

            /** `php/Foo::BAR` is left to [PhelSupersededFormInspection][org.phellang.inspection.deprecated.PhelSupersededFormInspection]. */
            private fun checkPhpName(symbol: PhelSymbol) {
                if (!symbol.text.startsWith(PhelInteropShorthands.PHP_QUALIFIER)) return
                val name = symbol.text.removePrefix(PhelInteropShorthands.PHP_QUALIFIER)
                if (name.isEmpty() || "::" in name || PhelPhpNames.isValid(name)) return
                if (PhelFormWalker.isQuotedData(symbol)) return
                if (PhelFormWalker.enclosingLists(symbol).firstOrNull()?.let(PhelFormWalker::isInQuoteContext) == true) return

                report(symbol, "PHEL007", "'$name' is no PHP name. Expected: letters, digits and underscores")
            }

            private fun isBrokenLoop(name: String, forms: List<PhelForm>): Boolean {
                val head = forms.getOrNull(1) as? PhelVec ?: return false
                if (PhelPsiUtils.activeForms(head).any(::mayStandForSeveralForms)) return true
                val problem = PhelLoopHeadFinder.problemIn(name, head) ?: return false

                report(problem.element, "PHEL005", problem.message)
                return true
            }

            /** `(cond-> x test form ...)`: [argumentCount] is that of the call that runs. */
            private fun checkClauses(head: PhelSymbol, argumentCount: Int) {
                if (argumentCount > 0 && argumentCount % 2 == 0) {
                    report(head, "PHEL005", "Wrong clauses for '${head.text}'. Expected: a form for every test.")
                }
            }

            private fun checkRecur(list: PhelList, head: PsiElement, argumentCount: Int) {
                when (val target = PhelRecurTarget.of(list)) {
                    is PhelRecurTarget.None -> report(head, "PHEL010", "Cannot use 'recur' here: ${target.reason}")
                    is PhelRecurTarget.Frame ->
                        if (target.argumentCount != null && target.argumentCount != argumentCount) {
                            report(
                                head,
                                "PHEL010",
                                "Wrong number of args ($argumentCount) passed to 'recur'. Expected: ${target.argumentCount}.",
                            )
                        }

                    PhelRecurTarget.Unknown -> Unit
                }
            }

            /** `(case x 1 :a (2 3) :b :default)`: every other form is a constant or a list of them, a lone last one the default. */
            private fun checkCaseConstants(forms: List<PhelForm>) {
                val constants = forms.drop(2).chunked(2).filter { it.size == 2 }.flatMap { (constant, _) ->
                    if (constant is PhelList && constant.readerMacros.isEmpty()) PhelPsiUtils.activeForms(constant) else listOf(constant)
                }
                for (constant in PhelDuplicateKeyFinder.repeated(constants)) {
                    report(constant, "PHEL005", "Duplicate case constant: ${constant.text}")
                }
            }

            private fun checkDefinedNames(head: String, forms: List<PhelForm>) {
                for (form in if (head == DECLARE) forms.drop(1) else listOfNotNull(forms.getOrNull(1))) {
                    val symbol = PhelPsiUtils.asSymbol(form) ?: continue
                    val namespace = PhelPsiUtils.getQualifier(symbol)?.takeUnless { symbol.text.endsWith("/") } ?: continue
                    if (namespace == PhelNamespaceForm.fileNamespace(symbol.containingFile as PhelFile)) continue

                    report(symbol, "PHEL007", "Cannot define '${symbol.text}' outside the current namespace")
                }
            }

            private fun checkFields(forms: List<PhelForm>) {
                val fields = forms.getOrNull(2) as? PhelVec ?: return
                val seen = HashSet<String>()
                for (field in PhelPsiUtils.activeForms(fields).mapNotNull(PhelPsiUtils::asSymbol)) {
                    if (!seen.add(field.text)) report(field, "PHEL007", "Field ${field.text} is declared more than once")
                }
            }

            private fun checkDeclaredNames(forms: List<PhelForm>) {
                for (form in forms.drop(1).filter { PhelPsiUtils.asSymbol(it) == null && it.readerMacros.isEmpty() }) {
                    report(form, "PHEL005", "'declare' takes names only")
                }
            }

            private fun checkMethods(forms: List<PhelForm>, code: String, advice: String) {
                val names = forms.drop(2).filterIsInstance<PhelList>()
                    .mapNotNull { PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(it).firstOrNull()) }
                val seen = HashSet<String>()
                for (name in names) {
                    if (!seen.add(name.text)) report(name, code, "Method ${name.text} is declared more than once. $advice.")
                }
            }

            private fun checkBindings(head: String, vector: PhelVec) {
                val entries = PhelPsiUtils.activeForms(vector)
                if (entries.any(::mayStandForSeveralForms)) return

                val (code, expected) = when (head) {
                    in PAIRED -> ("PHEL008" to "a value for every name").takeIf { entries.size % 2 != 0 }
                    in PAIRED_BY_MACRO -> ("PHEL005" to "a value for every name").takeIf { entries.size % 2 != 0 }
                    in SINGLE_PAIR -> ("PHEL005" to "exactly one name and its value").takeIf { entries.size != 2 }
                    FOREACH -> ("PHEL007" to "[value coll] or [key value coll]").takeIf { entries.size !in 2..3 }
                    else -> null
                } ?: return

                report(vector, code, "Wrong bindings for '$head'. Expected: $expected.")
            }

            private fun report(element: PsiElement, code: String, problem: String) {
                if (!PhelReadForms.isRead(element)) return
                holder.registerProblem(element, "[$code] $problem", ProblemHighlightType.GENERIC_ERROR_OR_WARNING)
            }
        }
    }

    private fun mayStandForSeveralForms(form: PhelForm): Boolean = PhelReadForms.mayStandForSeveralForms(form)

    private companion object {
        const val NS = "ns"
        const val RECUR = "recur"
        const val CASE = "case"
        const val FOREACH = "foreach"
        const val DECLARE = "declare"
        const val PROTOCOL = "defprotocol"
        const val INTERFACE = "definterface"
        val PAIRED = setOf("let", "loop")
        val PAIRED_BY_MACRO = setOf("binding", "with-redefs", "with-open")
        val SINGLE_PAIR = setOf("if-let", "when-let", "if-some", "when-some", "when-first", "dotimes")
        val CHECKED_HEADS = PhelSpecialForms.DEFINITION_FORMS + PhelSpecialForms.CONDITIONAL_THREADING +
                PAIRED + PAIRED_BY_MACRO + SINGLE_PAIR + setOf(NS, RECUR, CASE, FOREACH)
    }
}
