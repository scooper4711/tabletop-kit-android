package io.github.scooper4711.tabletopkit.skins.compose

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.scooper4711.tabletopkit.skins.HexColor
import io.github.scooper4711.tabletopkit.skins.SkinShading
import java.io.IOException

/**
 * The skins' pieces in the app's assets, as `skins/<name>.png`: the kit's `SkinArt`. Each piece is decoded once
 * and each tinted copy made once; the tinted ones are kept to about 32 MB.
 */
class SkinPictures(private val assets: AssetManager) {
    /** The names of the pieces that are there. */
    val names: Set<String> by lazy {
        assets.list(FOLDER).orEmpty().filter { it.endsWith(PNG) }.map { it.removeSuffix(PNG) }.toSet()
    }

    /** Each piece read, missing ones as null, so a missing piece is looked for once. */
    private val pieces = mutableMapOf<String, ImageBitmap?>()

    private val tinted = object : LruCache<String, ImageBitmap>(TINTED_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    /** A piece; null when it is missing or can't be read. */
    fun piece(name: String): ImageBitmap? {
        if (name in pieces) return pieces[name]
        return decoded(name)?.asImageBitmap().also { pieces[name] = it }
    }

    /** A shading piece in a color; null when the piece is missing. */
    fun tinted(name: String, color: HexColor): ImageBitmap? {
        val key = "$name#${color.hexString}"
        tinted.get(key)?.let { return it }
        val shading = decoded(name) ?: return null
        val pixels = IntArray(shading.width * shading.height)
        shading.getPixels(pixels, 0, shading.width, 0, 0, shading.width, shading.height)
        val colored = Bitmap.createBitmap(
            SkinShading.tinted(pixels, color), shading.width, shading.height, Bitmap.Config.ARGB_8888,
        ).asImageBitmap()
        tinted.put(key, colored)
        return colored
    }

    private fun decoded(name: String): Bitmap? = try {
        assets.open("$FOLDER/$name$PNG").use(BitmapFactory::decodeStream)
    } catch (_: IOException) {
        null
    }

    private companion object {
        const val FOLDER = "skins"
        const val PNG = ".png"
        const val TINTED_BYTES = 32 shl 20
    }
}
