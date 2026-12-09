package io.github.scooper4711.tabletopkit.skins

/** The user's choice of look. */
enum class SkinStyle {
    PAINTED,
    FLAT,
}

/** A look the app can wear. */
enum class SkinId(val rawName: String) {
    /** The app's own look, without art. */
    FLAT("flat"),

    /** Rexard's Fantasy GUI, for Pathfinder. */
    PARCHMENT("parchment"),

    /** Rexard's Space Depot UI, for Starfinder. */
    STARSHIP("starship");

    companion object {
        /** The skin a request gets: flat when asked for or when the art isn't complete, else the game's. */
        fun resolve(request: SkinRequest): SkinId {
            val painted = request.style == SkinStyle.PAINTED && request.game.skin in request.completeSkins
            return if (painted) request.game.skin else FLAT
        }
    }
}

/** The game a screen shows, which picks the painted skin. */
enum class SkinGame(val skin: SkinId) {
    PATHFINDER(SkinId.PARCHMENT),
    STARFINDER(SkinId.STARSHIP),
}

/** What decides a skin. */
data class SkinRequest(
    val style: SkinStyle,
    val game: SkinGame,
    /** The painted skins whose art is all there. */
    val completeSkins: Set<SkinId>,
)
