// The account an app signs in to a site with, sealed in one file. The key comes from outside, so all of it is tested on
// the JDK; the Android Keystore's key is in accounts-android.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    // A made-up site that counts sign-ins, for the tests of an app's own code.
    `java-test-fixtures`
}

dependencies {
    // api: a failed save is a StorageError, which an app's messages look for.
    api(project(":kit-files"))
    // api: a sign-in is sent from a coroutine, so a module that sends one needs the library too.
    api(libs.coroutines.core)

    testImplementation(libs.coroutines.test)
}
