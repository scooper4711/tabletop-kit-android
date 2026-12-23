// The Android side of the accounts: the key in the Android Keystore.
plugins {
    alias(libs.plugins.android.library)
    id("tabletopkit.code-limits")
}

android {
    namespace = "io.github.scooper4711.tabletopkit.accounts.android"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 29
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.all { it.useJUnitPlatform() }
    }

    lint {
        warningsAsErrors = true
        // Dependabot proposes newer versions; a release elsewhere mustn't fail a build here.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

dependencies {
    api(project(":kit-accounts"))

    testImplementation(kotlin("test-junit5"))

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
