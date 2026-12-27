package org.phellang.language.psi

/** Heads of special forms and macros, grouped by how they read what follows. */
object PhelSpecialForms {
    /**
     * Forms with a binding vector behind the head, as in `(let [x 1] ...)`.
     * `PhelBindingVector` tells what each of them binds: `binding` and `with-redefs` introduce no local.
     */
    val LET_LIKE: Set<String> = setOf(
        "let", "if-let", "when-let", "if-some", "when-some", "when-first",
        "loop", "for", "foreach", "binding", "with-redefs", "with-open", "dofor", "doseq", "dotimes",
    )

    val FUNCTION_DEFINING: Set<String> = setOf(
        "fn", "defn", "defn-", "defmacro", "defmacro-", "deftrace",
    )

    /** Threading macros whose steps each follow a test: `(cond-> x test (f 1))`. */
    val CONDITIONAL_THREADING: Set<String> = setOf("cond->", "cond->>")

    /**
     * Macros that pass an expression through their other forms, so the arguments written there are not the final ones.
     */
    val THREADING: Set<String> = setOf(
        "->", "->>", "as->", "some->", "some->>", "doto",
    ) + CONDITIONAL_THREADING

    /**
     * The heads that the compiler reads itself (`AnalyzePersistentList`), whatever else has the name: `(load x)` never
     * calls a `load` of your own.
     */
    val ALWAYS_SPECIAL: Set<String> = setOf(
        "def", "defonce", "ns", "in-ns", "use", "load", "fn", "quote", "var", "do", "break", "if", "apply", "let",
        "new", "recur", "try", "throw", "loop", "foreach", "set-var",
    )

    /** The forms that declare a program symbol. `ns` is none: it names a namespace. */
    val DEFINITION_FORMS: Set<String> = PhelDefinitionKind.coveredKeywords

    /**
     * Forms whose second element is a new name.
     * `defmethod` is none: `(defmethod area :circle ...)` names a multimethod that exists.
     */
    val NAME_DECLARING: Set<String> = DEFINITION_FORMS + "ns"

    val TYPE_DECLARING: Set<String> = setOf(
        "defstruct", "defstruct*", "definterface", "definterface*",
        "defrecord", "deftype", "defprotocol", "defenum",
    )

    /** Forms whose third element is a vector of fields. */
    val WITH_FIELDS: Set<String> = setOf("defstruct", "defstruct*", "defrecord", "deftype")

    /** Forms that hold methods, `(name [this x] ...)`, which read like calls and are none. */
    val METHOD_HOLDING: Set<String> = TYPE_DECLARING + setOf("reify", "extend-type", "extend-protocol")

    /**
     * Heads whose written arguments do not match their parameters one by one, so they can be neither counted nor
     * labelled. `use` is one of them, although the registry has a signature for it.
     */
    val VARIADIC_HEADS: Set<String> = setOf(
        "if", "if-not", "when", "when-not", "new",
        "do", "recur", "def", "def-", "defonce",
        "defstruct", "defstruct*", "definterface", "defexception", "declare", "ns", "quote", "var",
        "try", "catch", "finally", "throw", "case", "cond", "condp", "and", "or",
        "comment", "deftest", "is", "are", "testing", "with-output-buffer",
        "import", "require", "use", "set!", "..", ".",
    ) + LET_LIKE + FUNCTION_DEFINING + THREADING

    /**
     * Forms that Phel 0.52 rejects in source code (`PHEL012`), and what to write instead.
     * The registry still lists them, because the new spellings expand to them.
     */
    val SUPERSEDED: Map<String, String> = mapOf(
        "php/new" to "(Foo. arg) or (new Foo arg)",
        "php/->" to "(.method obj arg) or (.-field obj)",
        "php/::" to "(Foo/method arg) or Foo/CONST",
        "set-var" to "(alter-var-root #'v f), or (set! v x) for the current binding frame",
    )
}
