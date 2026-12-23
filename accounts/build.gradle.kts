// The account an app signs in to a site with, sealed in one file. The key comes from outside, so all of it is tested on
// the JDK; the Android Keystore's key is in accounts-android.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
}

dependencies {
    // api: a failed save is a StorageError, which an app's messages look for.
    api(project(":kit-files"))
}
