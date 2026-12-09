package io.github.scooper4711.tabletopkit.skins

// The layers and frames of the skins file, whose paints, edges and corners say their kind.

internal fun shape(node: SkinDataNode): SkinShape = node.oneOf(SkinShape.entries) { it.rawName }

internal fun layer(node: SkinDataNode): SkinLayer = node.record {
    SkinLayer(
        paint = paint(this["paint"]),
        caps = this["caps"].record { SkinLayer.Caps(this["horizontal"].number(), this["vertical"].number()) },
        tallest = this["tallest"].orNull { it.number() } ?: Double.POSITIVE_INFINITY,
        middle = this["middle"].oneOf(SkinLayer.Middle.entries) { it.rawName },
        reach = this["reach"].record {
            SkinLayer.Reach(this["top"].number(), this["bottom"].number(), this["sides"].number())
        },
        cut = shape(this["cut"]),
        shade = this["shade"].number(),
    )
}

private fun paint(node: SkinDataNode): SkinLayer.Paint = node.record {
    when (val kind = this["kind"].string()) {
        "piece" -> SkinLayer.Paint.Piece(this["piece"].string())
        "shaded" -> SkinLayer.Paint.Shaded(this["piece"].string(), this["color"].color())
        "tinted" -> SkinLayer.Paint.Tinted(this["piece"].string(), this["standard"].color())
        "color" -> SkinLayer.Paint.Color(this["color"].color(), this["opacity"].number())
        "line" -> SkinLayer.Paint.Line(this["color"].color(), this["thickness"].number())
        "tintedOutline" -> SkinLayer.Paint.TintedOutline(this["standard"].color(), this["thickness"].number())
        "outline" -> SkinLayer.Paint.Outline(this["color"].color(), this["thickness"].number())
        else -> node.fail("unknown kind of paint \"$kind\"")
    }
}

internal fun frame(node: SkinDataNode): SkinFrame = node.record {
    SkinFrame(
        edge = edge(this["edge"]),
        narrowEdge = edge(this["narrowEdge"]),
        corners = corners(this["corners"]),
        cornerSize = this["cornerSize"].record { SkinSize(this["width"].number(), this["height"].number()) },
        reach = this["reach"].number(),
        inset = this["inset"].number(),
        narrowInset = this["narrowInset"].number(),
    )
}

private fun edge(node: SkinDataNode): SkinFrame.Edge = node.record {
    when (val kind = this["kind"].string()) {
        "none" -> SkinFrame.Edge.None
        "ring" -> SkinFrame.Edge.Ring(layer(this["layer"]))
        "rails" -> SkinFrame.Edge.Rails(
            this["piece"].string(), this["isUpright"].boolean(), this["thickness"].number(),
        )
        "outline" -> SkinFrame.Edge.Outline(this["color"].color(), this["thickness"].number())
        else -> node.fail("unknown kind of edge \"$kind\"")
    }
}

private fun corners(node: SkinDataNode): SkinFrame.Corners = node.record {
    when (val kind = this["kind"].string()) {
        "none" -> SkinFrame.Corners.None
        "studs" -> SkinFrame.Corners.Studs(this["piece"].string())
        "studsInside" -> SkinFrame.Corners.StudsInside(this["piece"].string())
        "mirrored" -> SkinFrame.Corners.Mirrored(this["piece"].string())
        "each" -> SkinFrame.Corners.Each(fourPieces(this["pieces"]))
        else -> node.fail("unknown kind of corners \"$kind\"")
    }
}

private fun fourPieces(node: SkinDataNode): List<String> {
    val names = node.list { it.string() }
    return names.takeIf { it.size == 4 } ?: node.fail("expected four pieces, found ${names.size}")
}
