---
description: Use to fetch the latest Phel API and regenerate the function registry.
---

1. `./gradlew updatePhelRegistry` (fetches https://phel-lang.org/api.json).
2. Review `git diff` on `src/main/resources/registry/phel.tsv`, one line per function.
3. `./gradlew test`.
4. Summarize functions added, removed, updated.
