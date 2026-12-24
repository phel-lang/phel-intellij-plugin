package org.phellang.fixtures

import org.phellang.registry.PhelFunctionRegistry

/** The lines of `registry/<file>`, one for each function. The registry itself does not keep the documentation. */
fun registryLines(file: String): List<String> =
    PhelFunctionRegistry::class.java.getResourceAsStream("/registry/$file")!!.bufferedReader().readLines()
        .filterNot { it.startsWith("#") }
