# Ψ (Psi) for IntelliJ IDEA

[![build](https://github.com/h8io/psi-idea-plugin/actions/workflows/build.yaml/badge.svg)](https://github.com/h8io/psi-idea-plugin/actions/workflows/build.yaml)
[![JetBrains Marketplace](https://img.shields.io/jetbrains/plugin/v/36555?label=JetBrains%20Marketplace)](https://plugins.jetbrains.com/plugin/36555-psi-configuration)

An IntelliJ IDEA plugin for [Psi](https://cfg.h8.io/psi/), the configuration format of
[cfg](https://github.com/h8io/cfg): files `.psi`, `.ψ` and `.Ψ`.

## Features

- Syntax highlighting, with its own page under *Settings → Editor → Color Scheme → Ψ (Psi)*; substitutions,
  calls in quotes (`{#env(…)}`), escapes, every link of a formatter's chain, and a block's markers and formatter are
  painted inside values.
- Syntax errors as cfg-psi itself reports them, with its messages and hints.
- The mark of a secret, `!`, painted as a tag is, with a colour of its own, and shown in the structure view;
  `!` before a bare word stays text, as cfg-psi reads it.
- Structure view, and folding of maps, sequences, blocks opened by indentation, block strings and comments.
- Go to the keys a substitution refers to, `$server.port` or `"{$server.port}"`, relative ones (`$.port`, `$..host`)
  included, and completion of keys in a substitution and of directive names after `#`.
- `//` and nested `/* */` comments, brace and quote matching.

## What it does not see

- Errors only directives and substitutions find: an unknown directive, a missing `#include`, a substitution that
  finds nothing, an error a late call's handler reports. The editor checks the syntax alone (`Psi.check`), reading
  no file and running nothing.
- A transformer plain `Psi` does not know is a warning, not an error: it may be one the application registers on its
  own loader. The markers of a block are a closed set, and one that is none of them is an error.
- A substitution is looked up in the file it is written in. What another source, an include, `#prop` or `#env` would
  bring is not found, and a path that finds nothing is not marked. A relative path in a file that is included counts
  from where it is included, which the file does not know: the editor counts it from the file's own root.

## Installing

From [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/36555-psi-configuration): *Settings → Plugins →
Marketplace*, search for *Psi Configuration*. Or build it (below) and install
`build/distributions/psi-idea-plugin-*.zip` with *Settings → Plugins → ⚙ → Install Plugin from Disk…*. It needs
IntelliJ IDEA 2026.3 (build 263) or later, which runs on Java 25.

## Building

```bash
./gradlew test buildPlugin      # build/distributions/psi-idea-plugin-*.zip
./gradlew runIde                # an IDE with the plugin, for trying it out
```

Needs JDK 25; Gradle comes with the wrapper, and the IntelliJ Platform is downloaded on the first build.

## License

[Apache License 2.0](LICENSE), as cfg's.
