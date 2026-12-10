# tabletop-kit-android

[![CI](https://github.com/scooper4711/tabletop-kit-android/actions/workflows/ci.yml/badge.svg)](https://github.com/scooper4711/tabletop-kit-android/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](./LICENSE)

The Tableside Toolkit's Android apps draw the same painted skins and are built and checked the same way. This
repository holds what they share, so a fix is made once.

- `skins/`: tabletop-kit's skin data (`skins.json`, format 1) read strictly, and the arithmetic of drawing it. Plain
  Kotlin, tested against the fixtures tabletop-kit's own encoder writes.
- `skin-compose/`: a skin's faces drawn in Jetpack Compose.
- `build-logic/`: the Gradle conventions of a plain Kotlin module: tests on JUnit, shipped code held to Java 8's
  library, and a build that fails under 80% of lines or branches.

## Using it

An app takes this repository as a git submodule named `kit` and includes its modules in its own build, so they are
built with the app's own versions of Kotlin, Compose and the Android Gradle plugin:

```kotlin
// settings.gradle.kts
pluginManagement { includeBuild("kit/build-logic") }
include(":kit-skins", ":kit-skin-compose")
project(":kit-skins").projectDir = file("kit/skins")
project(":kit-skin-compose").projectDir = file("kit/skin-compose")
```

The app's version catalog (`gradle/libs.versions.toml`) must have the entries this repository's own catalog has.

## Building

You need a JDK 21 and the Android SDK (`ANDROID_HOME`).

```sh
make test    # the skins' tests
make check   # what CI runs: tests, coverage, Lint and a build of the Compose library
```

## Licenses

MIT; see [LICENSE](LICENSE). The skins' art is not here: each app ships its own.
