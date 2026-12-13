# AGENTS.md

Guidance for coding agents working in this repository. Claude Code reads it through `CLAUDE.md`, which imports it;
anything specific to one agent goes in that agent's own file, everything shared goes here.

## What this is

An IntelliJ IDEA plugin for Ψ (Psi), the configuration format of [cfg](https://github.com/h8io/cfg). The format is
defined there, in `design/format.md` (the design notes, with a decision log) and `docs/psi/` (the user's guide);
this repository follows it and never decides it. A question about what a construct means is answered in cfg.

## Commands

```bash
./gradlew test                                        # all tests
./gradlew test --tests io.h8.psi.idea.LexerTest       # one class
./gradlew buildPlugin                                 # build/distributions/psi-idea-plugin-*.zip
./gradlew verifyPluginProjectConfiguration            # plugin.xml and build settings
./gradlew verifyPluginStructure                       # plugin.xml as JetBrains Marketplace checks it
./gradlew runIde                                      # a sandbox IDE with the plugin
```

JDK 25: IntelliJ 2026.3 runs on JBR 25 and the platform's Gradle plugin compiles Kotlin for it. `pluginSinceBuild`
(`gradle.properties`) is the oldest build claimed; lowering it to builds that run on an older Java means compiling
for that Java and checking on those IDEs (`verifyPlugin`), not editing the number alone.

The versions of the libraries and Gradle plugins are in `gradle/libs.versions.toml`, where Renovate (`renovate.json`)
keeps them up to date with a pull request each, as it does the Gradle wrapper and the workflows' actions. The
platform's version is not in the catalog but `platformVersion` in `gradle.properties`, out of Renovate's sight on
purpose: it moves with `pluginSinceBuild` and the JDK, by hand.
Kotlin's updates wait for approval in the Dependency Dashboard: the plugin compiles against the stdlib bundled in
the IDE (`kotlin.stdlib.default.dependency = false`), and a compiler newer than it can call what it lacks, which the
checks CI runs do not catch.

The version comes from git tags (axion-release): `X.Y.Z` on a commit tagged `vX.Y.Z` with a clean tree, the next
patch with `-SNAPSHOT` anywhere else, and the branch name in it off `main`. `./gradlew currentVersion` prints it. There
is no version in `gradle.properties`, and CI checks out the full history so that the tags are there. Pushing a tag
`vX.Y.Z` that points at the head of `main` releases: `release.yaml` checks both, builds, and creates the GitHub release
with the plugin's zip, signed. The signing key comes from the secrets `JETBRAINS_CERTIFICATE_CHAIN`, `JETBRAINS_PRIVATE_KEY`
and `JETBRAINS_PRIVATE_KEY_PASSWORD`; without them `signPlugin` is skipped, CI says so and a release fails. A job of its own then uploads the
same zip to JetBrains Marketplace with `JETBRAINS_PUBLISH_TOKEN`; it can be rerun alone. Marketplace takes a plugin's
first version only by hand, so on the first tag that job fails.

### Checking a change

- `./gradlew test buildPlugin verifyPluginProjectConfiguration verifyPluginStructure`, which is what CI runs.
- A change to what the editor shows is tried in `runIde` as well: the tests cover the lexer, the parser, the
  references and the checks, not how a scheme paints or how a fold looks.
- Report what was checked, and any check that could not be run.

## Architecture

Two parsers, on purpose.

- **The editor's own** builds the tree that highlighting, structure, folding and navigation read. It is lenient:
  any text gives a tree, every character in it, and it reports nothing (no `PsiBuilder.error`, no
  `PsiErrorElement`).
- **cfg-psi's** reports the errors: `check/PsiCfgExternalAnnotator` calls `h8io.cfg.impl.psi.Psi.check`, which lexes
  and parses only, and places each error by its line and column, the column in code points. The messages and hints
  are the loader's, so the editor never disagrees with a program loading the file, and a change to the syntax
  reaches the editor with a new cfg-psi. Never re-implement an error check here.

### Packages (`io.h8.psi.idea`)

- **`lexer`** — `PsiCfgLexer`: tells a key from a value by looking ahead, as cfg-psi's parser-driven lexer decides by
  mode: a key path followed by `:`/`:=` and whitespace, or by `{`, is keys; anything else is a value, so
  `url: http://host:8080` stays one scalar. A multi-line token (`"""…"""`, `'''…'''`, nested `/* */`) is one token,
  and the only state is being inside a dotted key, so the IDE can restart lexing at any token in state 0
  (`LexerTest` checks it on the corpus). Keep it that way: a state that tracks brackets or modes breaks incremental
  highlighting. `Scan` holds the scanning the lexer and `Interpolation` share; `Interpolation` finds substitutions,
  their path steps, calls in quotes and escapes inside a token's text; a call's arguments are lexed again by
  `PsiCfgLexer`, as outside quotes.
- **`parser`** — `PsiCfgParser` on `PsiBuilder`, indentation read as format.md §4 says: significant at the top level
  and in `{…}`, not in `[…]` or a directive's `(…)`; a `key:` ending its line opens a block of the lines deeper than
  the key; a `}` closes every block opened inside its own. Every loop advances or ends, so no input hangs it.
- **`psi`** — the tree's classes. `PsiCfgValue` is sealed: a map, a sequence, a scalar, a substitution, a directive,
  an injection.
- **`reference`** — `PathResolver` looks a path up in the file as merging would: every field defining a key, dotted
  keys and repeated blocks alike; a relative path (`$.x`) from its container, found as a path from the root so that
  the same holds there. References are soft; what another source defines is no error.
- **`highlight`**, **`editor`**, **`structure`**, **`check`**, **`completion`** — one IntelliJ extension each, all
  registered in `src/main/resources/META-INF/plugin.xml`.

## Following the format

When cfg changes the syntax:

1. Bump `cfg-psi` in `gradle/libs.versions.toml` (Renovate opens that pull request): the errors follow by themselves.
2. Update the lexer and parser only where the tree or the colours would be wrong; they need not reject what is
   invalid.
3. Refresh `src/test/resources/corpus/` from cfg's `impl/psi/jvm/src/test/resources/examples/` and
   `impl/psi/jvm/src/test/resources/*.psi` (its `README.md` says how the files are named), and add a test for the new
   construct.
4. Update the directive names in `completion/` if the built-in set changed.

## Conventions

- Kotlin, IntelliJ Platform Gradle Plugin 2.x. Classes are prefixed `PsiCfg`, not `Psi`: in IntelliJ "PSI" is the
  Program Structure Interface, and `PsiFile` or `PsiParser` of the Psi language would read as either.
- cfg-psi is a Scala 2.13 library: the Scala library is bundled in the plugin (a plugin's class loader sees no other
  plugin's). Scala collections and `Option`s are converted at the call (`scala.jdk.javaapi.CollectionConverters`).
- Errors are read by their type (`UnknownTransformer`, …) and shown by their `message` and `hint`; never parse a message.
- Tests are JUnit 3 style on the platform's test framework (`BasePlatformTestCase`); test what a feature gives, not
  how the IDE paints it.
