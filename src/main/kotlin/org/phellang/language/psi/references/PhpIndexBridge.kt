package org.phellang.language.psi.references

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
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

    private val phpIndexClass: Class<*>? by lazy {
        try {
            Class.forName("com.jetbrains.php.PhpIndex", false, javaClass.classLoader)
        } catch (_: ClassNotFoundException) {
            null
        }
    }

    /** False when the PHP plugin is not installed. */
    fun isAvailable(): Boolean = phpIndexClass != null

    /** Classes, interfaces, traits and enums. */
    fun findClassesByFqn(project: Project, fqn: String): List<PsiElement> {
        val phpIndex = phpIndexClass ?: return emptyList()
        return try {
            val instance = phpIndex.getMethod("getInstance", Project::class.java).invoke(null, project)
            // `getClassesByFQN` would miss interfaces, such as `PersistentMapInterface`.
            val getByFqn = phpIndex.getMethod("getAnyByFQN", String::class.java)
            val phpTypes = getByFqn.invoke(instance, fqn) as? Collection<*> ?: return emptyList()
            phpTypes.filterIsInstance<PsiElement>()
        } catch (t: Throwable) {
            rethrowIfPlatformControlFlow(t)
            LOG.warn("PHP type lookup failed for '$fqn'", t)
            emptyList()
        }
    }

    fun findMemberInClass(phpClass: PsiElement, memberName: String): List<PsiElement> =
        // The PHP plugin counts the constants among the fields.
        (membersOf(phpClass, "getMethods") + membersOf(phpClass, "getFields"))
            .filter { nameOf(it) == memberName }
            .filterIsInstance<PsiElement>()

    fun collectMembers(phpClass: PsiElement): List<PhpMemberInfo> {
        val out = mutableListOf<PhpMemberInfo>()

        membersOf(phpClass, "getMethods").forEach { method ->
            val name = nameOf(method) ?: return@forEach
            if (name == CONSTRUCTOR_NAME) return@forEach // surfaced via `Class.`, not `Class/`
            if (!isAccessible(method)) return@forEach
            val element = method as? PsiElement ?: return@forEach
            val isStatic = call(method, "isStatic") as? Boolean ?: false
            out += PhpMemberInfo(name, MemberKind.METHOD, isStatic, methodSignature(method, name), element)
        }

        membersOf(phpClass, "getFields").forEach { field ->
            val name = nameOf(field) ?: return@forEach
            if (!isAccessible(field)) return@forEach
            val element = field as? PsiElement ?: return@forEach
            val isConstant = call(field, "isConstant") as? Boolean ?: false
            val isStatic = call(field, "isStatic") as? Boolean ?: isConstant
            val kind = if (isConstant) MemberKind.CONSTANT else MemberKind.FIELD
            out += PhpMemberInfo(name, kind, isStatic, name, element)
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
    fun rethrowIfPlatformControlFlow(t: Throwable) {
        val cause = (t as? InvocationTargetException)?.targetException ?: t
        if (cause is ProcessCanceledException || cause is IndexNotReadyException || cause is Error) {
            throw cause
        }
    }

    private fun membersOf(phpClass: PsiElement, accessor: String): List<Any> =
        (call(phpClass, accessor) as? Collection<*>).orEmpty().filterNotNull()

    private fun nameOf(member: Any): String? = call(member, "getName") as? String

    private fun methodSignature(method: Any, name: String): String {
        val parameters = call(method, "getParameters") as? Array<*> ?: return "$name(...)"
        val rendered = parameters.joinToString(", ") { parameter -> parameter?.let(::nameOf)?.let { "$$it" } ?: "?" }

        return "$name($rendered)"
    }

    /** True when the modifier cannot be read, too: better one member too many than none at all. */
    private fun isAccessible(member: Any): Boolean {
        val access = call(member, "getModifier")?.let { call(it, "getAccess") } ?: return true
        val name = call(access, "name") as? String ?: return true

        return name.uppercase() == "PUBLIC"
    }
}
