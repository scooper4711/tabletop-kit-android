package io.github.scooper4711.tabletopkit.skins

import kotlin.test.Test
import kotlin.test.assertEquals

class SkinShadingTest {
    private val color = HexColor(0x40C0FF)

    @Test
    fun blackShadingDarkensAndKeepsItsAlpha() {
        // Red below the middle goes to black; green and blue above it keep what is over twice the middle.
        assertEquals(listOf(0x800081FF.toInt()), tinted(0x80000000.toInt()))
    }

    @Test
    fun whiteShadingLifts() {
        assertEquals(listOf(0x0080FFFF), tinted(0x00FFFFFF))
    }

    @Test
    fun midGrayLeavesTheColor() {
        assertEquals(listOf(0xFF40C0FF.toInt()), tinted(0xFF808080.toInt()))
    }

    private fun tinted(pixel: Int) = SkinShading.tinted(intArrayOf(pixel), color).toList()
}
