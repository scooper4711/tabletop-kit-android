package io.github.scooper4711.tabletopkit.about

import android.content.res.AssetManager
import java.io.IOException

/** The licenses in an assets folder: a file each, named as its title. */
internal class Licenses(private val assets: AssetManager, private val folder: String) {
    /** The files' names, in order; none when the folder isn't there. */
    val files: List<String> = try {
        assets.list(folder).orEmpty().sorted()
    } catch (_: IOException) {
        emptyList()
    }

    /** A license's text; null when it can't be read. */
    fun text(file: String): String? = try {
        assets.open("$folder/$file").bufferedReader().use { it.readText() }
    } catch (_: IOException) {
        null
    }

    companion object {
        fun title(file: String): String = file.substringBeforeLast('.')
    }
}
