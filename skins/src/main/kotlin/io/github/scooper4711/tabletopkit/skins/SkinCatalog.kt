package io.github.scooper4711.tabletopkit.skins

/** A place a skin paints, by the name the kit or the app gives it. */
@JvmInline
value class SkinSlot(val rawName: String) {
    /** The slots the kit's own tables name, of those an app here draws. An app adds its own beside them. */
    companion object {
        val BACKGROUND = SkinSlot("background")
        val PANEL = SkinSlot("panel")
        val POPOVER = SkinSlot("popover")
        val LEVEL = SkinSlot("level")
        val BANNER_ROW = SkinSlot("bannerRow")
        val BANNER_ROW_SELECTED = SkinSlot("bannerRowSelected")
    }
}

/** A skin's faces: which pieces go where. */
data class SkinTable(val id: SkinId, val faces: Map<SkinSlot, SkinFace>) {
    /** The names of the pieces its faces draw. */
    val pieces: Set<String> get() = faces.values.flatMap { it.pieces }.toSet()

    companion object {
        /** No faces: every screen draws the app's own look. */
        val FLAT = SkinTable(SkinId.FLAT, emptyMap())
    }
}

/**
 * The app's skins and the extra pieces it needs. The art is given as the names of the pieces that are there.
 */
data class SkinCatalog(
    /** The painted skins' tables. */
    val tables: Map<SkinId, SkinTable>,
    /** The names of pieces drawn outside the tables in every skin, such as icons. */
    val extraPieces: Set<String> = emptySet(),
    /** Those drawn in one skin only, which the other doesn't need. */
    val extraPiecesBySkin: Map<SkinId, Set<String>> = emptyMap(),
) {
    /** The pieces a skin lacks, by name: why the app is Flat when Painted is chosen. */
    fun missingPieces(id: SkinId, art: Set<String>): List<String> {
        val table = tables[id] ?: return emptyList()
        val needed = table.pieces + extraPieces + extraPiecesBySkin[id].orEmpty()
        return (needed - art).sorted()
    }

    /** The painted skins that can be used: a skin is whole or it isn't used. */
    fun completeSkins(art: Set<String>): Set<SkinId> =
        tables.keys.filter { it != SkinId.FLAT && missingPieces(it, art).isEmpty() }.toSet()

    /** The table for a style and a game, flat when its art isn't complete. */
    fun table(style: SkinStyle, game: SkinGame, art: Set<String>): SkinTable {
        val id = SkinId.resolve(SkinRequest(style, game, completeSkins(art)))
        return tables[id] ?: SkinTable.FLAT
    }
}
