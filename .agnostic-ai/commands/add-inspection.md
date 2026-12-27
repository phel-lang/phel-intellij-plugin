---
description: Use to add a new code inspection to the Phel plugin.
---

Ask for: what to detect, severity (error, warning, info), whether it offers a quick fix.

Then:
1. Read the existing inspections in `src/main/kotlin/org/phellang/inspection/` and follow their patterns.
   - Return a `PhelVisitor` that overrides only the methods for what it checks, never `visitElement`. The IDE reads from it which elements to pass, and `PhelInspectionVisitorTest` fails for one that asks for everything.
   - Report from `visitFile` when a problem depends on another form of the file. After an edit inside a form, the IDE passes only the elements of that form again.
2. Register the class in `src/main/resources/META-INF/plugin.xml`.
3. Add a sample to `PhelRegisteredInspectionsTest` and a test in `src/test/kotlin/org/phellang/integration/inspection/` that reads the marks from the editor. Valid code that must stay unmarked goes in `PhelAcceptedLanguageTest`.
4. Run `./gradlew test`.
