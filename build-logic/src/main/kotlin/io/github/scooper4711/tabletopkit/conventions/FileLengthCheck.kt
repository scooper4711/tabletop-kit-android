package io.github.scooper4711.tabletopkit.conventions

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Fails when a source file has more than [allowedLines] lines, counted as SwiftLint's file_length counts them: every
 * line, comments and blank lines included.
 */
@CacheableTask
abstract class FileLengthCheck : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Input
    abstract val allowedLines: Property<Int>

    /** What the report's paths are relative to: the module's folder. */
    @get:Internal
    abstract val moduleDirectory: DirectoryProperty

    /** The files over the limit, one per line, or empty: an output, so the task is up to date when nothing changed. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val limit = allowedLines.get()
        val module = moduleDirectory.get().asFile
        val lines = sources.files.sorted()
            .map { file -> file to lineCount(file) }
            .filter { (_, count) -> count > limit }
            .map { (file, count) -> "${file.relativeTo(module)}: $count lines" }
        report.get().asFile.writeText(lines.joinToString("\n"))
        if (lines.isNotEmpty()) {
            throw GradleException(
                "checkFileLength: ${lines.size} file(s) over $limit lines, split them:\n" + lines.joinToString("\n"),
            )
        }
    }

    private fun lineCount(file: File): Int = file.useLines { it.count() }
}
