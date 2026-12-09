package io.github.scooper4711.tabletopkit.skins

/** What is drawn along a face's edges. Its corners keep their size whatever the view's, and it takes no space. */
data class SkinFrame(
    val edge: Edge,
    /** The whole, thin outline of a narrow panel, without corners. */
    val narrowEdge: Edge,
    val corners: Corners = Corners.None,
    val cornerSize: SkinSize = SkinSize.ZERO,
    /** How far the frame reaches past a wide view. A narrow one's doesn't. */
    val reach: Double = 0.0,
    /** The room an app leaves inside it. */
    val inset: Double = 20.0,
    val narrowInset: Double = 14.0,
) {
    /** How the edges are made. */
    sealed interface Edge {
        /** Nothing between the corners. */
        data object None : Edge

        /** One piece around everything. */
        data class Ring(val layer: SkinLayer) : Edge

        /** A rail along each edge, from a piece drawn upright or lying, repeated at this thickness. */
        data class Rails(val name: String, val isUpright: Boolean, val thickness: Double) : Edge

        /** A line around everything. */
        data class Outline(val color: HexColor, val thickness: Double) : Edge

        /** The names of the pieces it draws. */
        val pieces: List<String>
            get() = when (this) {
                is Ring -> layer.pieces
                is Rails -> listOf(name)
                is None, is Outline -> emptyList()
            }
    }

    /** What is on the corners. */
    sealed interface Corners {
        data object None : Corners

        /** The same piece on each, centered where the rails cross. */
        data class Studs(val name: String) : Corners

        /** The same piece on each, inside the rails: for a screen without room around the edge. */
        data class StudsInside(val name: String) : Corners

        /** The top right corner's piece, mirrored for the others. */
        data class Mirrored(val name: String) : Corners

        /** Top left, top right, bottom left, bottom right. */
        data class Each(val names: List<String>) : Corners

        /** The names of the pieces they draw. */
        val pieces: List<String>
            get() = when (this) {
                is None -> emptyList()
                is Studs -> listOf(name)
                is StudsInside -> listOf(name)
                is Mirrored -> listOf(name)
                is Each -> names
            }
    }

    /** The names of the pieces it draws, in either form. */
    val pieces: List<String> get() = edge.pieces + narrowEdge.pieces + corners.pieces

    /** The frame as a view of this width shows it. */
    fun form(width: Double): SkinFrame =
        if (width < NARROW_WIDTH) SkinFrame(narrowEdge, narrowEdge, inset = narrowInset) else this

    companion object {
        /** A panel narrower than this has the thin outline. */
        const val NARROW_WIDTH = 480.0
    }
}
