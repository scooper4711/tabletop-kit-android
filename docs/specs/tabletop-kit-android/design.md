# tabletop-kit-android design

## Modules

- `skins/` (project `:kit-skins`, package `io.github.scooper4711.tabletopkit.skins`): plain Kotlin. `SkinData`
  reads the file into a `SkinCatalog` of `SkinTable`s, each a map from `SkinSlot` to `SkinFace`. `SkinSlice`,
  `SkinPatches`, `SkinOutline`, `SkinShading`, `SkinPixels` and `Contrast` are the arithmetic of drawing a face,
  kept apart from Compose so that they are tested on the JDK against tabletop-kit's vectors
  (`src/test/resources/tabletop-kit`, with the tabletop-kit version they came from in `VERSION`;
  `scripts/update-skin-fixtures.sh` copies them).
- `skin-compose/` (project `:kit-skin-compose`): an Android library. `SkinPictures` decodes the pieces once and
  keeps tinted copies; `Modifier.skinFace` draws a face's layers; `SkinInked` gives what is drawn on a face its
  ink; `Skin` and `LocalSkin` carry the skin the screens wear.
- `http/` (project `:kit-http`, package `io.github.scooper4711.tabletopkit.http`): plain Kotlin. `HttpClient` is the
  seam an app's code asks through, `OkHttpHttpClient` the real one and `PacedHttpClient` a wrapper that keeps a pace.
  What only the tests may change (plain `http`, the name lookup) is in the internal `ClientSettings`. The code came
  from Chronicle Keeper for Android. OkHttp's own retry is off (K4.4):
  `retryOnConnectionFailure(false)`, and `NoRetryAfter` for a 503, where OkHttp doesn't ask that setting. An idle
  connection is let go after 5 seconds, since a site closes one without telling.
- `files/` (project `:kit-files`, package `io.github.scooper4711.tabletopkit.files`): plain Kotlin, `AtomicFile` and
  `StorageError`.
- `accounts/` (project `:kit-accounts`, package `io.github.scooper4711.tabletopkit.accounts`): plain Kotlin.
  `SealedCredentialFile` is the store, `SealedAccount` the file's layout, `CredentialKey` where the key comes from.
  `KeptPassword` is the fence around the kept password, by the rule of tabletop-kit#262, and `RefusalMark` what it
  remembers across launches: a yes or a no. The Swift's also stores the date of the Keychain's item, since a new
  password can arrive from another device; here the account never leaves the device. Where the Swift throws a
  cancellation because the account changed meanwhile, this throws `AccountChanged`: a cancellation nobody asked for
  would end the caller's coroutine without a word.
- `accounts-android/` (project `:kit-accounts-android`): an Android library with `KeystoreCredentialKey` and
  `DeviceCredentials` only, so that everything with logic in it is tested on the JDK.
- `drive/` (project `:kit-drive`, package `io.github.scooper4711.tabletopkit.drive`): plain Kotlin. `DriveFolder` is
  the seam an app asks through, `GoogleDriveFolder` the real one. `DriveRequests` puts in the token and turns every
  failure into a `DriveError`, `Patience` counts the tries, and `DriveAnswers` reads Google's JSON. The token comes from
  the app's `DriveTokens`, so nothing here needs Android. `GrantedTokens` is the one for a device: it keeps the token
  and decides what Google's answers mean, and `DriveGrants` is the seam to Google's services, which answers with values
  and never throws. `OneAccount` checks each token before `DriveRequests` uses it, in the one place where the token and
  the question meet, so it doesn't matter who changed the token. An app makes a new folder object for each sync. A file
  is never changed, only added and removed: version 3 of
  Google's interface can't refuse a write that comes too late. An addition whose answer got lost is made again and is
  then there twice, so an app must take two files of one name for the same. `SharedFolder` is what an app with several
  devices uses beside it: a mark in the folder, known by its ID and not by what is in it, tells whether the folder is
  still the same one. A removal takes the marks first and the known one last of them, which is how it can tell later
  whether it was finished or another device has started again.
- `drive-android/` (project `:kit-drive-android`): `DeviceGrants` turns Google's `AuthorizationClient` into the two
  calls of `DriveGrants`, plus the two an app makes after a tap: ask the user, and ask for another account. A sync is
  told that Google wants the user, and never gets the window. Its tests run on the JDK with a stand-in for the client,
  so it is held to the same coverage as the plain modules. `drive-android-app/` is an empty app for the kit's own
  checks: the merged manifest is held to a list, since a library's update can bring a permission along.
- `build-logic/`: an included build with the convention plugins, written as classes. It compiles against the
  Kotlin Gradle plugin of the kit's own catalog and runs with the one the applying build brings.

## Why a submodule, and why the app's versions

The modules are included in an app's build as projects (`project(":kit-skins").projectDir = file("kit/skins")`),
not as a separate build: two builds would each load their own Android Gradle plugin and Kotlin plugin, and the two
repositories' Dependabot updates would put them on different versions. As projects of the app they use the app's
`libs` catalog, so the catalog entries the modules name are the contract: the kit's own
`gradle/libs.versions.toml` lists them.

The project names carry the `kit-` prefix in the kit's own build too, so that `skin-compose` can ask for
`:kit-skins` by one name in both.

## The check and an app's demands

`SkinCheck` takes a `SkinDemands`: the slots the app paints in each skin, the advice its report ends with, and any
problems of its own (Field Guide checks that a page's ink reads on its panel). An app's build runs it from a `main`
of its own, with the art folder's path and `release` for a build that must not be Flat.

What `skin-compose` can't draw yet is listed in `SkinCheck.undrawable`: frames, words placed in an area and paint
under the system's bars. A face that has one of them fails the build of an app that draws it, until the drawing is
ported from tabletop-kit.
