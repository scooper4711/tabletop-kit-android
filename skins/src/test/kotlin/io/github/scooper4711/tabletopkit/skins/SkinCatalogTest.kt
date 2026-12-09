package io.github.scooper4711.tabletopkit.skins

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SkinCatalogTest {
    private val catalog = FixtureCatalog.catalog
    private val parchmentArt = catalog.tables.getValue(SkinId.PARCHMENT).pieces + "fixture-icon"
    private val allArt = parchmentArt + catalog.tables.getValue(SkinId.STARSHIP).pieces + "fixture-starship-icon"

    @Test
    fun namesThePiecesOfEveryPartOfAFace() {
        val expected = setOf(
            "fixture-rail", "fixture-stud-inside", "fixture-row", "fixture-front", "fixture-ring", "fixture-stud",
        )
        assertEquals(expected, catalog.tables.getValue(SkinId.PARCHMENT).pieces)
        val starship = setOf(
            "fixture-app", "fixture-tl", "fixture-tr", "fixture-bl", "fixture-br", "fixture-plate", "fixture-bracket",
        )
        assertEquals(starship, catalog.tables.getValue(SkinId.STARSHIP).pieces)
    }

    @Test
    fun saysWhichPiecesASkinLacks() {
        val art = allArt - "fixture-row" - "fixture-icon"
        assertEquals(listOf("fixture-icon", "fixture-row"), catalog.missingPieces(SkinId.PARCHMENT, art))
        assertEquals(listOf("fixture-icon"), catalog.missingPieces(SkinId.STARSHIP, art))
        assertEquals(emptyList(), catalog.missingPieces(SkinId.FLAT, art))
    }

    @Test
    fun countsASkinCompleteOnlyWithItsOwnExtras() {
        assertEquals(setOf(SkinId.PARCHMENT), catalog.completeSkins(parchmentArt))
        assertEquals(setOf(SkinId.PARCHMENT, SkinId.STARSHIP), catalog.completeSkins(allArt))
        assertEquals(emptySet(), SkinCatalog(emptyMap()).completeSkins(allArt))
    }

    @Test
    fun givesTheGamesSkinOnlyWhenPaintedAndComplete() {
        assertEquals(SkinId.PARCHMENT, catalog.table(SkinStyle.PAINTED, SkinGame.PATHFINDER, allArt).id)
        assertEquals(SkinId.STARSHIP, catalog.table(SkinStyle.PAINTED, SkinGame.STARFINDER, allArt).id)
        assertEquals(SkinTable.FLAT, catalog.table(SkinStyle.FLAT, SkinGame.PATHFINDER, allArt))
        assertEquals(SkinTable.FLAT, catalog.table(SkinStyle.PAINTED, SkinGame.STARFINDER, parchmentArt))
    }

    @Test
    fun showsANarrowViewTheThinFrame() {
        val frame = checkNotNull(catalog.tables.getValue(SkinId.PARCHMENT).faces.getValue(SkinSlot("row")).frame)
        assertEquals(frame, frame.form(SkinFrame.NARROW_WIDTH))
        val narrow = SkinFrame(frame.narrowEdge, frame.narrowEdge, inset = 10.0)
        assertEquals(narrow, frame.form(SkinFrame.NARROW_WIDTH - 1))
    }

    @Test
    fun tellsLightInkFromDark() {
        val faces = catalog.tables.getValue(SkinId.PARCHMENT).faces
        assertTrue(faces.getValue(SkinSlot("panel")).isDark)
        assertFalse(faces.getValue(SkinSlot("chip")).isDark)
    }

    @Test
    fun keepsItsOwnGroundWhenNothingIsTinted() {
        val panel = catalog.tables.getValue(SkinId.PARCHMENT).faces.getValue(SkinSlot("panel"))
        assertEquals(panel.ground, panel.ground(SkinTint.Color(HexColor(0xFF0000))))
    }

    @Test
    fun takesTheInkThatReadsBestWhenNoneReadsWell() {
        val gray = HexColor(0x777777)
        val faint = SkinInk(HexColor(0x888888), HexColor(0x888888), HexColor(0x888888))
        val better = SkinInk(HexColor(0xBBBBBB), HexColor(0xBBBBBB), HexColor(0xBBBBBB))
        val face = SkinFace(emptyList(), ground = gray, ink = faint, otherInks = listOf(better))
        assertEquals(better, face.ink(SkinTint.Standard))
    }

    @Test
    fun refusesAColorOutsideItsRange() {
        assertFailsWith<IllegalArgumentException> { HexColor(0x1000000) }
    }
}
