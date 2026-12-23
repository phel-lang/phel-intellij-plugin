package org.phellang.language.psi.analysis

import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelTypes

/** `#:foo{:bar 1}`, which reads as `{:foo/bar 1}`. Phel 1.0.0 added it, as Clojure has it. */
object PhelNamespacedMap {

    /** The `foo` of `#:foo{...}`, or null for a plain map. */
    fun namespaceOf(map: PhelMap): String? =
        map.node.findChildByType(PhelTypes.NS_MAP_PREFIX)?.text?.removePrefix("#:")

    /**
     * How the key [text], a keyword or a symbol, reads in a map of [namespace]: one with no namespace takes it, the
     * namespace `_` takes a key's own away, and any other stays. So does `::key`, whose namespace is the file's.
     */
    fun qualified(text: String, namespace: String?): String {
        if (namespace == null || text.startsWith("::")) return text
        val colon = if (text.startsWith(":")) ":" else ""
        val name = text.removePrefix(colon)

        return when {
            name.startsWith("_/") -> colon + name.removePrefix("_/")
            '/' in name.drop(1) -> text
            else -> "$colon$namespace/$name"
        }
    }
}
