// An app's hidden folder in the user's own Google Drive: list, read, write and remove its files. No Android here:
// where the token comes from is the app's to give.
plugins {
    id("tabletopkit.kotlin-module")
    id("tabletopkit.code-limits")
    // A made-up Drive, for the tests of an app's own code.
    `java-test-fixtures`
}

dependencies {
    // implementation, not api: a module that uses the folder gets no HTTP client along with it.
    implementation(project(":kit-http"))
    implementation(libs.serialization.json)

    testFixturesImplementation(project(":kit-http"))
    testFixturesImplementation(libs.serialization.json)
    testImplementation(libs.coroutines.test)
}
