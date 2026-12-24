package org.phellang.registry

/** [registryName] is what `api.json` calls the namespace: `string` for `phel.string`. */
enum class Namespace(val registryName: String) {
    // region GENERATED — updatePhelRegistry; do not edit by hand
    AI("ai"),
    ASYNC("async"),
    BASE64("base64"),
    BENCH("bench"),
    CLI("cli"),
    CORE("core"),
    EDN("edn"),
    HTML("html"),
    HTTP("http"),
    HTTP_CLIENT("http-client"),
    JSON("json"),
    MATCH("match"),
    MOCK("mock"),
    PHP_INTEROP("php"),
    PPRINT("pprint"),
    READER("reader"),
    REFLECT("reflect"),
    REPL("repl"),
    ROUTER("router"),
    SCHEMA("schema"),
    SCHEMA_COERCER("schema.coercer"),
    SCHEMA_EXPLAINER("schema.explainer"),
    SCHEMA_GENERATOR("schema.generator"),
    SCHEMA_INSTRUMENT("schema.instrument"),
    SCHEMA_REGISTRY("schema.registry"),
    SCHEMA_VALIDATOR("schema.validator"),
    STRING("string"),
    TEST("test"),
    TEST_GEN("test.gen"),
    TEST_ROSE("test.rose"),
    TEST_SELECTOR("test.selector"),
    TEST_SHRINK("test.shrink"),
    TRACE("trace"),
    TRANSIT("transit"),
    WALK("walk"),
    WATCH("watch"),
    // endregion GENERATED — updatePhelRegistry

    // Hand-wired: native PHP library functions surfaced through the php/ prefix. Kept outside the
    // GENERATED region so updatePhelRegistry preserves it (RegistryWiringGenerator only rewrites
    // between the markers). See registry/PhpNativeFunctions.kt.
    PHP_NATIVE("php"),
}
