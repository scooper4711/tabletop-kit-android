# tabletop-kit-android

[![CI](https://github.com/scooper4711/tabletop-kit-android/actions/workflows/ci.yml/badge.svg)](https://github.com/scooper4711/tabletop-kit-android/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](./LICENSE)

The Tableside Toolkit's Android apps draw the same painted skins and are built and checked the same way. This
repository holds what they share, so a fix is made once.

- `skins/`: tabletop-kit's skin data (`skins.json`, format 1) read strictly, and the arithmetic of drawing it. Plain
  Kotlin, tested against the fixtures tabletop-kit's own encoder writes.
- `skin-compose/`: a skin's faces drawn in Jetpack Compose.
- `about-compose/`: the About screen, with the installed app's version and build, Paizo's notices, an app's credits and
  links, the licenses in its assets and a tip link, which an app leaves out by giving no address. Its words are those of
  tabletop-kit's `AppNotices`; a change to Paizo's notices is made in both.
- `http/`: an HTTP client for the apps that talk to a site, on OkHttp. `https` only, cookies in memory only, nothing
  cached, and a request with a body goes only to the hosts the app names, redirects included. A request is sent once
  for each `send`: **trying again after a lost connection is the app's to do**. `PacedHttpClient` sends
  one request at a time with a pause between them. No error and no `toString` holds an address or a form's value. Its
  test fixtures have a `StubHttpClient` for an app's own tests:
  `testImplementation(testFixtures(project(":kit-http")))`.
- `files/`: `AtomicFile`, which writes a file whole or not at all, and `StorageError`, the base of an app's errors about
  its files, whose message never holds a path. No dependencies.
- `accounts/`: the email address and password an app signs in to a site with, sealed in one file with AES-256-GCM. The
  app gives the file, the key and what the account is for (`AccountPurpose`); the key comes in from outside, so it is
  all tested on the JDK. `KeptPassword` is the only way to send the kept password: one that the site refused isn't
  sent again until the user signs in or out, also not at the next launch. Its test fixtures have a made-up site that
  counts sign-ins: `testImplementation(testFixtures(project(":kit-accounts")))`. Needs `files/`.
- `accounts-android/`: that key in the Android Keystore, and `DeviceCredentials`, which makes the store. Needs
  `accounts/`. Its instrumented tests are compiled by the check, and need a device to run.
- `drive/`: the app's own hidden folder in the user's Google Drive: list, read, add and remove files, and whose Drive it
  is. The app gives the token: `GrantedTokens` keeps it, on top of a `DriveGrants` that asks the device's Google
  services. Tries, waits and the kinds of failure are the module's. `SharedFolder`
  tells an app with several devices when the folder was emptied or is another account's, and removes the app's files.
  A folder object stays with one account; make a new one for each sync.
  Its test fixtures have a `MadeUpDrive` that fills up, gets busy, loses answers and refuses access:
  `testImplementation(testFixtures(project(":kit-drive")))`. Needs `http/`.
- `drive-android/`: `DeviceGrants` asks the device's Google services for that token and hands the app Google's window to
  launch, only after the user's tap; `GoogleServices` says whether the device has them. It decides nothing else. Needs
  `drive/`, and brings Google's `play-services-auth`. **It has never spoken to Google: no app may ship it before it was
  tried with a real account.** `drive-android-app/`, which no app includes, lists what it puts in an app's manifest.
- `build-logic/`: the Gradle conventions. `tabletopkit.kotlin-module`, for a plain Kotlin module: tests on JUnit,
  shipped code held to Java 8's library, and a build that fails under 80% of lines or branches.
  `tabletopkit.code-limits`, for every module: the Swift repos' SwiftLint limits (lines of 120, files of 300,
  functions of 30, classes of 250, cyclomatic complexity 10, 4 parameters) through detekt and a file-length check, run
  by `codeLimits` as part of `check`. Test code is held to line length and complexity only. Proving it after a detekt
  bump is in [docs/code-limits.md](docs/code-limits.md). `make hooks`, once per clone, runs them before each commit
  with Kotlin in it.

## Using it

An app takes this repository as a git submodule named `kit` and includes its modules in its own build, so they are
built with the app's own versions of Kotlin, Compose and the Android Gradle plugin:

```kotlin
// settings.gradle.kts
pluginManagement { includeBuild("kit/build-logic") }
include(":kit-skins", ":kit-skin-compose", ":kit-about-compose", ":kit-http", ":kit-files")
include(":kit-accounts", ":kit-accounts-android", ":kit-drive", ":kit-drive-android")
project(":kit-skins").projectDir = file("kit/skins")
project(":kit-skin-compose").projectDir = file("kit/skin-compose")
project(":kit-about-compose").projectDir = file("kit/about-compose")
project(":kit-http").projectDir = file("kit/http")
project(":kit-files").projectDir = file("kit/files")
project(":kit-accounts").projectDir = file("kit/accounts")
project(":kit-accounts-android").projectDir = file("kit/accounts-android")
project(":kit-drive").projectDir = file("kit/drive")
project(":kit-drive-android").projectDir = file("kit/drive-android")
```

The app's version catalog (`gradle/libs.versions.toml`) must have the entries of this repository's own catalog that
the modules it includes name:

- `http`: `coroutines-core`, `coroutines-test`, `okhttp` and `okhttp-mockwebserver`;
- `accounts`: `coroutines-core` and `coroutines-test`;
- `drive`: `serialization-json` and `coroutines-test`, and what `http` names;
- `accounts-android`: `androidx-test-runner`, `androidx-test-junit` and the plugin `android-library`;
- `drive-android`: `play-services-auth`, `coroutines-core`, `coroutines-test`, `jacoco` and the plugin `android-library`.

## Release scripts

`scripts/release/` holds what an app's release needs, with the app given by the caller:

- `make-release-key.sh` makes the key that signs every release, once (`KEYSTORE`, `SERVICE` and `ALIAS` have no defaults);
- `check-release-signer.sh <apk> <release-key.sha256>` fails unless the APK is signed by the pinned key alone;
- `attach-release-apk.sh <apk> <name> <title>` puts the APK and its SHA-256 on the draft release of the app's `VERSION`;
- `fetch-bundle.sh <repository> <asset> <pin file> <folder> <part>...` fetches the private bundle an app pins by tag and
  SHA-256, for its release job. `scripts/test-fetch-bundle.sh` tests it without a network.

## Module size

`scripts/code-lines.rb` fails when a module holds more than 5,000 lines of code, comments and blank lines not counted.
It is [tabletop-kit](https://github.com/scooper4711/tabletop-kit)'s script, copied; its header says from which commit.
An app names its modules, from its own root:

```sh
ruby kit/scripts/code-lines.rb --ext kt --module record=record/src/main --module app=app/src/main
```

A module already over the limit gets a ceiling in the app's `code-lines.tsv`: name, ceiling and reason, separated by
tabs.

## Building

You need a JDK 21 and the Android SDK (`ANDROID_HOME`).

```sh
make test       # the plain Kotlin modules' tests
make code-lines # each module's size
make check      # what CI runs: tests, coverage, Lint and a build of the Android libraries
```

## Licenses

MIT; see [LICENSE](LICENSE). The skins' art is not here: each app ships its own.
