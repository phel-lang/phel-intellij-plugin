package org.phellang.registry.data

import org.phellang.registry.CompletionInfo
import org.phellang.registry.DocumentationInfo
import org.phellang.registry.DocumentationLinks
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelFunction

import org.phellang.registry.PhelCompletionPriority

internal fun registerPhpInteropFunctions(): List<PhelFunction> = listOf(
    PhelFunction(
        namespace = "php",
        name = "php/->",
        signature = "(php/-> object call*)\n(php/:: class call*)",
        completion = CompletionInfo(
            tailText = "Deprecated",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Deprecated. Reaches an instance member; write <code>(.method obj arg)</code> or <code>(.-field obj)</code> instead.
""",
            example = "(.format date \"Y-m-d\")",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#php-set-object-properties",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/::",
        signature = "(php/:: class (method-name expr*))\n(php/:: class call*)",
        completion = CompletionInfo(
            tailText = "Deprecated",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Deprecated. Reaches a static member; write <code>(Foo/method arg)</code> or <code>Foo/CONST</code> instead.
""",
            example = "(DateTime/createFromFormat \"Y-m-d\" \"2024-01-01\")",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#php-static-method-and-property-call",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/aget",
        signature = "(php/aget arr index)",
        completion = CompletionInfo(
            tailText = "Equivalent to PHP's arr[index] ?? null",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Equivalent to PHP's <code>arr[index] ?? null</code>.
""",
            example = "(php/aget (php/array \"a\" \"b\" \"c\") 1) ; =&gt; \"b\"",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#read-and-write-a-php-array-in-place",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/aget-in",
        signature = "(php/aget-in arr ks)",
        completion = CompletionInfo(
            tailText = "Equivalent to PHP's arr[k1][k2][k...] ?? null",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Equivalent to PHP's <code>arr[k1][k2][k...] ?? null</code>.
""",
            example = "(php/aget-in nested-arr [\"users\" 0 \"name\"])",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#read-and-write-a-php-array-in-place",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/apush",
        signature = "(php/apush arr value)",
        completion = CompletionInfo(
            tailText = "Equivalent to PHP's arr[] = value",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = "Equivalent to PHP's arr[] = value.",
            example = "(php/apush arr \"new-item\")",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#read-and-write-a-php-array-in-place",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/apush-in",
        signature = "(php/apush-in arr ks value)",
        completion = CompletionInfo(
            tailText = "Equivalent to PHP's arr[k1][k2][k...][] = value",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Equivalent to PHP's <code>arr[k1][k2][k...][] = value</code>.
""",
            example = "(php/apush-in arr [\"users\"] {:name \"Bob\"})",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#read-and-write-a-php-array-in-place",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/aset",
        signature = "(php/aset arr index value)",
        completion = CompletionInfo(
            tailText = "Equivalent to PHP's arr[index] = value",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Equivalent to PHP's <code>arr[index] = value</code>.
""",
            example = "(php/aset arr 0 \"new-value\")",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#read-and-write-a-php-array-in-place",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/aset-in",
        signature = "(php/aset-in arr ks value)",
        completion = CompletionInfo(
            tailText = "Equivalent to PHP's arr[k1][k2][k...] = value",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Equivalent to PHP's <code>arr[k1][k2][k...] = value</code>.
""",
            example = "(php/aset-in arr [\"users\" 0 \"name\"] \"Alice\")",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#read-and-write-a-php-array-in-place",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/aunset",
        signature = "(php/aunset arr index)",
        completion = CompletionInfo(
            tailText = "Equivalent to PHP's unset(arr[index])",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Equivalent to PHP's <code>unset(arr[index])</code>.
""",
            example = "(php/aunset arr \"key-to-remove\")",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#read-and-write-a-php-array-in-place",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/aunset-in",
        signature = "(php/aunset-in arr ks)",
        completion = CompletionInfo(
            tailText = "Equivalent to PHP's unset(arr[k1][k2][k...])",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Equivalent to PHP's <code>unset(arr[k1][k2][k...])</code>.
""",
            example = "(php/aunset-in arr [\"users\" 0])",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#read-and-write-a-php-array-in-place",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/callable",
        signature = "(php/callable \\function)\n(php/callable Class method)\n(php/callable object method)",
        completion = CompletionInfo(
            tailText = "Builds a native PHP first-class callable from a function or method, without an fn wrapper",
            priority = PhelCompletionPriority.PHP_INTEROP,
        ),
        documentation = DocumentationInfo(
            summary = """
Builds a native PHP first-class callable from a function or method, without an fn wrapper.
""",
            example = "(map (php/callable \\strtoupper) [\"a\" \"b\"])",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#php-first-class-callable",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/new",
        signature = "(php/new expr args*)",
        completion = CompletionInfo(
            tailText = "Deprecated",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Deprecated. Creates a PHP object; write <code>(new Foo arg)</code> instead.
""",
            example = "(new DateTime \"2024-01-01\")",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#php-class-instantiation",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/oset",
        signature = "(php/oset (.-property object) value)\n(php/oset (php/:: class property) value)",
        completion = CompletionInfo(
            tailText = "Sets a class/object property",
            priority = PhelCompletionPriority.SPECIAL_FORMS,
        ),
        documentation = DocumentationInfo(
            summary = """
Sets a class/object property. <code>set!</code> is the top-level name for the same thing.
""",
            example = "(php/oset (.-name obj) \"Alice\")",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#php-set-object-properties",
            ),
        ),
    ),
    PhelFunction(
        namespace = "php",
        name = "php/ref",
        signature = "(php/ref local)",
        completion = CompletionInfo(
            tailText = "Passes a local variable by reference into a PHP interop call",
            priority = PhelCompletionPriority.PHP_INTEROP,
        ),
        documentation = DocumentationInfo(
            summary = "Passes a local variable by reference into a PHP interop call.",
            example = "(.bindColumn stmt 1 (php/ref out))",
            links = DocumentationLinks(
                github = "",
                docs = "/documentation/language/php-interop/#by-reference-arguments",
            ),
        ),
    )
)
