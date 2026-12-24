package org.phellang.completion.infrastructure

import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.PrioritizedLookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import org.phellang.language.infrastructure.PhelIcons
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.MemberKind
import org.phellang.language.psi.references.PhpClassResolver
import org.phellang.language.psi.references.PhpMemberInfo
import org.phellang.registry.PhelCompletionPriority

/**
 * Completion for the PHP classes a file imports with `(:use ...)`. For a class `Foo`:
 *
 * - `Foo`, as in `(new Foo ...)` or a `catch`
 * - `Foo.`, the same as `(new Foo ...)`
 * - `Foo/`, to type a static member after it
 * - `Foo/name` for each public member, when the PHP plugin is there to list them
 */
object PhelUsedClassCompletionHelper {
    fun addUsedClassCompletions(result: CompletionResultSet, file: PhelFile) {
        val classes = PhelNamespaceUtils.extractUsedClasses(file)
        if (classes.isEmpty()) return

        val fqnByShort = PhelNamespaceUtils.buildUseFqnIndex(file)

        for (className in classes) {
            result.addElement(usedClassLookup(className))
            result.addElement(constructorLookup(className))
            result.addElement(staticPrefixLookup(className))

            val fqn = fqnByShort[className] ?: "\\$className"
            for (member in PhpClassResolver.listMembers(file.project, fqn)) {
                result.addElement(memberLookup(className, member))
            }
        }
    }

    private fun memberLookup(
        className: String,
        member: PhpMemberInfo,
    ) = PrioritizedLookupElement.withPriority(
        LookupElementBuilder.create("$className/${member.name}")
            .withIcon(PhelIcons.FILE)
            .withTypeText(memberTypeText(member), true)
            .withTailText(memberTailText(member), true),
        // Above the bare `Foo/`.
        PhelCompletionPriority.PHP_INTEROP.value + 0.1,
    )

    private fun memberTypeText(member: PhpMemberInfo): String = when (member.kind) {
        MemberKind.METHOD -> if (member.isStatic) "static method" else "method"
        MemberKind.CONSTANT -> "constant"
        MemberKind.FIELD -> if (member.isStatic) "static field" else "field"
    }

    private fun memberTailText(member: PhpMemberInfo): String = when (member.kind) {
        MemberKind.METHOD -> " — ${member.signature}"
        else -> ""
    }

    private fun usedClassLookup(className: String) = PrioritizedLookupElement.withPriority(
        LookupElementBuilder.create(className)
            .withIcon(PhelIcons.FILE)
            .withTypeText("PHP class (use)", true)
            .withTailText(" — bare reference", true),
        PhelCompletionPriority.PHP_INTEROP.value
    )

    private fun constructorLookup(className: String) = PrioritizedLookupElement.withPriority(
        LookupElementBuilder.create("$className.")
            .withIcon(PhelIcons.FILE)
            .withTypeText("(new $className ...)", true)
            .withTailText(" — constructor", true),
        PhelCompletionPriority.PHP_INTEROP.value
    )

    private fun staticPrefixLookup(className: String) = PrioritizedLookupElement.withPriority(
        LookupElementBuilder.create("$className/")
            .withIcon(PhelIcons.FILE)
            .withTypeText("($className/method ...)", true)
            .withTailText(" — static call/member", true),
        PhelCompletionPriority.PHP_INTEROP.value
    )
}
