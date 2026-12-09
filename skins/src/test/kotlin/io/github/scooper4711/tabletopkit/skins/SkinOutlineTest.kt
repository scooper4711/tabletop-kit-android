package io.github.scooper4711.tabletopkit.skins

import kotlin.test.Test
import kotlin.test.assertEquals

class SkinOutlineTest {
    @Test
    fun aRectangleHasItsFourCorners() {
        assertEquals(points(0 to 0, 10 to 0, 10 to 5, 0 to 5), corners(SkinShape.RECTANGLE, 10, 5))
    }

    @Test
    fun aCircleHasNone() {
        assertEquals(emptyList(), corners(SkinShape.CIRCLE, 10, 10))
    }

    @Test
    fun aBannerNarrowsAtTheBottomByAFifthOfItsHeight() {
        assertEquals(points(0 to 0, 100 to 0, 98 to 10, 2 to 10), corners(SkinShape.BANNER, 100, 10))
    }

    @Test
    fun aPlatePointsAtItsSides() {
        val expected = points(0 to 10, 6 to 0, 94 to 0, 100 to 10, 94 to 20, 6 to 20)
        assertEquals(expected, corners(SkinShape.PLATE, 100, 20))
    }

    @Test
    fun aNarrowPlateKeepsItsPointsWithinItsWidth() {
        assertEquals(points(0 to 50, 4 to 0, 6 to 0, 10 to 50, 6 to 100, 4 to 100), corners(SkinShape.PLATE, 10, 100))
    }

    @Test
    fun aHexagonMovedInPointsAtItsTopAndBottom() {
        val corners = SkinOutline.corners(SkinShape.HEXAGON, SkinRect(0.0, 0.0, 12.0, 22.0), inset = 1.0)
        assertEquals(points(6 to 1, 11 to 6, 11 to 16, 6 to 21, 1 to 16, 1 to 6), corners)
    }

    private fun corners(shape: SkinShape, width: Int, height: Int) =
        SkinOutline.corners(shape, SkinRect(0.0, 0.0, width.toDouble(), height.toDouble()))

    private fun points(vararg points: Pair<Int, Int>) =
        points.map { SkinPoint(it.first.toDouble(), it.second.toDouble()) }
}
