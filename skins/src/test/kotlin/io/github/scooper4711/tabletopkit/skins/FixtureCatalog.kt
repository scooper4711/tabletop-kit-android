package io.github.scooper4711.tabletopkit.skins

/** What `skin-format.json` says, written out so that every value the reader takes is asserted. */
object FixtureCatalog {
    private fun color(value: Int) = HexColor(value)

    private fun only(value: Int) = SkinInk(color(value), color(value), color(value))

    private fun layer(paint: SkinLayer.Paint) = SkinLayer(paint)

    private val chip = SkinFace(
        layers = listOf(
            layer(SkinLayer.Paint.TintedOutline(color(0x778899), 2.0)),
            layer(SkinLayer.Paint.Outline(color(0x99AABB), 3.0)),
        ),
        ground = color(0x778899),
        ink = only(0x000000),
        frame = SkinFrame(SkinFrame.Edge.None, SkinFrame.Edge.None),
    )

    private val panel = SkinFace(
        layers = listOf(
            layer(SkinLayer.Paint.Color(color(0x112233), 0.5)),
            layer(SkinLayer.Paint.Line(color(0x445566), 1.5)),
        ),
        ground = color(0x112233),
        ink = only(0xFFFFFF),
        frame = SkinFrame(
            edge = SkinFrame.Edge.Rails("fixture-rail", isUpright = true, thickness = 12.0),
            narrowEdge = SkinFrame.Edge.None,
            corners = SkinFrame.Corners.StudsInside("fixture-stud-inside"),
            cornerSize = SkinSize(10.0, 10.0),
        ),
        shape = SkinShape.BANNER,
    )

    private val rowLayer = SkinLayer(
        paint = SkinLayer.Paint.Tinted("fixture-row", color(0x5A1312)),
        caps = SkinLayer.Caps(horizontal = 0.3, vertical = 0.25),
        tallest = 80.0,
        middle = SkinLayer.Middle.TILED,
        reach = SkinLayer.Reach(top = 0.1, bottom = 0.2, sides = 0.3),
        cut = SkinShape.HEXAGON,
        shade = 1.5,
    )

    private val rowFront = SkinLayer(
        paint = SkinLayer.Paint.Piece("fixture-front"),
        middle = SkinLayer.Middle.COVERING,
        cut = SkinShape.CIRCLE,
        shade = 0.8,
    )

    private val rowFrame = SkinFrame(
        edge = SkinFrame.Edge.Ring(
            SkinLayer(SkinLayer.Paint.Shaded("fixture-ring", color(0x223344)), SkinLayer.Caps(0.2, 0.2)),
        ),
        narrowEdge = SkinFrame.Edge.Outline(color(0xDDBC75), 2.0),
        corners = SkinFrame.Corners.Studs("fixture-stud"),
        cornerSize = SkinSize(width = 24.0, height = 20.0),
        reach = 6.0,
        inset = 18.0,
        narrowInset = 10.0,
    )

    private val parchmentRow = SkinFace(
        layers = listOf(rowLayer),
        ground = color(0x5A1312),
        ink = SkinInk(color(0xFFF4DC), color(0xDCC8AA), color(0xDDBC75)),
        front = listOf(rowFront),
        frame = rowFrame,
        otherInks = listOf(only(0x1C1006), only(0xFFFFFF), only(0x000000)),
        shape = SkinShape.PLATE,
        contentOffset = 3.0,
        wordsArea = SkinRect(x = 17.0, y = 10.0, width = 84.0, height = 96.0),
        isTextShadowed = true,
        runsUnderSafeArea = true,
    )

    private fun starshipFace(piece: String, frame: SkinFrame) = SkinFace(
        layers = listOf(layer(SkinLayer.Paint.Piece(piece))),
        ground = color(0x0A2A3A),
        ink = only(0xE0F8FF),
        frame = frame,
    )

    private val appSlot = starshipFace(
        "fixture-app",
        SkinFrame(
            edge = SkinFrame.Edge.Outline(color(0x3C9DAC), 1.0),
            narrowEdge = SkinFrame.Edge.None,
            corners = SkinFrame.Corners.Each(listOf("fixture-tl", "fixture-tr", "fixture-bl", "fixture-br")),
            cornerSize = SkinSize(width = 12.0, height = 14.0),
        ),
    )

    private val starshipRow = starshipFace(
        "fixture-plate",
        SkinFrame(
            edge = SkinFrame.Edge.None,
            narrowEdge = SkinFrame.Edge.None,
            corners = SkinFrame.Corners.Mirrored("fixture-bracket"),
            cornerSize = SkinSize(16.0, 16.0),
        ),
    )

    val catalog = SkinCatalog(
        tables = mapOf(
            SkinId.PARCHMENT to SkinTable(
                SkinId.PARCHMENT,
                mapOf(SkinSlot("chip") to chip, SkinSlot("panel") to panel, SkinSlot("row") to parchmentRow),
            ),
            SkinId.STARSHIP to SkinTable(
                SkinId.STARSHIP,
                mapOf(SkinSlot("fixtureAppSlot") to appSlot, SkinSlot("row") to starshipRow),
            ),
        ),
        extraPieces = setOf("fixture-icon"),
        extraPiecesBySkin = mapOf(SkinId.STARSHIP to setOf("fixture-starship-icon")),
    )
}
