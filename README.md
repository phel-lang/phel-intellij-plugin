# Phel IntelliJ Plugin

[![Build](https://github.com/phel-lang/phel-intellij-plugin/actions/workflows/build.yml/badge.svg)](https://github.com/phel-lang/phel-intellij-plugin/actions/workflows/build.yml)
[![Version](https://img.shields.io/jetbrains/plugin/v/28459.svg)](https://plugins.jetbrains.com/plugin/28459)
[![Downloads](https://img.shields.io/jetbrains/plugin/d/28459.svg)](https://plugins.jetbrains.com/plugin/28459)
[![Coverage](https://codecov.io/gh/phel-lang/phel-intellij-plugin/graph/badge.svg)](https://app.codecov.io/gh/phel-lang/phel-intellij-plugin)

[![Plugin Icon](src/main/resources/META-INF/pluginIcon.svg)](https://plugins.jetbrains.com/plugin/28459-phel-lang)

[Phel](https://phel-lang.org/) language support for JetBrains IDEs (IntelliJ IDEA, PhpStorm, and others).

Phel is a functional programming language that compiles to PHP. It is a Lisp dialect inspired by Clojure and Janet.

## Installation

1. Open **Settings → Plugins → Marketplace**
2. Search for "**Phel**"
3. Click **Install** and restart the IDE

Compatible with IDE versions 2025.3 and later. Open any `.phel` file and the plugin activates automatically.

## Features

- **Code completion** for the standard library, your project, local names and PHP functions. It adds the
  `(:require ...)` that a name needs.
- **Documentation** on hover, with the signature, examples and deprecation notes
- **Inspections and quick-fixes**: names that do not resolve, calls with the wrong number of arguments, unused imports
  and names, forms the compiler refuses, deprecated functions and syntax
- **Navigation**: go to declaration, find usages, go to symbol, structure view, breadcrumbs
- **Refactoring**: rename, safe delete, extract variable and function, optimize imports
- **Parameter hints** at call sites
- **Editing**: syntax highlighting, structural editing (paredit), bracket matching, code folding, file and live
  templates
- **Formatting** with your project's `phel fmt`, or with a built-in formatter when there is none
- **Run configurations** for files, the REPL and tests, with the results in the test tree

Completion and documentation are backed by a generated registry of 900+ functions across 35 namespaces (`phel.core`,
`phel.string`, `phel.json`, `phel.http`, `phel.test`, `phel.schema`, …), kept in sync with
the [official Phel API](https://phel-lang.org/documentation/api/).

## Development

```bash
git clone git@github.com:phel-lang/phel-intellij-plugin.git
cd phel-intellij-plugin

./gradlew runIde              # launch a sandbox IDE with the plugin
./gradlew test                # run the test suite
./gradlew buildPlugin         # build the distributable zip
./gradlew updatePhelRegistry  # regenerate the function registry from api.json
```

Open the project in IntelliJ IDEA as a Gradle project. The lexer (`.flex`) and parser (`.bnf`) sources are regenerated
automatically during compilation.

## Resources

- [Phel language](https://phel-lang.org/)
- [Phel API documentation](https://phel-lang.org/documentation/api/)
- [Plugin on JetBrains Marketplace](https://plugins.jetbrains.com/plugin/28459-phel-lang)

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md), and please follow our
[Code of Conduct](CODE_OF_CONDUCT.md).

## Acknowledgements

Documentation for native PHP functions (the `php/` completions and hover docs) is derived from the official
[PHP Documentation](https://github.com/php/doc-en), licensed under
[CC-BY 3.0](https://creativecommons.org/licenses/by/3.0/legalcode).
