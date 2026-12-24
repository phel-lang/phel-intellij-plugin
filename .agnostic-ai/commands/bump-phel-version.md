---
description: Use to bump the plugin for a new Phel upstream release (registry, version, build check).
argument-hint: "<new-version>"
---

Usage: `/bump-phel-version <new-version>` (for example `0.3.7`).

1. Confirm the version is newer than the `version` property in `build.gradle.kts`.
2. Run `./gradlew updatePhelRegistry` (fetches `https://phel-lang.org/api.json`, regenerates `src/main/resources/registry/phel.tsv`). Add each new namespace to the expected list in `PhelStandardLibraryNamespacesTest`.
3. Check `git status`: only `phel.tsv` may have changed.
4. Set the new version in `build.gradle.kts`.
5. If `CHANGELOG.md` exists, add an entry under `## Unreleased` or a new version section.
6. Run `./gradlew compileKotlin test`, then `./gradlew buildPlugin`.
7. Summarize: version, registry diff size, new namespaces, build status.

Stop at the first failing step.
