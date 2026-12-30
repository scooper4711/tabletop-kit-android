pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "tabletop-kit-android"

// The names an app gives the modules when it includes them from its `kit` submodule: `skin-compose` asks for
// `:kit-skins` by that name in both builds.
include(":kit-skins", ":kit-skin-compose", ":kit-about-compose", ":kit-http", ":kit-files")
include(":kit-accounts", ":kit-accounts-android", ":kit-drive", ":kit-drive-android")
project(":kit-skins").projectDir = file("skins")
project(":kit-skin-compose").projectDir = file("skin-compose")
project(":kit-about-compose").projectDir = file("about-compose")
project(":kit-http").projectDir = file("http")
project(":kit-files").projectDir = file("files")
project(":kit-accounts").projectDir = file("accounts")
project(":kit-accounts-android").projectDir = file("accounts-android")
project(":kit-drive").projectDir = file("drive")
project(":kit-drive-android").projectDir = file("drive-android")

// Only for this repository's own checks: no app includes it.
include(":drive-android-app")
