package org.phellang.registry

// region GENERATED IMPORTS — updatePhelRegistry; do not edit by hand
import org.phellang.registry.data.registerAiFunctions
import org.phellang.registry.data.registerAsyncFunctions
import org.phellang.registry.data.registerBase64Functions
import org.phellang.registry.data.registerBenchFunctions
import org.phellang.registry.data.registerCliFunctions
import org.phellang.registry.data.registerCoreFunctions
import org.phellang.registry.data.registerEdnFunctions
import org.phellang.registry.data.registerHtmlFunctions
import org.phellang.registry.data.registerHttpClientFunctions
import org.phellang.registry.data.registerHttpFunctions
import org.phellang.registry.data.registerJsonFunctions
import org.phellang.registry.data.registerMatchFunctions
import org.phellang.registry.data.registerMockFunctions
import org.phellang.registry.data.registerPhpInteropFunctions
import org.phellang.registry.data.registerPprintFunctions
import org.phellang.registry.data.registerReaderFunctions
import org.phellang.registry.data.registerReflectFunctions
import org.phellang.registry.data.registerReplFunctions
import org.phellang.registry.data.registerRouterFunctions
import org.phellang.registry.data.registerStringFunctions
import org.phellang.registry.data.registerTraceFunctions
import org.phellang.registry.data.registerTransitFunctions
import org.phellang.registry.data.registerWalkFunctions
import org.phellang.registry.data.registerWatchFunctions
import org.phellang.registry.data.schema.registerSchemaCoercerFunctions
import org.phellang.registry.data.schema.registerSchemaExplainerFunctions
import org.phellang.registry.data.schema.registerSchemaFunctions
import org.phellang.registry.data.schema.registerSchemaGeneratorFunctions
import org.phellang.registry.data.schema.registerSchemaInstrumentFunctions
import org.phellang.registry.data.schema.registerSchemaRegistryFunctions
import org.phellang.registry.data.schema.registerSchemaValidatorFunctions
import org.phellang.registry.data.test.registerTestFunctions
import org.phellang.registry.data.test.registerTestGenFunctions
import org.phellang.registry.data.test.registerTestRoseFunctions
import org.phellang.registry.data.test.registerTestSelectorFunctions
import org.phellang.registry.data.test.registerTestShrinkFunctions
// endregion GENERATED IMPORTS — updatePhelRegistry

// Outside the GENERATED region, which updatePhelRegistry rewrites.
import org.jetbrains.annotations.TestOnly

/** The functions of Phel's standard library, generated from `api.json`, and those of PHP. */
object PhelFunctionRegistry {
    private val functions = mutableMapOf<Namespace, List<PhelFunction>>()

    private val flattenedFunctions: List<PhelFunction> by lazy { functions.values.flatten() }

    private val unqualifiedNames: Set<String> by lazy {
        flattenedFunctions.mapTo(HashSet()) { it.name.substringAfter("/") }
    }

    init {
        // region GENERATED INIT — updatePhelRegistry; do not edit by hand
        functions[Namespace.AI] = registerAiFunctions()
        functions[Namespace.ASYNC] = registerAsyncFunctions()
        functions[Namespace.BASE64] = registerBase64Functions()
        functions[Namespace.BENCH] = registerBenchFunctions()
        functions[Namespace.CLI] = registerCliFunctions()
        functions[Namespace.CORE] = registerCoreFunctions()
        functions[Namespace.EDN] = registerEdnFunctions()
        functions[Namespace.HTML] = registerHtmlFunctions()
        functions[Namespace.HTTP] = registerHttpFunctions()
        functions[Namespace.HTTP_CLIENT] = registerHttpClientFunctions()
        functions[Namespace.JSON] = registerJsonFunctions()
        functions[Namespace.MATCH] = registerMatchFunctions()
        functions[Namespace.MOCK] = registerMockFunctions()
        functions[Namespace.PHP_INTEROP] = registerPhpInteropFunctions()
        functions[Namespace.PPRINT] = registerPprintFunctions()
        functions[Namespace.READER] = registerReaderFunctions()
        functions[Namespace.REFLECT] = registerReflectFunctions()
        functions[Namespace.REPL] = registerReplFunctions()
        functions[Namespace.ROUTER] = registerRouterFunctions()
        functions[Namespace.SCHEMA] = registerSchemaFunctions()
        functions[Namespace.SCHEMA_COERCER] = registerSchemaCoercerFunctions()
        functions[Namespace.SCHEMA_EXPLAINER] = registerSchemaExplainerFunctions()
        functions[Namespace.SCHEMA_GENERATOR] = registerSchemaGeneratorFunctions()
        functions[Namespace.SCHEMA_INSTRUMENT] = registerSchemaInstrumentFunctions()
        functions[Namespace.SCHEMA_REGISTRY] = registerSchemaRegistryFunctions()
        functions[Namespace.SCHEMA_VALIDATOR] = registerSchemaValidatorFunctions()
        functions[Namespace.STRING] = registerStringFunctions()
        functions[Namespace.TEST] = registerTestFunctions()
        functions[Namespace.TEST_GEN] = registerTestGenFunctions()
        functions[Namespace.TEST_ROSE] = registerTestRoseFunctions()
        functions[Namespace.TEST_SELECTOR] = registerTestSelectorFunctions()
        functions[Namespace.TEST_SHRINK] = registerTestShrinkFunctions()
        functions[Namespace.TRACE] = registerTraceFunctions()
        functions[Namespace.TRANSIT] = registerTransitFunctions()
        functions[Namespace.WALK] = registerWalkFunctions()
        functions[Namespace.WATCH] = registerWatchFunctions()
        // endregion GENERATED INIT — updatePhelRegistry

        // Written by hand, so outside the GENERATED region. The superglobals are variables, not functions.
        functions[Namespace.PHP_NATIVE] = phpNativeFunctions() + phpSuperglobals()
    }

    fun getFunctions(namespace: Namespace): List<PhelFunction> {
        return functions[namespace] ?: emptyList()
    }

    private val functionsByRegistryNamespace: Map<String, List<PhelFunction>> by lazy {
        flattenedFunctions.groupBy { it.namespace }
    }

    /** [registryNamespace] is a name of `api.json`: `string`, `schema.coercer`. */
    fun getFunctionsIn(registryNamespace: String): List<PhelFunction> {
        return functionsByRegistryNamespace[registryNamespace].orEmpty()
    }

    // Highlighting asks for every symbol against several priorities.
    private val functionNamesByPriority: Map<PhelCompletionPriority, Set<String>> by lazy {
        flattenedFunctions
            .groupBy { it.completion.priority }
            .mapValues { (_, fns) -> fns.mapTo(HashSet()) { it.name } }
    }

    fun hasFunctionWithName(priority: PhelCompletionPriority, name: String): Boolean {
        return functionNamesByPriority[priority]?.contains(name) == true
    }

    // Of two functions with the same name, the first one wins.
    private val functionsByName: Map<String, PhelFunction> by lazy {
        val map = HashMap<String, PhelFunction>()
        for (fn in flattenedFunctions) {
            map.putIfAbsent(fn.name, fn)
        }
        map
    }

    fun getFunction(name: String): PhelFunction? {
        return testFunctionsByName[name] ?: functionsByName[name]
    }

    /** [name] is given without its namespace. */
    fun hasFunctionCalled(name: String): Boolean =
        name in unqualifiedNames || testFunctionsByName.keys.any { it.substringAfter("/") == name }

    // Test-only: api.json carries almost no deprecations, so tests install their own. Only [getFunction] and
    // [hasFunctionCalled] read them; completion does not.

    private var testFunctionsByName: Map<String, PhelFunction> = emptyMap()

    /** Pair with [clearTestFunctions]: the registry is shared by all tests. */
    @TestOnly
    fun installTestFunctions(overlay: List<PhelFunction>) {
        testFunctionsByName = overlay.associateBy { it.name }
    }

    @TestOnly
    fun clearTestFunctions() {
        testFunctionsByName = emptyMap()
    }
}
