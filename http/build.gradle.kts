// The HTTP client of the apps that talk to a site: the types a request is made of, a pace for a slow site, and the
// real client on OkHttp. No Android here.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    // The stub client, for the tests of an app's own code.
    `java-test-fixtures`
}

dependencies {
    // api: a request is sent from a coroutine, so a module that sends one needs the library too.
    api(libs.coroutines.core)
    implementation(libs.okhttp)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
