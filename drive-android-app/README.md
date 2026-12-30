# drive-android-app

Not an app for anybody, and never shipped or installed. An Android library's own build doesn't show what its libraries put into an app's manifest, so this empty app does.

- `holdReleaseManifest` and `holdDebugManifest`, part of `check`, hold the merged manifests to the list in [build.gradle.kts](build.gradle.kts): each permission, each part with who may call it, and which other apps an app may see. When it fails after a library's update, read what is new and why, then change the list with a reason, or don't take the update.
- `assembleRelease` proves that the shrinker takes Google's library with its own rules.

What `drive-android` adds to a shrunk app, measured 2026-12-30 with `play-services-auth` 22.0.0 against the same app with `drive` alone: 416 KB in the APK, 170 KB in the download.
