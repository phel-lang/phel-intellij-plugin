package org.phellang.language.psi.references

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelInteropShorthands.METHOD_MARK
import org.phellang.language.psi.PhelInteropShorthands.STATIC_FIELD_MARK
import org.phellang.language.psi.PhelInteropShorthands.memberMark
import java.lang.reflect.InvocationTargetException

/**
 * The only place that touches the classes of the PHP plugin.
 *
 * The plugin is optional, so it is no compile-time dependency and is reached through reflection. When it is absent, or
 * its API is not as expected, nothing is found.
 */
internal object PhpIndexBridge {
    private val LOG = Logger.getInstance(PhpIndexBridge::class.java)

    const val CONSTRUCTOR_NAME = "__construct"

    private val phpIndexClass: Class<*>? by lazy { findClass("com.jetbrains.php.PhpIndex") }
    private val declarationClass: Class<*>? by lazy { findClass("com.jetbrains.php.lang.psi.elements.PhpNamedElement") }
    private val methodClass: Class<*>? by lazy { findClass("com.jetbrains.php.lang.psi.elements.Method") }
    private val namespaceClass: Class<*>? by lazy { findClass("com.jetbrains.php.lang.psi.elements.PhpNamespace") }
    private val typeClass: Class<*>? by lazy { findClass("com.jetbrains.php.lang.psi.elements.PhpClass") }
    private val fileClass: Class<*>? by lazy { findClass("com.jetbrains.php.lang.psi.PhpFile") }

    private fun findClass(name: String): Class<*>? =
        try {
            Class.forName(name, false, javaClass.classLoader)
        } catch (_: ClassNotFoundException) {
            null
        }

    /** False when the PHP plugin is not installed. */
    fun isAvailable(): Boolean = phpIndexClass != null

    /** Classes, interfaces, traits and enums. */
    fun findClassesByFqn(project: Project, fqn: String): List<PsiElement> =
        askForClasses(project, fqn).orEmpty()

    /** The same by their short name, in any namespace. */
    fun findClassesByName(project: Project, name: String): List<PsiElement> =
        listOf("getClassesByName", "getInterfacesByName", "getTraitsByName").flatMap { askIndex(project, it, name).orEmpty() }

    /** Null when PHP gives no answer, as without its plugin. */
    fun hasClassOrConstant(project: Project, fqn: String): Boolean? {
        val classes = askForClasses(project, fqn) ?: return null

        return classes.isNotEmpty() || (askIndex(project, "getConstantsByFQN", fqn) ?: return null).isNotEmpty()
    }

    /** `getClassesByFQN` would miss interfaces, such as `PersistentMapInterface`. */
    private fun askForClasses(project: Project, fqn: String): List<PsiElement>? = askIndex(project, "getAnyByFQN", fqn)

    private fun askIndex(project: Project, question: String, name: String): List<PsiElement>? {
        val phpIndex = phpIndexClass ?: return null
        return try {
            val instance = phpIndex.getMethod("getInstance", Project::class.java).invoke(null, project)
            val found = phpIndex.getMethod(question, String::class.java).invoke(instance, name) as? Collection<*>
            found.orEmpty().filterIsInstance<PsiElement>()
        } catch (t: Throwable) {
            rethrowIfPlatformControlFlow(t)
            LOG.warn("PHP lookup failed for '$name'", t)
            null
        }
    }

    fun isMethod(element: PsiElement): Boolean = methodClass?.isInstance(element) == true

    fun isNamespace(element: PsiElement): Boolean = namespaceClass?.isInstance(element) == true

    /** True for what a class has its full name from: the file, the namespace or the name of that, and itself. */
    fun decidesOnClassName(element: PsiElement): Boolean =
        isNamespace(element) || element.parent?.let(::isNamespace) == true ||
                typeClass?.isInstance(element) == true || fileClass?.isInstance(element) == true

    /**
     * What PHP calls [element]: `\App\User` for a class, `\App\User.create` and `\App\User.$count` for its members.
     * Null for what is no declaration.
     */
    fun fqnOf(element: PsiElement): String? =
        if (declarationClass?.isInstance(element) == true) call(element, "getFQN") as? String else null

    /** [memberName] is what Phel writes behind the `Foo/`: `create`, `LIMIT`, `$count` or `.area`. */
    fun findMemberInClass(phpClass: PsiElement, memberName: String): List<PsiElement> {
        val mark = memberMark(memberName)
        fun named(accessor: String) = membersOf(phpClass, accessor).filter { nameOf(it) == memberName.removePrefix(mark) }

        // The PHP plugin counts the constants among the fields.
        val members = when (mark) {
            STATIC_FIELD_MARK -> named("getFields").filterNot(::isConstant)
            METHOD_MARK -> named("getMethods")
            else -> named("getMethods") + named("getFields").filter(::isConstant)
        }

        return members.filterIsInstance<PsiElement>()
    }

    fun collectMembers(phpClass: PsiElement): List<PhpMemberInfo> {
        val out = mutableListOf<PhpMemberInfo>()

        membersOf(phpClass, "getMethods").forEach { method ->
            val name = nameOf(method) ?: return@forEach
            if (name == CONSTRUCTOR_NAME) return@forEach // surfaced via `Class.`, not `Class/`
            if (!isPublic(method)) return@forEach
            val element = method as? PsiElement ?: return@forEach
            out += PhpMemberInfo(name, MemberKind.METHOD, isStatic(method), methodSignature(method, name), element)
        }

        membersOf(phpClass, "getFields").forEach { field ->
            val name = nameOf(field) ?: return@forEach
            if (!isPublic(field)) return@forEach
            val element = field as? PsiElement ?: return@forEach
            val isConstant = isConstant(field)
            val kind = if (isConstant) MemberKind.CONSTANT else MemberKind.FIELD
            out += PhpMemberInfo(name, kind, isConstant || isStatic(field), name, element)
        }

        return out
    }

    /** What [method] of [target] answers, or null when there is no such method or it fails. */
    internal fun call(target: Any, method: String): Any? =
        try {
            target.javaClass.getMethod(method).invoke(target)
        } catch (t: Throwable) {
            rethrowIfPlatformControlFlow(t)
            LOG.warn("Reflective call to PHP '$method()' failed", t)
            null
        }

    /**
     * Reflection wraps what the callee throws, so a [ProcessCanceledException] from the PHP index arrives inside an
     * [InvocationTargetException]. Swallowing it would break the cancellation of read actions.
     */
    private fun rethrowIfPlatformControlFlow(t: Throwable) {
        val cause = (t as? InvocationTargetException)?.targetException ?: t
        if (cause is ProcessCanceledException || cause is IndexNotReadyException || cause is Error) {
            throw cause
        }
    }

    private fun membersOf(phpClass: PsiElement, accessor: String): List<Any> =
        (call(phpClass, accessor) as? Collection<*>).orEmpty().filterNotNull()

    private fun nameOf(member: Any): String? = call(member, "getName") as? String

    private fun isConstant(field: Any): Boolean = call(field, "isConstant") as? Boolean ?: false

    private fun methodSignature(method: Any, name: String): String {
        val parameters = call(method, "getParameters") as? Array<*> ?: return "$name(...)"
        val rendered = parameters.joinToString(", ") { parameter -> parameter?.let(::nameOf)?.let { "$$it" } ?: "?" }

        return "$name($rendered)"
    }

    /** True when the modifier cannot be read, too: better one member too many than none at all. */
    fun isPublic(member: Any): Boolean = askModifier(member, "isPublic") ?: true

    private fun isStatic(member: Any): Boolean = askModifier(member, "isStatic") ?: false

    private fun askModifier(member: Any, question: String): Boolean? =
        call(member, "getModifier")?.let { call(it, question) } as? Boolean
}
