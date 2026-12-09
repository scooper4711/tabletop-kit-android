package io.github.scooper4711.tabletopkit.skins

/** One thing a face draws: a piece, a color or a line. */
data class SkinLayer(
    val paint: Paint,
    val caps: Caps = Caps.NONE,
    /**
     * The piece's maximum scale, written as the most points tall its whole height is drawn. In a taller view its
     * corners stop growing and its middle takes the rest.
     */
    val tallest: Double = Double.POSITIVE_INFINITY,
    val middle: Middle = Middle.STRETCHED,
    val reach: Reach = Reach.NONE,
    /** The shape of the view it draws in. What it draws outside is cut off; its reach is too. */
    val cut: SkinShape = SkinShape.RECTANGLE,
    /** How bright the color of a tinted layer or an outline is, as a factor of it. */
    val shade: Double = 1.0,
) {
    /** What is drawn. */
    sealed interface Paint {
        /** A piece as the pack painted it. */
        data class Piece(val name: String) : Paint

        /** A shading piece, always in the same color. */
        data class Shaded(val name: String, val color: HexColor) : Paint

        /** A shading piece in the color the view asks for, or in this one when it asks for none. */
        data class Tinted(val name: String, val standard: HexColor) : Paint

        data class Color(val color: HexColor, val opacity: Double) : Paint

        /** A line this many points thick along the bottom. */
        data class Line(val color: HexColor, val thickness: Double) : Paint

        /** A line this many points thick around the layer's shape, in the color the view asks for, or in this one. */
        data class TintedOutline(val standard: HexColor, val thickness: Double) : Paint

        /** The same, always in the same color. */
        data class Outline(val color: HexColor, val thickness: Double) : Paint
    }

    /** How a piece fills what its corners leave. */
    enum class Middle(val rawName: String) {
        STRETCHED("stretched"),

        /** Repeated at its own proportions: for a panel of any height. */
        TILED("tiled"),

        /** No corners kept: the whole piece, scaled to cover the view, with what sticks out cut off. */
        COVERING("covering"),
    }

    /** The parts of a piece's edges that keep their proportions, as fractions of its short side. */
    data class Caps(val horizontal: Double, val vertical: Double) {
        companion object {
            val NONE = Caps(0.0, 0.0)
        }
    }

    /** How far a layer reaches past its view, as fractions of the view's height. It takes no space. */
    data class Reach(val top: Double, val bottom: Double, val sides: Double) {
        companion object {
            val NONE = Reach(0.0, 0.0, 0.0)
        }
    }

    /** The name of the piece it draws: none or one. */
    val pieces: List<String>
        get() = when (paint) {
            is Paint.Piece -> listOf(paint.name)
            is Paint.Shaded -> listOf(paint.name)
            is Paint.Tinted -> listOf(paint.name)
            is Paint.Color, is Paint.Line, is Paint.Outline, is Paint.TintedOutline -> emptyList()
        }
}
