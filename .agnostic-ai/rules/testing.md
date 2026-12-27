---
globs: [ "src/test/**" ]
description: Testing conventions
---

# Testing

A red test means that something a user would notice is broken. A refactoring that changes no behavior keeps every test green.

| Kind | Where | How | Model |
| --- | --- | --- | --- |
| Feature | `integration/` | A Phel file in `myFixture`, an action of the user, and what the user sees then. The feature comes from `plugin.xml`; the test never builds its class. A few per feature. | `PhelPareditActionsTest` |
| Rule on text | `unit/` | Values in, result out. No PSI, no mocks. Every combination of the rule. | `PhelNamespaceNamesTest` |
| Rule on parsed code | `integration/` | The same for a rule that needs a parsed file. | `PhelLocalsTest` |
| Exchange with the outside | either | What `phel`, `api.json`, the PHP docs or a test report look like: recorded samples. For the PHP plugin the real one, in `integration/php/`. | `PhelRunTest`, `PhpClassNavigationTest` |
| Stored output | `integration/`, files in `src/test/testData/` | A source file beside its expected result, for what is too long to write in a test. | `PhelParserTreeTest` |

- Before you trust a new test, break the code it covers and see it fail for that reason.
- Write one table for a rule with many cases, with the case in the message of the assertion. Not one method per case.
- When two tests fail for the same fault, keep the one closer to the user.
- Compare the whole list of marks or usages, so that one too many fails too.
- Names that settings or project files of users store (colors, run configurations, inspections) stay as they are, and a test holds them.
- A test of speed counts work, such as parsed files, and never measures time.
- `ArchitectureBoundaryTest` enforces the borders: no PSI in `unit/`, no test builds a class that the plugin registers, and every method in `integration/` runs. An exception there needs a reason. There is no mocking library, on purpose.
- `integration/php/` runs with `./gradlew testWithPhp`. The PHP plugin is optional, so all others run without it. `./gradlew check` runs both.
- Check what a test says about Phel against the released Phel or https://phel-lang.org/.
