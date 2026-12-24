package org.phellang.tools.model

/** The DocBook source of one php/doc-en page, and the extension directory it lies in (e.g. `strings`). */
data class PhpDocPage(val extension: String, val xml: String)

/**
 * One native PHP function, extracted from its php/doc-en DocBook entry.
 *
 * @property name the bare PHP function name (e.g. `str_decrement`)
 * @property summary the plain-text `<refpurpose>`
 * @property signature a Phel-style call form (e.g. `(php/substr string offset [length])`)
 * @property extension the doc-en extension directory the function belongs to (e.g. `strings`)
 * @property deprecation set when PHP deprecated the function
 * @property page the php.net page that documents the function, when it is a method's (e.g. `datetime.add`)
 */
data class PhpFunctionDoc(
    val name: String,
    val summary: String,
    val signature: String,
    val extension: String,
    val deprecation: PhpDeprecation? = null,
    val page: String? = null,
)

/**
 * @property since the PHP version that deprecated the function (e.g. `8.6`)
 * @property advice PHP's own words on what to do, which follow "is deprecated since 8.6, "
 * @property replacement the function to call instead with the same arguments (e.g. `is_int`)
 */
data class PhpDeprecation(val since: String, val advice: String? = null, val replacement: String? = null)
