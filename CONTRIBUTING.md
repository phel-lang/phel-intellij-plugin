# Contributing to Phel IntelliJ Plugin

Thank you for your interest in contributing! This guide will help you get started.

## Getting Started

### Prerequisites

- **Java 21** (Zulu or any OpenJDK distribution)
- **IntelliJ IDEA** for development
- Familiarity with the [Phel language](https://phel-lang.org/)

### Setup

```bash
git clone git@github.com:phel-lang/phel-intellij-plugin.git
cd phel-intellij-plugin
./gradlew buildPlugin
```

Open the project in IntelliJ IDEA and import as a Gradle project.

### Running the Plugin

```bash
./gradlew runIde
```

This launches a sandboxed IDE instance with the plugin loaded.

### Running Tests

```bash
./gradlew test         # without the PHP plugin, which is optional
./gradlew testWithPhp  # the tests in integration/php, with it
```

`./gradlew check` runs both.

## Development Workflow

1. **Fork** the repository and create a feature branch from `main`.
2. **Make your changes** following the conventions below.
3. **Write tests** for new features or bug fixes.
4. **Run the full build** to ensure nothing is broken:
   ```bash
   ./gradlew clean check verifyPlugin buildPlugin
   ```
5. **Submit a pull request** against `main`.

## Project Conventions

### Code Style

- Kotlin with official code style (`kotlin.code.style=official`)
- Follow [IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/welcome.html) conventions
- Use `PhelTypes.SYM` (not `PhelTypes.SYMBOL`) in completion logic: it is the token at the caret

### Testing

A red test should mean that something a user would notice is broken, and a refactoring should keep every test green.

- **Features** are tested in `src/test/kotlin/org/phellang/integration/`, through the IDE: open a Phel file with IntelliJ's
  light fixtures (`BasePlatformTestCase`), do what the user does, and check what the user sees. Do not build the class of
  the feature: a test should fail when it is missing in `plugin.xml`. `PhelPareditActionsTest` is a good example.
- **Rules on plain values** are tested in `src/test/kotlin/org/phellang/unit/` (JUnit 5), with every combination and
  without PSI or mocks.
- Tests that need the PHP plugin go in `integration/php/` and run with `./gradlew testWithPhp`.
- Long output is compared with files in `src/test/testData/`: parser trees and colors. To accept a new result, delete the
  expected file and run the test twice.
- Before you trust a new test, break the code it covers and see it fail.

### Lexer & Parser

- Lexer source: `src/main/kotlin/org/phellang/language/Phel.flex`
- Grammar source: `src/main/kotlin/org/phellang/language/parser/Phel.bnf`
- After modifying `.flex` or `.bnf`, regenerate:
  ```bash
  ./gradlew generatePhelLexer generatePhelParser
  ```
- **Never edit** files in `src/main/gen/` — they are auto-generated
- Generated files are committed to the repo

### Plugin Registration

All features (completions, inspections, annotators, etc.) must be registered in `src/main/resources/META-INF/plugin.xml`.

## What to Contribute

- Bug fixes
- New code inspections
- Improved completion / documentation
- Lexer/parser improvements for better Phel coverage
- Test coverage improvements
- Documentation improvements

## Reporting Issues

Please use [GitHub Issues](https://github.com/phel-lang/phel-intellij-plugin/issues) to report bugs or request features. Include:

- IDE version and OS
- Plugin version
- Steps to reproduce
- Expected vs actual behavior
- Sample `.phel` file if applicable

## Code of Conduct

Be respectful and constructive. This project follows the [Contributor Covenant](CODE_OF_CONDUCT.md); by participating you are expected to uphold it.
