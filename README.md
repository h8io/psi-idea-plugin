# Ψ (Psi) for IntelliJ

An IntelliJ plugin for [Psi](https://cfg.h8.io/psi/), the configuration format of
[cfg](https://github.com/h8io/cfg): files `.psi`, `.ψ` and `.Ψ`.

- Syntax highlighting, with its own page under *Settings → Editor → Color Scheme → Ψ (Psi)*; substitutions,
  escapes and a block's markers are painted inside values.
- Syntax errors as cfg-psi itself reports them, with its messages and hints (`Psi.check`).
- Structure view, and folding of maps, sequences, blocks opened by indentation, block strings and comments.
- Go to the keys a substitution refers to, `${server.port}` or `$server.port`, and completion of keys in a
  substitution and of directive names after `#`.
- `//` and nested `/* */` comments, brace and quote matching.

## How it reads a source

Two parsers, on purpose:

- **The editor's own** (`lexer/`, `parser/`) builds the tree that highlighting, structure, folding and navigation read.
  It is lenient: any text gives a tree, and it reports nothing.
- **cfg-psi's**, called through `Psi.check` in an external annotator, reports the errors. They are the loader's
  own, so the plugin never disagrees with what a program loading the file would say, and a change to the format
  reaches the editor with a new cfg-psi rather than a rewrite here.

`Psi.check` lexes and parses only: it runs no directive and resolves no substitution, so an unknown directive, a
missing `#include` or a `${…}` that finds nothing is not reported in the editor. A marker or a formatter that plain
`Psi` does not know is a warning, not an error: it may be one the application registers on its own loader.

A substitution is looked up in the file it is written in, every field defining a key found, as merging joins them;
what another source, an include or `#prop`/`#env` would bring is not, and a path that finds nothing is not marked.

## Building

```bash
./gradlew test buildPlugin      # build/distributions/intellij-psi-*.zip
./gradlew runIde                # an IDE with the plugin, for trying it out
```

Install the zip with *Settings → Plugins → ⚙ → Install Plugin from Disk…*. The plugin targets IntelliJ 2026.3
(build 263) and later, which run on Java 25.

`Psi.check` is not released yet ([h8io/cfg#226](https://github.com/h8io/cfg/pull/226)). Until it is, publish cfg
from that branch to the local Maven repository and set `cfgVersion` in `gradle.properties` to what it printed:

```bash
(cd ../cfg && sbt --server "cfg/publishM2; psi/publishM2")
```

CI builds against Maven Central only, so it fails until cfg is released with `check`.
