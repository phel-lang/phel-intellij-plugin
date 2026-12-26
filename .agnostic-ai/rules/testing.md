---
globs: [ "src/test/**" ]
description: Testing conventions
---

# Testing

- Unit tests: `src/test/kotlin/org/phellang/unit/` (JUnit 5 + Mockito).
- Integration tests: `.../integration/` (IntelliJ `BasePlatformTestCase`, light fixtures).
- Tests that need the PHP plugin: `.../integration/php/`. The plugin is optional, so all others run without it.
- Run `./gradlew test` and `./gradlew testWithPhp` (`check` runs both); manual check with `./gradlew runIde`.
- Verify Phel features against https://phel-lang.org/.
