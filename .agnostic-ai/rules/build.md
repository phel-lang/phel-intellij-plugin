---
globs: [ "build.gradle.kts", "settings.gradle.kts", "gradle/**", "gradlew*" ]
description: Build system and Gradle tasks
---

# Build

Do not run `build` while `runIde` is up. `buildPlugin` makes the distributable zip. `testWithPhp` downloads the PHP plugin: when the version of IDEA changes, its version changes too. The verifier runs against IU 2025.3 and the latest release of each version from `sinceBuild` on, previews left out, so a new IDE can turn CI red without a change here. Publish env: `CERTIFICATE_CHAIN`, `PRIVATE_KEY`, `PRIVATE_KEY_PASSWORD`, `PUBLISH_TOKEN`; the platform plugin reads them itself, as it does the change notes from `CHANGELOG.md`, so `build.gradle.kts` sets none.
