package org.phellang.unit.architecture

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Compiler-adjacent enforcement of the module boundaries this codebase relies on.
 *
 * Kotlin's `internal` is whole-Gradle-module (the entire plugin), so it cannot stop one package from
 * importing another's internals — these rules can. Each locks in an invariant that holds today and
 * fails the build the moment a new import crosses a line, with the offending `file:line` named.
 *
 * A plain source scan rather than a library (Konsist/ArchUnit): it needs no dependency on the
 * plugin's test classpath, and it mirrors how the repo's cycle-detector already reasons about imports.
 */
class ArchitectureBoundaryTest {

    /** The generated function data under `registry/data` is reached only through the registry's API. */
    @Test
    fun `registry data is not imported outside the registry package`() {
        val offenders = mainSources()
            .filterNot { it.packageName.startsWith("$ROOT.registry") }
            .flatMap { src -> src.importsMatching("$ROOT.registry.data").map { src to it } }

        assertNoOffenders(
            offenders,
            "The generated registry data is private to `registry`. Reach it through PhelFunctionRegistry " +
                    "/ PhelArityResolver, not by importing `registry.data.*`.",
        )
    }

    /**
     * `registry` is the bottom of the graph: a catalogue generated from `api.json` plus the model
     * types describing it. It may use the platform and nothing else under `org.phellang`.
     *
     * Stronger than "no feature package" on purpose. `registry` used to import `language.psi` for
     * the project symbol index, which closed a `language -> registry -> language` loop once
     * `PhelSymbolAnalyzer` moved into `language`. Anything needing PSI belongs in `indexing`, which
     * sits above both; only a rule at this strength keeps that from being undone one import at a
     * time.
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
     * A feature package reaches another only through its root — the module rule: entry points at a
     * module's root, internals in subfolders. `editor` importing `syntax.PhelSyntaxHighlighter` is
     * fine (the ColorSettingsPage API demands it); importing `syntax.attributes.*` would not be.
     *
     * Shared vocabulary belongs in a leaf (`core`, `registry`, `language`), not in another feature's
     * subfolder — that is how the highlighting attribute keys came to live in `core.highlighting`.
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

    /** `tools` is the build-time generator; runtime plugin code must not depend on it. */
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

    /** The generator must not reach into runtime feature packages. */
    @Test
    fun `the tools generator does not import feature packages`() {
        val offenders = mainSources()
            .filter { it.packageName.startsWith("$ROOT.tools") }
            .flatMap { src -> src.importsMatchingAny(FEATURE_PACKAGES).map { src to it } }

        assertNoOffenders(offenders, "The build-time generator must not depend on runtime feature code.")
    }

    /**
     * `core` and `language` are both leaves: the substrate every feature package builds on. Two
     * leaves that import each other are not leaves at all. `core.psi` held the PSI analysis while
     * `language.psi.{impl,navigation,references}` imported it back, so neither package could be read
     * without the other. That analysis now lives in `language.psi.analysis`, beside the PSI it walks,
     * and `core` keeps only what needs no PSI: the highlighting keys and the error handler.
     *
     * The rules above each police one direction. A cycle needs two, so this one checks both.
     */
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

    /** Files in a circle can only be read, and changed, together. */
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

    /**
     * The rules above all read "no file in package X imports Y" — which passes vacuously if package
     * X no longer exists (renamed, moved, emptied). This guards the guards: it fails loudly if the
     * scan stops covering a package a rule polices, so a boundary can never silently stop enforcing.
     */
    @Test
    fun `the scan actually covers the packages these rules police`() {
        val sources = mainSources()

        // A plausible floor: the plugin is well over a hundred hand-written files. Catches a scan
        // that finds the directory but somehow walks almost nothing.
        assertTrue(sources.size >= 100, "expected the scan to find the plugin sources, found only ${sources.size}")

        assertPackagePopulated(sources, "$ROOT.registry", "the registry-leaf and registry-data rules")
        assertPackagePopulated(sources, "$ROOT.registry.data", "the registry-data encapsulation rule")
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

    /**
     * True when [imp] names something below a feature package's root. The segment after the package
     * tells us which: a lowercase one is a subpackage (`syntax.attributes.Foo`), an uppercase one is
     * a class at the root (`syntax.PhelSyntaxHighlighter`, or a member/nested import of it).
     */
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

        private val DEPENDENCIES by lazy { SourceDependencies(File(MAIN_ROOT, "org/phellang")) }

        /** What the platform asks for: a configuration creates its editor, and a service owns its listeners. */
        private val ACCEPTED_FILE_CYCLES = setOf(
            setOf("run/PhelRunConfiguration.kt", "run/settings/PhelRunConfigurationEditor.kt"),
            setOf("run/PhelTestConfiguration.kt", "run/settings/PhelTestConfigurationEditor.kt"),
            setOf(
                "indexing/PhelProjectSymbolIndex.kt",
                "indexing/PhelFileChangeListener.kt",
                "indexing/PhelPsiChangeListener.kt",
            ),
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
