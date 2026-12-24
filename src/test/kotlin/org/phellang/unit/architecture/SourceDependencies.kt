package org.phellang.unit.architecture

import java.io.File

/**
 * Which hand-written source file depends on which, read from the text of the files under [root].
 *
 * A file depends on what it imports, and on what it names of its own package. A type that is only
 * inferred is written nowhere, so that dependency is not seen. Generated code is left out: the PSI types
 * refer to each other by design, and share the package `language.psi` with the code built on them.
 */
internal class SourceDependencies(root: File) {

    private val files: List<SourceFile> = root.walkTopDown()
        .onEnter { it != File(root, GENERATED) }
        .filter { it.extension == "kt" }
        .map { SourceFile(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }
        .toList()

    /** By full name. A top-level function may have several, one for each file with an overload. */
    private val owners: Map<String, List<SourceFile>> = files
        .flatMap { file -> file.visible.map { "${file.packageName}.$it" to file } }
        .groupBy({ it.first }, { it.second })

    private val dependencies: Map<SourceFile, Set<SourceFile>> = files.associateWith(::dependenciesOf)

    val betweenFiles: Map<String, Set<String>> =
        dependencies.entries.associate { (file, used) -> file.path to used.map { it.path }.toSet() }

    val betweenPackages: Map<String, Set<String>> = files.groupBy { it.packageName }.mapValues { (name, members) ->
        members.flatMap(dependencies::getValue).map { it.packageName }.toSet() - name
    }

    private fun dependenciesOf(file: SourceFile): Set<SourceFile> {
        val imported = file.imports.flatMap { name ->
            if (name.endsWith(".*")) namedBy(file, name.removeSuffix(".*")) else ownersOf(name)
        }

        return (imported + namedBy(file, file.packageName)).toSet() - file
    }

    /** The files of [packageName] with a declaration that [file] names. */
    private fun namedBy(file: SourceFile, packageName: String): List<SourceFile> =
        files.filter { it.packageName == packageName && it.visible.any(file.words::contains) }

    /** The files that declare [name], which may be a member of a type: `a.b.Type.member`. */
    private fun ownersOf(name: String): List<SourceFile> = generateSequence(name) { it.substringBeforeLast('.', "") }
        .takeWhile { it.isNotEmpty() }
        .firstNotNullOfOrNull(owners::get)
        .orEmpty()

    private class SourceFile(val path: String, text: String) {
        private val lines = NOT_CODE.replace(text, " ").lines()
        private val body = lines.filterNot { it.startsWith(PACKAGE) || it.startsWith(IMPORT) }.joinToString("\n")

        val packageName: String = lines.first { it.startsWith(PACKAGE) }.removePrefix(PACKAGE).trim()
        val imports: List<String> = lines.filter { it.startsWith(IMPORT) }
            .map { it.removePrefix(IMPORT).substringBefore(" as ").trim() }
        val words: Set<String> = WORD.findAll(body).map { it.value }.toSet()

        /** The top-level declarations that other files can name. Nothing names a `main`. */
        val visible: Set<String> = (TYPE.findAll(body) + MEMBER.findAll(body))
            .filterNot { "private " in it.groupValues[1] }
            .map { it.groupValues[2] }
            .toSet() - "main"
    }

    private companion object {
        const val GENERATED = "registry/data"
        const val PACKAGE = "package "
        const val IMPORT = "import "

        // No `(a|b)*` in here: the JVM recurses once per match of it, and a long string overflows the stack.
        const val STRING = "\"\"\"[\\s\\S]*?\"\"\"|\"[^\"\\\\\n]*(?:\\\\.[^\"\\\\\n]*)*\""
        const val CHARACTER = "'(?:\\\\.[^'\n]*|[^'\\\\\n])'"
        const val COMMENT = "/\\*[\\s\\S]*?\\*/|//[^\n]*"
        val NOT_CODE = Regex("$STRING|$CHARACTER|$COMMENT")

        val WORD = Regex("\\w+")
        val TYPE = Regex("^((?:@?\\w+ )*)(?:class|object|interface|typealias) (\\w+)", RegexOption.MULTILINE)
        val MEMBER = Regex("^((?:\\w+ )*)(?:fun|val|var) (?:<[^>]*> )?(?:[\\w<>?]+\\.)?(\\w+)", RegexOption.MULTILINE)
    }
}

/** The groups in [graph] whose members all reach each other. */
internal fun cyclesIn(graph: Map<String, Set<String>>): Set<Set<String>> {
    val reached = graph.keys.associateWith { reachableFrom(it, graph) }

    return reached.filter { (name, others) -> name in others }
        .map { (name, others) -> others.filter { name in reached.getValue(it) }.toSet() }
        .toSet()
}

private fun reachableFrom(start: String, graph: Map<String, Set<String>>): Set<String> {
    val seen = mutableSetOf<String>()
    val open = ArrayDeque(graph.getValue(start))
    while (open.isNotEmpty()) {
        val next = open.removeFirst()
        if (seen.add(next)) open += graph.getValue(next)
    }

    return seen
}
