package io.github.scooper4711.tabletopkit.conventions

import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * `tabletopkit.code-limits`: the limits the Swift repos hold with SwiftLint `--strict`, for a module of an Android app
 * or of the kit, Android or not. Its `codeLimits` task, part of `check`, fails on any of them:
 *
 * - detekt, with only the rules in `tabletopkit/detekt.yml`: lines of 120, functions of 30, classes of 250,
 *   cyclomatic complexity 10 and 4 parameters;
 * - [FileLengthCheck]: files of 300 lines, which detekt has no rule for.
 *
 * Test code is held to line length and complexity only: the coding standard exempts tests from size limits.
 *
 * detekt runs with type resolution (`detektMain` and the like), not as the plain `detekt` task: the parameter rule
 * reads types, and the plain task skips it without a word. So the plain task is off, and nothing reports twice.
 */
class CodeLimitsPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply("dev.detekt")
        // An Android module gets its `check` from the Android plugin, which may be applied after this one.
        pluginManager.apply("base")
        holdToTheRules()
        val fileLength = fileLengthCheck()
        val codeLimits = tasks.register("codeLimits") {
            group = "verification"
            description = "Checks the code against the Swift repos' limits: detekt's rules and the file length."
            dependsOn(fileLength)
        }
        pluginManager.withPlugin("org.jetbrains.kotlin.jvm") { codeLimits.configure { dependsOn(JVM_DETEKT) } }
        pluginManager.withPlugin("java-test-fixtures") { codeLimits.configure { dependsOn("detektTestFixtures") } }
        ANDROID_PLUGINS.forEach { id ->
            pluginManager.withPlugin(id) { codeLimits.configure { dependsOn(ANDROID_DETEKT) } }
        }
        tasks.named("check") { dependsOn(codeLimits) }
    }

    private fun Project.holdToTheRules() {
        val rules = tasks.register("writeDetektRules", RulesFile::class.java) {
            text.set(rulesText())
            rulesFile.set(layout.buildDirectory.file("tabletopkit/detekt.yml"))
        }
        extensions.configure(DetektExtension::class.java) {
            // Only the rules the file names: every other rule of detekt's own config is off.
            buildUponDefaultConfig.set(false)
            config.setFrom(rules.flatMap { it.rulesFile })
        }
        tasks.named("detekt") {
            enabled = false
            description = "Off: `codeLimits` runs detekt with type resolution, which the parameter rule needs."
        }
    }

    private fun Project.fileLengthCheck() =
        tasks.register("checkFileLength", FileLengthCheck::class.java) {
            sources.from(fileTree("src/main") { include("**/*.kt") })
            allowedLines.set(FILE_LINES)
            moduleDirectory.set(layout.projectDirectory)
            report.set(layout.buildDirectory.file("reports/file-length.txt"))
        }

    private fun rulesText(): String =
        requireNotNull(javaClass.getResource(RULES)) { "tabletopkit.code-limits: $RULES is missing from build-logic" }
            .readText()

    private companion object {
        const val RULES = "/tabletopkit/detekt.yml"

        val JVM_DETEKT = listOf("detektMain", "detektTest")

        /** The debug variant only: detektMain on Android runs every variant, and would report each finding twice. */
        val ANDROID_DETEKT = listOf("detektDebug", "detektDebugUnitTest", "detektDebugAndroidTest")
        val ANDROID_PLUGINS = listOf("com.android.application", "com.android.library")

        /** SwiftLint file_length warning 300. */
        const val FILE_LINES = 300
    }
}
