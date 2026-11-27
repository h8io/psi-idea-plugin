# Ψ (Psi) for IntelliJ IDEA

[![build](https://github.com/h8io/psi-idea-plugin/actions/workflows/build.yaml/badge.svg)](https://github.com/h8io/psi-idea-plugin/actions/workflows/build.yaml)

An IntelliJ IDEA plugin for [Psi](https://cfg.h8.io/psi/), the configuration format of
[cfg](https://github.com/h8io/cfg): files `.psi`, `.ψ` and `.Ψ`.

## Features

- Syntax highlighting, with its own page under *Settings → Editor → Color Scheme → Ψ (Psi)*; substitutions,
  escapes and a block's markers are painted inside values.
- Syntax errors as cfg-psi itself reports them, with its messages and hints.
- Structure view, and folding of maps, sequences, blocks opened by indentation, block strings and comments.
- Go to the keys a substitution refers to, `${server.port}` or `$server.port`, and completion of keys in a
  substitution and of directive names after `#`.
- `//` and nested `/* */` comments, brace and quote matching.

## What it does not see

- Errors only directives and substitutions find: an unknown directive, a missing `#include`, a `${…}` that finds
  nothing. The editor checks the syntax alone (`Psi.check`), reading no file and running nothing.
- A marker or a formatter plain `Psi` does not know is a warning, not an error: it may be one the application
  registers on its own loader.
- A substitution is looked up in the file it is written in. What another source, an include, `#prop` or `#env` would
  bring is not found, and a path that finds nothing is not marked.

## Installing

Build it (below) and install `build/distributions/psi-idea-plugin-*.zip` with *Settings → Plugins → ⚙ → Install
Plugin from Disk…*. It needs IntelliJ IDEA 2026.3 (build 263) or later, which runs on Java 25.

## Building

```bash
./gradlew test buildPlugin      # build/distributions/psi-idea-plugin-*.zip
./gradlew runIde                # an IDE with the plugin, for trying it out
```

Needs JDK 25; Gradle comes with the wrapper, and the IntelliJ Platform is downloaded on the first build.

`Psi.check` is not released yet ([h8io/cfg#226](https://github.com/h8io/cfg/pull/226)). Until it is, publish cfg
from that branch to the local Maven repository and set `cfgVersion` in `gradle.properties` to the version it
printed:

```bash
(cd ../cfg && sbt --server "cfg/publishM2; psi/publishM2")
```

CI resolves from Maven Central only, so it fails until cfg is released with `check`.

## License

[Apache License 2.0](LICENSE), as cfg's.
