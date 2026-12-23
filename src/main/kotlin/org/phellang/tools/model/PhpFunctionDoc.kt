package org.phellang.tools.model

/**
 * One native PHP function, extracted from its php/doc-en DocBook entry.
 *
 * @property name the bare PHP function name (e.g. `str_decrement`)
 * @property summary the plain-text `<refpurpose>`
 * @property signature a Phel-style call form (e.g. `(php/substr string offset [length])`)
 * @property extension the doc-en extension directory the function belongs to (e.g. `strings`)
 * @property deprecation set when PHP deprecated the function
 */
data class PhpFunctionDoc(
    val name: String,
    val summary: String,
    val signature: String,
    val extension: String,
    val deprecation: PhpDeprecation? = null,
)

/**
 * @property since the PHP version that deprecated the function (e.g. `8.6`)
 * @property advice PHP's own words on what to do, which follow "is deprecated since 8.6, "
 */
data class PhpDeprecation(val since: String, val advice: String? = null)
