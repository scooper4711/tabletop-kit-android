package io.github.scooper4711.tabletopkit.skins

/**
 * Recolors a shading piece, as the kit's `ArtShading.tinted` does: the color where the shading is mid gray, darker
 * where it is darker and lifted toward white where it is lighter. Alpha is kept.
 */
object SkinShading {
    /** The pixels of a shading, as unpremultiplied ARGB, in [color]. */
    fun tinted(shading: IntArray, color: HexColor): IntArray {
        val (red, green, blue) = color.components
        return IntArray(shading.size) { index ->
            val pixel = shading[index]
            (pixel and ALPHA) or
                (channel(red, pixel shr 16) shl 16) or
                (channel(green, pixel shr 8) shl 8) or
                channel(blue, pixel)
        }
    }

    /** One channel of the shading, laid over the color's in overlay, as 0 to 255. */
    private fun channel(base: Double, shading: Int): Int {
        val shade = (shading and 0xFF) / 255.0
        val value = if (base < 0.5) 2 * base * shade else 1 - 2 * (1 - base) * (1 - shade)
        return Math.round(value * 255).toInt().coerceIn(0, 255)
    }

    private const val ALPHA = 0xFF shl 24
}
