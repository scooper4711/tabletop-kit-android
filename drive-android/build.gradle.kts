// The Android side of the hidden Drive folder: asks the Google services on the device for the token. The only module
// with Google's library, and it has never spoken to Google: see the README.
plugins {
    alias(libs.plugins.android.library)
    id("tabletopkit.code-limits")
    jacoco
}

android {
    namespace = "io.github.scooper4711.tabletopkit.drive.android"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 29
    }

    buildTypes {
        debug { enableUnitTestCoverage = true }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // Google's classes call Android's, which do nothing on the JDK.
        unitTests.isReturnDefaultValues = true
        unitTests.all { it.useJUnitPlatform() }
    }

    lint {
        warningsAsErrors = true
        // Dependabot proposes newer versions; a release elsewhere mustn't fail a build here.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

dependencies {
    api(project(":kit-drive"))
    implementation(libs.play.services.auth)
    implementation(libs.coroutines.core)

    testImplementation(kotlin("test-junit5"))
    testImplementation(libs.coroutines.test)
}

// The same bar as the plain Kotlin modules', which get theirs from tabletopkit.kotlin-module.
val measured = fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"))
val measurement = layout.buildDirectory.file(
    "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec",
)

jacoco { toolVersion = libs.versions.jacoco.get() }

/** The Android plugin decides where the classes lie. If it moved them, nothing would be measured, and nothing fail. */
fun Task.failWithoutClasses() {
    val classes = measured
    doFirst { check(!classes.isEmpty) { "No classes to measure in ${classes.dir}: did the Android plugin move them?" } }
}

val jacocoTestReport = tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    classDirectories.from(measured)
    sourceDirectories.from("src/main/kotlin")
    executionData.from(measurement)
    reports.xml.required = true
    failWithoutClasses()
}

val holdCoverage = tasks.register<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    description = "Fails under 80% of lines or branches, as the plain Kotlin modules do."
    dependsOn(jacocoTestReport)
    classDirectories.from(measured)
    executionData.from(measurement)
    violationRules.rule {
        listOf("LINE", "BRANCH").forEach { counted ->
            limit { counter = counted; value = "COVEREDRATIO"; minimum = "0.80".toBigDecimal() }
        }
    }
    failWithoutClasses()
}
tasks.named("check") { dependsOn(holdCoverage) }
