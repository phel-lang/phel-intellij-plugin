---
globs: [ "src/main/kotlin/org/phellang/completion/**", "src/main/kotlin/org/phellang/registry/**", "src/main/kotlin/org/phellang/tools/**" ]
description: Function registry and completion
---

# Registry and completion

The registry (the functions of Phel's standard library and of PHP) lives in `org.phellang.registry`, a leaf package: platform imports only, no other `org.phellang` package (see `plugin-architecture.md`). Many packages consume it, so it is not under `completion/`.

- Data: `src/main/resources/registry/phel.tsv` (from api.json) and `php.tsv` (from php/doc-en), one function per line. `PhelRegistryLine.kt` writes and reads a line; it is compiled into the generator and into the plugin.
- `PhelFunctionRegistry.kt` keeps in memory what completion, highlighting and the inspections ask for. The texts of hover stay in the files: `docOf` reads the one it needs. Model `PhelFunction.kt`; the index of the project's own definitions is in `indexing/`.
- Completion offers every function of both files, so a namespace that is new in api.json shows up automatically.

## Updating

`./gradlew updatePhelRegistry` fetches api.json and writes `phel.tsv`; `./gradlew updatePhpRegistry` writes `php.tsv`. Never edit these files by hand: change `tools/` and run the task again. The rank of a function in completion comes from `tools/model/PriorityRules.kt`.

A new namespace needs one change: add it to the expected list in `PhelStandardLibraryNamespacesTest`.

`api.json` lists runtime definitions only, so it leaves out interfaces (`definterface`). Add a public one to `tools/generator/ApiOmissions.kt` and drop it once `api.json` lists it: `updatePhelRegistry` prints a warning then.

Completion order: parens `()`, templates (def/defn/let, with placeholders), ns-qualified (`string/split`), locals (let/params/loop), PHP interop.
