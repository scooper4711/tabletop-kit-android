package io.github.scooper4711.tabletopkit.skins

/** A width and a height, in points or in a piece's pixels. */
data class SkinSize(val width: Double, val height: Double) {
    companion object {
        val ZERO = SkinSize(0.0, 0.0)
    }
}

/** A rectangle in points, from its top left corner. */
data class SkinRect(val x: Double, val y: Double, val width: Double, val height: Double)

/** The shape a face cuts its content to. */
enum class SkinShape(val rawName: String) {
    RECTANGLE("rectangle"),
    CIRCLE("circle"),

    /** Points at the top and bottom. */
    HEXAGON("hexagon"),

    /** Points at the sides, as far out as a third of its height or a little less. */
    PLATE("plate"),

    /** Narrower at the bottom. */
    BANNER("banner"),
}
