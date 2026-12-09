package io.github.scooper4711.tabletopkit.skins.compose

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.scooper4711.tabletopkit.skins.SkinFace
import io.github.scooper4711.tabletopkit.skins.SkinId
import io.github.scooper4711.tabletopkit.skins.SkinSlot
import io.github.scooper4711.tabletopkit.skins.SkinStyle
import io.github.scooper4711.tabletopkit.skins.SkinTable
import io.github.scooper4711.tabletopkit.skins.outlined

/** A skin's table and the pictures to draw it with. */
class Skin(val table: SkinTable, val pictures: SkinPictures?) {
    val id: SkinId get() = table.id

    /** A slot's face; null where the skin leaves the slot to the app's own drawing, as everywhere in Flat. */
    fun face(slot: SkinSlot): SkinFace? = table.faces[slot]

    /** The skin with every painted face outlined, for a device that asks for more contrast. */
    fun outlined(): Skin = Skin(table.outlined(), pictures)

    companion object {
        /** The app's own look. */
        val FLAT = Skin(SkinTable.FLAT, null)
    }
}

/** The skin the screens wear: Flat unless the app sets one. */
val LocalSkin = staticCompositionLocalOf { Skin.FLAT }

/** What a Style menu offers and does. It shows only when a painted skin's art is all there. */
class StylePicker(val isOffered: Boolean, val chosen: SkinStyle, val choose: (SkinStyle) -> Unit)

/** The Style menu's state, for whichever screen holds the menu. */
val LocalStylePicker = staticCompositionLocalOf { StylePicker(false, SkinStyle.FLAT) {} }
