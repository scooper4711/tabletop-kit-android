package io.github.scooper4711.tabletopkit.skins

import kotlin.math.pow

/** How well one color reads on another. */
object Contrast {
    /** What text needs to be readable (WCAG AA). */
    const val READABLE = 4.5

    private val weights = listOf(0.2126, 0.7152, 0.0722)

    /** WCAG's contrast ratio of two colors, from 1 (the same) to 21 (black on white), in either order. */
    fun ratio(first: HexColor, second: HexColor): Double {
        val lights = listOf(luminance(first), luminance(second)).sorted()
        return (lights[1] + 0.05) / (lights[0] + 0.05)
    }

    /** WCAG's relative luminance, from 0 (black) to 1 (white). */
    fun luminance(color: HexColor): Double =
        weights.zip(color.components).fold(0.0) { sum, (weight, component) -> sum + weight * linear(component) }

    private fun linear(component: Double): Double =
        if (component <= 0.04045) component / 12.92 else ((component + 0.055) / 1.055).pow(2.4)
}
