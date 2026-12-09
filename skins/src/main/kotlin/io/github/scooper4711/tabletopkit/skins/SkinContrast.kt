package io.github.scooper4711.tabletopkit.skins

/**
 * The table for a device that asks for more contrast: every painted face outlined in its ink, but the background,
 * which fills the screen and has no edge to tell apart.
 */
fun SkinTable.outlined(): SkinTable =
    copy(faces = faces.mapValues { (slot, face) -> if (slot == SkinSlot.BACKGROUND) face else face.outlined() })

/**
 * The face with a line around it in its ink, as the kit's `SkinOutline` draws with Increase Contrast: around the
 * shape its content is cut to, or else the one its plate is. A face that paints nothing has no edge to show.
 */
private fun SkinFace.outlined(): SkinFace {
    val plate = layers.firstOrNull() ?: return this
    val shown = if (shape == SkinShape.RECTANGLE) plate.cut else shape
    val line = SkinLayer(SkinLayer.Paint.Outline(ink.primary, thickness = 1.0), cut = shown)
    return copy(front = front + line)
}
