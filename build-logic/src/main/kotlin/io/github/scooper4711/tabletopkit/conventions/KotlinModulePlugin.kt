package io.github.scooper4711.tabletopkit.conventions

import org.gradle.api.GradleException
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * `tabletopkit.kotlin-module`: a plain Kotlin module of an Android app, with no Android in it. Its tests run on the
 * JDK with JUnit, its shipped code sees only Java 8's library, and `check` fails under 80% of lines or branches.
 *
 * The build that applies it has the Kotlin JVM plugin in its root build and a `jacoco` version in its `libs` catalog.
 */
class KotlinModulePlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        pluginManager.apply("jacoco")
        compileShippedCodeForAndroid()
        testWithCoverage()
    }

    /**
     * What ships in an app sees only Java 8's library: Android 10, the oldest the apps run on, has that and little of
     * what came after, and neither a module's tests nor the app's Lint would notice a newer method.
     */
    private fun Project.compileShippedCodeForAndroid() {
        extensions.configure(JavaPluginExtension::class.java) {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        tasks.withType(KotlinCompile::class.java).configureEach {
            compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
        }
        tasks.named("compileKotlin", KotlinCompile::class.java) {
            compilerOptions.jvmTarget.set(JvmTarget.JVM_1_8)
            compilerOptions.freeCompilerArgs.add("-Xjdk-release=1.8")
        }
        // There may be no Java here, but Gradle wants the two compilers of a source set to agree.
        tasks.named("compileJava", JavaCompile::class.java) {
            sourceCompatibility = "1.8"
            targetCompatibility = "1.8"
        }
    }

    private fun Project.testWithCoverage() {
        val catalog = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")
        extensions.configure(JacocoPluginExtension::class.java) {
            toolVersion = catalog.findVersion("jacoco")
                .orElseThrow { GradleException("tabletopkit.kotlin-module needs a `jacoco` version in the `libs` catalog") }
                .requiredVersion
        }
        dependencies.add("testImplementation", "org.jetbrains.kotlin:kotlin-test")
        tasks.named("test", Test::class.java) {
            useJUnitPlatform()
            finalizedBy("jacocoTestReport")
        }
        tasks.named("jacocoTestReport", JacocoReport::class.java) {
            reports.csv.required.set(true)
            reports.xml.required.set(true)
        }
        holdToTheCoverageBar()
    }

    /** The bar for changed code is 80% of lines and of branches; a module as a whole is held to it. */
    private fun Project.holdToTheCoverageBar() {
        tasks.named("jacocoTestCoverageVerification", JacocoCoverageVerification::class.java) {
            dependsOn("test")
            violationRules.rule {
                limit { counter = "LINE"; value = "COVEREDRATIO"; minimum = COVERAGE_BAR }
                limit { counter = "BRANCH"; value = "COVEREDRATIO"; minimum = COVERAGE_BAR }
            }
        }
        tasks.named("check") { dependsOn("jacocoTestCoverageVerification") }
    }

    private companion object {
        val COVERAGE_BAR = "0.80".toBigDecimal()
    }
}
