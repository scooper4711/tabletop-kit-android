plugins {
    `kotlin-dsl`
}

dependencies {
    // Compiled against only: the build that applies a convention brings the Kotlin plugin, in its own version.
    compileOnly(libs.kotlin.gradle.plugin)
    // Brought along: an app names no detekt of its own, so the version is pinned here only.
    implementation(libs.detekt.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("kotlinModule") {
            id = "tabletopkit.kotlin-module"
            implementationClass = "io.github.scooper4711.tabletopkit.conventions.KotlinModulePlugin"
        }
        register("codeLimits") {
            id = "tabletopkit.code-limits"
            implementationClass = "io.github.scooper4711.tabletopkit.conventions.CodeLimitsPlugin"
        }
    }
}
