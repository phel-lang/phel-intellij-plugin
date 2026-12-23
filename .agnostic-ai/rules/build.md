---
globs: [ "build.gradle.kts", "settings.gradle.kts", "gradle/**", "gradlew*" ]
description: Build system and Gradle tasks
---

# Build

Do not run `build` while `runIde` is up. `buildPlugin` makes the distributable zip. The verifier runs against IU 2025.3, 2025.3.6.4, 2026.2.7 and 2026.3.2. Publish env: `CERTIFICATE_CHAIN`, `PRIVATE_KEY`, `PRIVATE_KEY_PASSWORD`, `PUBLISH_TOKEN`; the platform plugin reads them itself, as it does the change notes from `CHANGELOG.md`, so `build.gradle.kts` sets none.
