package org.phellang.registry

enum class Namespace {
    // region GENERATED — updatePhelRegistry; do not edit by hand
    AI,
    ASYNC,
    BASE64,
    BENCH,
    CLI,
    CORE,
    EDN,
    HTML,
    HTTP,
    HTTP_CLIENT,
    JSON,
    MATCH,
    MOCK,
    PHP_INTEROP,
    PPRINT,
    READER,
    REFLECT,
    REPL,
    ROUTER,
    SCHEMA,
    SCHEMA_COERCER,
    SCHEMA_EXPLAINER,
    SCHEMA_GENERATOR,
    SCHEMA_INSTRUMENT,
    SCHEMA_REGISTRY,
    SCHEMA_VALIDATOR,
    STRING,
    TEST,
    TEST_GEN,
    TEST_ROSE,
    TEST_SELECTOR,
    TEST_SHRINK,
    TRACE,
    TRANSIT,
    WALK,
    WATCH,
    // endregion GENERATED — updatePhelRegistry

    // Hand-wired: native PHP library functions surfaced through the php/ prefix. Kept outside the
    // GENERATED region so updatePhelRegistry preserves it (RegistryWiringGenerator only rewrites
    // between the markers). See registry/PhpNativeFunctions.kt.
    PHP_NATIVE,
}
