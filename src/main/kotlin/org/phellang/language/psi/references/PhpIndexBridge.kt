package org.phellang.language.psi.references

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import java.lang.reflect.InvocationTargetException

/**
 * The reflective bridge to the JetBrains PHP plugin. Everything that touches `com.jetbrains.php.*`
 * lives here, so the resolver above can be read as plain Phel→PHP mapping.
 *
 * The PHP plugin is not a compile-time dependency — Phel support must not break in IDEA Community
 * just because PHP isn't on the classpath — so `PhpIndex` and every method on the objects it returns
 * are reached reflectively. When the plugin is absent, or its API isn't the shape we expect, every
 * call degrades to "nothing found" and lets the Phel-only resolution stay authoritative.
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

    /** False when the PHP plugin isn't installed — callers should then return no PHP targets. */
    fun isAvailable(): Boolean = phpIndexClass != null

    /**
     * The PHP declarations for [fqn] — classes, interfaces, traits and enums alike. Every
     * `PhpClass` the PHP plugin returns is a [PsiElement]; anything else would be an API-shape
     * surprise and is dropped, consistent with the bridge's degrade-to-nothing contract.
     */
    fun findClassesByFqn(project: Project, fqn: String): List<PsiElement> {
        val phpIndex = phpIndexClass ?: return emptyList()
        return try {
            val instance = phpIndex.getMethod("getInstance", Project::class.java).invoke(null, project)
            // `getAnyByFQN` covers interfaces such as `PersistentMapInterface`, which
            // `getClassesByFQN` would miss.
            val getByFqn = phpIndex.getMethod("getAnyByFQN", String::class.java)
            val phpTypes = getByFqn.invoke(instance, fqn) as? Collection<*> ?: return emptyList()
            phpTypes.filterIsInstance<PsiElement>()
        } catch (t: Throwable) {
            rethrowIfPlatformControlFlow(t)
            LOG.warn("PHP type lookup failed for '$fqn'", t)
            emptyList()
        }
    }

    /** The declaration(s) of [memberName] on [phpClass] — a method or a field/constant. */
    fun findMemberInClass(phpClass: PsiElement, memberName: String): List<PsiElement> =
        // In the PHP plugin's model the fields include the constants.
        (membersOf(phpClass, "getMethods") + membersOf(phpClass, "getFields"))
            .filter { nameOf(it) == memberName }
            .filterIsInstance<PsiElement>()

    /** The public members of [phpClass] surfaced for completion — private/protected are excluded. */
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
     * Reflection wraps whatever the callee threw in an [InvocationTargetException], so a
     * [ProcessCanceledException] out of a PHP stub-index query does *not* arrive as a PCE and is
     * invisible to every PCE-aware catch upstream. Swallowing it would break read-action
     * cancellation (this runs under `PhelReference.multiResolve`). Rethrow anything the platform
     * owns; everything else is a genuine "the PHP plugin's API is not the shape we expect".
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

    /**
     * Anything not explicitly private/protected is callable from Phel. A member whose modifier cannot be read
     * counts as public: offering one we can't classify beats hiding every member of the class.
     */
    private fun isAccessible(member: Any): Boolean {
        val access = call(member, "getModifier")?.let { call(it, "getAccess") } ?: return true
        val name = call(access, "name") as? String ?: return true

        return name.uppercase() == "PUBLIC"
    }
}
