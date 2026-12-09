package io.github.scooper4711.tabletopkit.skins

import java.io.File
import kotlin.system.exitProcess

/** What an app asks of the skins it ships. */
interface SkinDemands {
    /** What to do about a problem: the report's last line. */
    val advice: String

    /** The slots the app paints in a skin: its screens draw these, and the build checks they have faces. */
    fun drawn(id: SkinId): List<SkinSlot>

    /** What else stops the app from wearing a skin, in lines for whoever runs the build. */
    fun problems(catalog: SkinCatalog, id: SkinId): List<String> = emptyList()
}

/**
 * Whether the skins a build ships can be drawn. An app falls back to Flat on a skin it can't draw, without a word:
 * a build checks first, so a change in the app or in tabletop-kit doesn't take the painted look away unnoticed.
 */
class SkinCheck(private val demands: SkinDemands) {
    /**
     * What stops a build from shipping the art folder, in lines for whoever runs the build; none when it can be
     * shipped. A folder without any art makes a Flat app, as on a Mac without the art packs: its skins file, if
     * there, only has to be readable.
     */
    fun report(folder: File): List<String> {
        val art = art(folder)
        val file = File(folder, FILE)
        val problems = when {
            file.isFile -> problemsIn(file, art)
            art.isEmpty() -> emptyList()
            else -> listOf("Skin art in $folder has no $FILE beside it")
        }
        return if (problems.isEmpty()) problems else problems + demands.advice
    }

    /**
     * What stops a release from shipping the art folder: as [report], and a release is never Flat. Without the art a
     * bundle would make a Flat app that passes every other check, with one line of output to say so.
     */
    fun releaseReport(folder: File): List<String> =
        if (art(folder).isEmpty()) {
            listOf("No skin art in ${folder.path}: a release must not be Flat", demands.advice)
        } else {
            report(folder)
        }

    /**
     * Checks the art folder at the path given and ends the process with what it found: an app's `checkSkins` task
     * runs this from a `main` of its own. A second argument, [RELEASE_ARGUMENT], also fails a folder without art.
     */
    fun run(arguments: Array<String>) {
        val folder = File(requireNotNull(arguments.firstOrNull()) { "Checking skins needs the art folder's path" })
        val isRelease = arguments.getOrNull(1) == RELEASE_ARGUMENT
        val report = if (isRelease) releaseReport(folder) else report(folder)
        if (report.isNotEmpty()) {
            report.forEach(System.err::println)
            exitProcess(1)
        }
        if (art(folder).isEmpty()) println("No skin art in ${folder.path}: the app will be Flat")
    }

    private fun problemsIn(file: File, art: Set<String>): List<String> {
        val catalog = try {
            SkinData.read(file.readText())
        } catch (failure: SkinDataException) {
            return listOf("${file.path}: ${failure.message}")
        }
        if (art.isEmpty()) return emptyList()
        return painted.flatMap { id ->
            missingFaces(catalog, id) + undrawableFaces(catalog, id) + demands.problems(catalog, id) +
                missingArt(catalog, id, art)
        }
    }

    private fun missingFaces(catalog: SkinCatalog, id: SkinId): List<String> {
        val faces = catalog.tables[id]?.faces.orEmpty()
        return demands.drawn(id).filterNot { it in faces }
            .map { "The ${id.rawName} skin has no face for \"${it.rawName}\", which the app draws" }
    }

    private fun undrawableFaces(catalog: SkinCatalog, id: SkinId): List<String> {
        val faces = catalog.tables[id]?.faces.orEmpty()
        return demands.drawn(id).flatMap { slot ->
            val face = faces[slot] ?: return@flatMap emptyList()
            undrawable.filter { (_, has) -> has(face) }.map { (what, _) ->
                "The ${id.rawName} skin's face for \"${slot.rawName}\" has $what, which the app can't draw yet"
            }
        }
    }

    private fun missingArt(catalog: SkinCatalog, id: SkinId, art: Set<String>): List<String> =
        catalog.missingPieces(id, art).map { "The ${id.rawName} skin names the piece \"$it\", which has no picture" }

    companion object {
        const val FILE = "skins.json"

        /** The argument that makes [run] check for a release. */
        const val RELEASE_ARGUMENT = "release"

        private val painted = listOf(SkinId.PARCHMENT, SkinId.STARSHIP)

        /**
         * What `skin-compose` doesn't draw yet, as none of the faces an app paints has it today: frames, words placed
         * in an area (a standing's) and paint that runs under the system's bars. Port tabletop-kit's drawing of it
         * first.
         */
        private val undrawable = listOf<Pair<String, (SkinFace) -> Boolean>>(
            "a frame" to { it.frame != null },
            "words placed in an area" to { it.wordsArea != null },
            "paint that runs under the system's bars" to { it.runsUnderSafeArea },
        )

        /** The names of the pieces in an art folder: its pictures without their extension. */
        fun art(folder: File): Set<String> =
            folder.listFiles().orEmpty().filter { it.extension == "png" }.map { it.nameWithoutExtension }.toSet()
    }
}
