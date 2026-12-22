package io.github.scooper4711.tabletopkit.conventions

import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

/** Writes build-logic's detekt rules to a file in the module's build folder, where detekt reads its config from. */
@CacheableTask
abstract class RulesFile : DefaultTask() {
    @get:Input
    abstract val text: Property<String>

    @get:OutputFile
    abstract val rulesFile: RegularFileProperty

    @TaskAction
    fun write() {
        rulesFile.get().asFile.writeText(text.get())
    }
}
