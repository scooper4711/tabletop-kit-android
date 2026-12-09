package io.github.scooper4711.tabletopkit.skins

/** The colors of text on a face. */
data class SkinInk(
    val primary: HexColor,
    val secondary: HexColor,
    /** Links and other text to tap. */
    val accent: HexColor,
) {
    val all: List<HexColor> get() = listOf(primary, secondary, accent)
}

/** The color a view asks a tintable face for. */
sealed interface SkinTint {
    /** The face's own. */
    data object Standard : SkinTint

    data class Color(val color: HexColor) : SkinTint
}

/** How a slot is painted in one skin. */
data class SkinFace(
    /** Drawn behind the content, the first at the back. */
    val layers: List<SkinLayer>,
    /** The color text sits on: the mean color of what the layers paint, before any tint. */
    val ground: HexColor,
    val ink: SkinInk,
    /** Drawn over the content: a portrait's frame. */
    val front: List<SkinLayer> = emptyList(),
    /** Drawn along the edges, over the layers and under nothing: an edge takes no space. */
    val frame: SkinFrame? = null,
    /** The inks for tints that [ink] doesn't read on. */
    val otherInks: List<SkinInk> = emptyList(),
    val shape: SkinShape = SkinShape.RECTANGLE,
    /** How far above its middle a level's or a standing's words are. */
    val contentOffset: Double = 0.0,
    /**
     * Where a standing's symbol and words go, in its 118 by 142 points, stacked from the top. Null centers them on the
     * whole face, 17 points in from its sides.
     */
    val wordsArea: SkinRect? = null,
    /** Whether text gets a thin dark shadow. */
    val isTextShadowed: Boolean = false,
    /** Whether what it paints runs on under the system's bars when it lies at the screen's edge. */
    val runsUnderSafeArea: Boolean = false,
) {
    /** The names of the pieces it draws. */
    val pieces: List<String>
        get() = (layers + front).flatMap { it.pieces } + frame?.pieces.orEmpty()

    /** Whether its ink is light, so the system's own colors on it have to be the dark theme's. */
    val isDark: Boolean get() = Contrast.luminance(ink.primary) > Contrast.luminance(ground)

    /**
     * The color text sits on when a view asks for a tint. Shading is centered on the color, so the color stands for
     * the painted face.
     */
    fun ground(tint: SkinTint): HexColor {
        val shade = layers.firstOrNull { it.paint is SkinLayer.Paint.Tinted }?.shade
        return if (tint is SkinTint.Color && shade != null) tint.color.scaled(shade) else ground
    }

    /**
     * The ink for a tint: the first that is readable on it, the face's own before the others, else the one that reads
     * best.
     */
    fun ink(tint: SkinTint): SkinInk {
        val inks = listOf(ink) + otherInks
        return inks.firstOrNull { contrast(it, tint) >= Contrast.READABLE } ?: inks.maxBy { contrast(it, tint) }
    }

    /** The least contrast any of its inks has on it. Text needs [Contrast.READABLE]. */
    fun leastContrast(tint: SkinTint = SkinTint.Standard): Double = contrast(ink(tint), tint)

    private fun contrast(ink: SkinInk, tint: SkinTint): Double =
        ink.all.minOf { Contrast.ratio(it, ground(tint)) }
}
