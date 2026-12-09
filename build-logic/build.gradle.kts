plugins {
    `kotlin-dsl`
}

dependencies {
    // Compiled against only: the build that applies a convention brings the Kotlin plugin, in its own version.
    compileOnly(libs.kotlin.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("kotlinModule") {
            id = "tabletopkit.kotlin-module"
            implementationClass = "io.github.scooper4711.tabletopkit.conventions.KotlinModulePlugin"
        }
    }
}
