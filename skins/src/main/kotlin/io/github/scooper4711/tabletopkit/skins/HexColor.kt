package io.github.scooper4711.tabletopkit.skins

import kotlin.math.max
import kotlin.math.min

/** An opaque sRGB color written as 0xRRGGBB. */
@JvmInline
value class HexColor(val value: Int) {
    init {
        require(value in 0..0xFFFFFF) { "Making a color: $value is not 0xRRGGBB" }
    }

    /** Red, green and blue, each from 0 to 1. */
    val components: List<Double> get() = listOf(16, 8, 0).map { ((value shr it) and 0xFF) / 255.0 }

    /** `#RRGGBB`, upper case. */
    val hexString: String get() = "#" + value.toString(16).uppercase().padStart(6, '0')

    /**
     * The color darker or brighter: each channel multiplied. Brightening stops before its hue and the shading over it
     * are lost in white, and a color brighter than that stays as it is.
     */
    fun scaled(factor: Double): HexColor {
        val brightest = max(components.max(), 0.001)
        val limited = min(max(factor, 0.0), max(1.0, 0.9 / brightest))
        // Math.round, not kotlin.math.round: halves go up, as in the kit.
        return HexColor(components.fold(0) { color, component ->
            (color shl 8) or Math.round(min(component * limited, 1.0) * 255).toInt()
        })
    }

    companion object {
        private val written = Regex("#[0-9A-F]{6}")

        /** The color written as `#RRGGBB` in upper case, or null for any other text. */
        fun parse(text: String): HexColor? =
            if (written.matches(text)) HexColor(text.drop(1).toInt(16)) else null
    }
}
