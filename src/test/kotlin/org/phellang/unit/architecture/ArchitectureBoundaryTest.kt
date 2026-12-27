package org.phellang.unit.architecture

import junit.framework.TestCase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.lang.reflect.Modifier

/** Kotlin's `internal` spans the whole plugin, so only these source scans keep the packages apart. */
class ArchitectureBoundaryTest {

    /**
     * `registry` is the bottom of the graph: it may use the platform and nothing else of this plugin.
     * Code that needs PSI belongs in `indexing`.
     */
    @Test
    fun `registry imports nothing outside itself`() {
        val offenders = mainSources()
            .filter { it.packageName.startsWith("$ROOT.registry") }
            .flatMap { src ->
                src.importsMatching(ROOT)
                    .filterNot { it.fqName.startsWith("$ROOT.registry.") }
                    .map { src to it }
            }

        assertNoOffenders(
            offenders,
            "`registry` must import nothing under `org.phellang` but itself — it is the leaf every " +
                    "other package stands on. If it needs PSI, the code belongs in `indexing` " +
                    "(project symbol index, arity resolution) or in the feature that asked for it.",
        )
    }

    /**
     * A feature package may import another's root, not its subpackages. Shared types belong in a leaf
     * (`core`, `registry`, `language`).
     */
    @Test
    fun `no feature package imports another feature's internals`() {
        val offenders = mainSources()
            .flatMap { src ->
                val own = FEATURE_PACKAGES.firstOrNull { src.packageName.startsWith("$it.") || src.packageName == it }
                    ?: return@flatMap emptyList()
                src.importsMatchingAny(FEATURE_PACKAGES - own)
                    .filter { reachesPastRoot(it) }
                    .map { src to it }
            }

        assertNoOffenders(
            offenders,
            "A feature package may only reach another through a class at its root. Importing past the " +
                    "root binds you to another module's internals — move the shared type into a leaf " +
                    "(`core`/`registry`/`language`) instead, or expose it at the owning module's root.",
        )
    }

    @Test
    fun `runtime code does not import the build-time tools package`() {
        val offenders = mainSources()
            .filterNot { it.packageName.startsWith("$ROOT.tools") }
            .flatMap { src -> src.importsMatching("$ROOT.tools").map { src to it } }

        assertNoOffenders(
            offenders,
            "`tools` runs at build time (updatePhelRegistry). Runtime code importing it would drag the " +
                    "generator into the shipped plugin.",
        )
    }

    @Test
    fun `the tools generator does not import feature packages`() {
        val offenders = mainSources()
            .filter { it.packageName.startsWith("$ROOT.tools") }
            .flatMap { src -> src.importsMatchingAny(FEATURE_PACKAGES).map { src to it } }

        assertNoOffenders(offenders, "The build-time generator must not depend on runtime feature code.")
    }

    /** The one-way rules above do not stop two leaves from importing each other. */
    @Test
    fun `core and language do not import each other`() {
        val sources = mainSources()
        val offenders = sources.filter { it.packageName.startsWith("$ROOT.core") }
            .flatMap { src -> src.importsMatching("$ROOT.language").map { src to it } } +
                sources.filter { it.packageName.startsWith("$ROOT.language") }
                    .flatMap { src -> src.importsMatching("$ROOT.core").map { src to it } }

        assertNoOffenders(
            offenders,
            "`core` and `language` may not import each other: that is a cycle between the two leaves " +
                    "every feature package stands on. PSI analysis belongs in `language.psi.analysis`, " +
                    "beside the PSI it walks; `core` is for what needs no PSI at all.",
        )
    }

    /** Behind such a catch a broken feature looks like one that has nothing to offer, and the IDE reports no error. */
    @Test
    fun `only the bridge to the PHP plugin catches every error`() {
        val broad = Regex("""catch *\(\w+ *: *([\w.]+\.)?(Throwable|Exception|RuntimeException|Error) *\)|runCatching""")
        val files = MAIN_ROOT.walkTopDown().filter { it.extension == "kt" && broad.containsMatchIn(it.readText()) }

        assertEquals(listOf("PhpIndexBridge.kt"), files.map { it.name }.toList())
    }

    /** Plain values go in and a result comes out, so every combination of a rule is cheap to test. */
    @Test
    fun `unit tests need no PSI and no IDE`() {
        val psi = File("src/main/gen/org/phellang/language/psi").list()!!.map { it.removeSuffix(".java") } - "PhelTypes"
        val needsAnIde = Regex(
            """\bcom\.intellij\.(testFramework|mock|lang|openapi\.(application|project|vfs)|""" +
                    """psi\.(?!TokenType\b|tree\.))|$ROOT\.integration\.|""" +
                    """$ROOT\.language\.psi\.(\*|files\.|impl\.|(${psi.joinToString("|")})\b)""",
        )

        assertOnlyIn(
            setOf("unit/language/psi/references/PhpIndexBridgeCallTest.kt"), // a plain object stands for a PHP element
            linesOfTests("unit", needsAnIde),
            "A test that needs a parsed file or the IDE belongs in `integration/`. Or move the rule out of the PSI code.",
        )
    }

    /** With an object of its own, a test stays green when the feature is missing in `plugin.xml`. */
    @Test
    fun `tests do not build the classes that the plugin registers`() {
        val registered = File("src/main/resources/META-INF").walk().filter { it.extension == "xml" }
            .flatMap { Regex(""""$ROOT\.[\w.]*?(\w+)"""").findAll(it.readText()) }.map { it.groupValues[1] }.toSet()
        assertTrue(registered.size > 50, "found only ${registered.size} classes in the descriptors of the plugin")

        assertOnlyIn(
            setOf(
                "unit/refactoring/PhelNamesValidatorTest.kt", // a rule on plain text
                "integration/registry/PhelFileIndexTest.kt", // writes values in the format of an index and reads them back
                "integration/annotator/PhelChangeLocalityDetectorTest.kt", // the visitor of an inspection that only counts
            ),
            linesOfTests("", Regex("""\b(${registered.joinToString("|")})\(""")),
            "Use the feature the way the IDE does: perform its action, or ask the platform for what is registered.",
        )
    }

    /**
     * JUnit 3 skips a method without a word when its name does not start with `test`, or when it takes or returns a
     * value, as in `fun testX() = open("a")`.
     */
    @Test
    fun `every public method of an integration test runs`() {
        val thisClass = File(javaClass.getResource("${javaClass.simpleName}.class")!!.toURI())
        val classes = generateSequence(thisClass) { it.parentFile }.first { it.name == "phellang" }
        val methods = File(classes, "integration").walk().filter { it.extension == "class" }
            .map { "$ROOT." + it.toRelativeString(classes).removeSuffix(".class").replace(File.separatorChar, '.') }
            .map { Class.forName(it, false, javaClass.classLoader) }
            .filter { TestCase::class.java.isAssignableFrom(it) }
            .flatMap { it.declaredMethods.asSequence() }
            .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
            .toList()
        assertTrue(methods.size > 1000, "found only ${methods.size} methods of integration tests")

        val skipped = methods.filterNot { it.name.startsWith("test") && it.returnType == Void.TYPE && it.parameterCount == 0 }
        assertEquals(
            emptyList<String>(),
            skipped.map { "${it.declaringClass.simpleName}.${it.name}" },
            "Start the name with `test`, take and return nothing, or make the method private.",
        )
    }

    @Test
    fun `source files do not depend on each other in a circle`() {
        assertOnlyCycles(ACCEPTED_FILE_CYCLES, DEPENDENCIES.betweenFiles)
    }

    @Test
    fun `packages do not depend on each other in a circle`() {
        assertOnlyCycles(ACCEPTED_PACKAGE_CYCLES, DEPENDENCIES.betweenPackages)
    }

    @Test
    fun `a circle is found through a third file, without the files that only lead to it`() {
        val graph = mapOf("a" to setOf("b"), "b" to setOf("c"), "c" to setOf("a", "leaf"), "user" to setOf("a"), "leaf" to emptySet())

        assertEquals(setOf(setOf("a", "b", "c")), cyclesIn(graph))
    }

    private fun assertOnlyCycles(accepted: Set<Set<String>>, graph: Map<String, Set<String>>) {
        val found = cyclesIn(graph)
        val unexpected = (found - accepted).joinToString("\n\n") { cycle ->
            cycle.sorted().joinToString("\n") { "  $it -> ${graph.getValue(it).intersect(cycle).sorted().joinToString()}" }
        }

        assertTrue(unexpected.isEmpty(), "These depend on each other in a circle. Move what they share into one below them.\n\n$unexpected")
        assertEquals(accepted, found, "An accepted circle is gone. Take it off the list, unless the scan stopped reading the sources.")
    }

    /** The "no file in X imports Y" rules pass vacuously once X is renamed or emptied. */
    @Test
    fun `the scan actually covers the packages these rules police`() {
        val sources = mainSources()

        // Catches a scan that finds the directory but walks almost nothing.
        assertTrue(sources.size >= 100, "expected the scan to find the plugin sources, found only ${sources.size}")

        assertPackagePopulated(sources, "$ROOT.registry", "the registry-leaf rule")
        assertPackagePopulated(sources, "$ROOT.indexing", "the registry-leaf rule, which sends PSI-aware code here")
        assertPackagePopulated(sources, "$ROOT.tools", "the build-time-tools rules")
        assertPackagePopulated(sources, "$ROOT.core", "the core-and-language leaf rule")
        assertPackagePopulated(sources, "$ROOT.language", "the core-and-language leaf rule")
        for (feature in FEATURE_PACKAGES) {
            assertPackagePopulated(sources, feature, "the feature-import rules")
        }
    }

    private fun assertPackagePopulated(sources: List<KtSource>, pkg: String, guardedRules: String) {
        val count = sources.count { it.packageName == pkg || it.packageName.startsWith("$pkg.") }
        assertTrue(
            count > 0,
            "No sources found in `$pkg`. If it was renamed or moved, $guardedRules now enforce " +
                    "nothing — update this test to point at the new location.",
        )
    }

    /** After the package, a lowercase segment is a subpackage and an uppercase one a class at the root. */
    private fun reachesPastRoot(imp: Import): Boolean {
        val feature = FEATURE_PACKAGES.firstOrNull { imp.fqName.startsWith("$it.") } ?: return false
        val next = imp.fqName.removePrefix("$feature.").substringBefore('.')
        return next.firstOrNull()?.isLowerCase() == true
    }

    private fun assertNoOffenders(offenders: List<Pair<KtSource, Import>>, rule: String) {
        if (offenders.isEmpty()) return
        val detail = offenders.joinToString("\n") { (src, imp) -> "  ${src.relativePath}:${imp.line}  ${imp.fqName}" }
        assertTrue(false, "$rule\n\nOffending imports:\n$detail")
    }

    /** The lines that match, by file. */
    private fun linesOfTests(folder: String, line: Regex): Map<String, List<String>> =
        File(TEST_ROOT, folder).walk().filter { it.extension == "kt" }
            .associate { it.relativeTo(TEST_ROOT).invariantSeparatorsPath to it.readLines().filter(line::containsMatchIn) }
            .filterValues { it.isNotEmpty() }

    private fun assertOnlyIn(accepted: Set<String>, offenders: Map<String, List<String>>, rule: String) {
        val unexpected = (offenders - accepted).entries.joinToString("\n") { (file, lines) -> "  $file\n" + lines.joinToString("\n") }

        assertTrue(unexpected.isEmpty(), "$rule\n\n$unexpected")
        assertEquals(accepted, offenders.keys, "An exception is not needed any more. Take it off the list.")
    }

    private data class Import(val fqName: String, val line: Int)

    private class KtSource(val relativePath: String, val packageName: String, private val imports: List<Import>) {
        fun importsMatching(prefix: String): List<Import> =
            imports.filter { it.fqName == prefix || it.fqName.startsWith("$prefix.") }

        fun importsMatchingAny(prefixes: List<String>): List<Import> =
            imports.filter { imp -> prefixes.any { imp.fqName == it || imp.fqName.startsWith("$it.") } }
    }

    companion object {
        private const val ROOT = "org.phellang"

        private val FEATURE_PACKAGES = listOf(
            "annotator", "completion", "editor", "inspection",
            "documentation", "actions", "inlay", "navigation", "parameterinfo", "refactoring", "run", "syntax",
        ).map { "$ROOT.$it" }

        private val MAIN_ROOT = File("src/main/kotlin")
        private val TEST_ROOT = File("src/test/kotlin/org/phellang")

        private val DEPENDENCIES by lazy { SourceDependencies(File(MAIN_ROOT, "org/phellang")) }

        /** What the platform asks for: a configuration creates its editor. */
        private val ACCEPTED_FILE_CYCLES = setOf(
            setOf("run/PhelRunConfiguration.kt", "run/settings/PhelRunConfigurationEditor.kt"),
            setOf("run/PhelTestConfiguration.kt", "run/settings/PhelTestConfigurationEditor.kt"),
        )

        private val ACCEPTED_PACKAGE_CYCLES = setOf(setOf("$ROOT.run", "$ROOT.run.settings"))

        private fun mainSources(): List<KtSource> {
            assertTrue(MAIN_ROOT.isDirectory, "expected to run from the project root; ${MAIN_ROOT.absolutePath} not found")
            return MAIN_ROOT.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .map { parse(it) }
                .toList()
        }

        private fun parse(file: File): KtSource {
            var packageName = ""
            val imports = mutableListOf<Import>()
            file.readLines().forEachIndexed { i, raw ->
                val line = raw.trim()
                when {
                    line.startsWith("package ") -> packageName = line.removePrefix("package ").trim()
                    line.startsWith("import ") -> {
                        val fq = line.removePrefix("import ").substringBefore(" as ").trim()
                        imports += Import(fq, i + 1)
                    }
                }
            }
            return KtSource(file.path, packageName, imports)
        }
    }
}
