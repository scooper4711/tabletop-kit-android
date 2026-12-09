package io.github.scooper4711.tabletopkit.skins

import kotlin.test.Test
import kotlin.test.assertEquals

class SkinContrastTest {
    private val panel = FixtureCatalog.catalog.tables.getValue(SkinId.PARCHMENT).faces.getValue(SkinSlot("panel"))
    private val plate = SkinLayer(SkinLayer.Paint.Piece("plate"), cut = SkinShape.PLATE)

    private fun outlined(face: SkinFace): SkinFace =
        SkinTable(SkinId.PARCHMENT, mapOf(SkinSlot.PANEL to face)).outlined().faces.getValue(SkinSlot.PANEL)

    private fun line(face: SkinFace, shape: SkinShape) =
        SkinLayer(SkinLayer.Paint.Outline(face.ink.primary, thickness = 1.0), cut = shape)

    @Test
    fun outlinesAFaceInItsInkOverEverythingElse() {
        val face = panel.copy(layers = listOf(plate), shape = SkinShape.RECTANGLE)
        assertEquals(face.copy(front = face.front + line(face, SkinShape.PLATE)), outlined(face))
    }

    @Test
    fun followsTheShapeTheContentIsCutTo() {
        val face = panel.copy(layers = listOf(plate), shape = SkinShape.BANNER)
        assertEquals(line(face, SkinShape.BANNER), outlined(face).front.last())
    }

    @Test
    fun leavesTheScreensBackground() {
        val table = SkinTable(SkinId.PARCHMENT, mapOf(SkinSlot.BACKGROUND to panel.copy(layers = listOf(plate))))
        assertEquals(table, table.outlined())
    }

    @Test
    fun leavesAFaceThatPaintsNothing() {
        val face = panel.copy(layers = emptyList())
        assertEquals(face, outlined(face))
    }
}
