package io.github.scooper4711.tabletopkit.skins

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** The arithmetic ported by hand, against what the kit worked out. */
class SkinVectorTest {
    private val vectors = Json.parseToJsonElement(fixture("skin-vectors.json")).jsonObject

    @Test
    fun usesTheKitsConstants() {
        val constants = vectors.getValue("constants").jsonObject
        assertEquals(constants.number("readable"), Contrast.READABLE)
        assertEquals(constants.number("narrowWidth"), SkinFrame.NARROW_WIDTH)
    }

    @Test
    fun measuresContrastAsTheKitDoes() {
        for (case in cases("contrast", 49)) {
            val ratio = Contrast.ratio(case.color("first"), case.color("second"))
            assertEquals(case.number("ratio"), ratio, absoluteTolerance = 1e-6, message = case.toString())
        }
    }

    @Test
    fun scalesColorsAsTheKitDoes() {
        for (case in cases("scaled", 35)) {
            val scaled = case.color("color").scaled(case.number("factor"))
            assertEquals(case.color("result").hexString, scaled.hexString, case.toString())
        }
    }

    @Test
    fun tintsAFaceAsTheKitDoes() {
        val catalog = SkinData.read(fixture("skin-format.json"))
        for (case in cases("tints", 8)) {
            val table = catalog.tables.getValue(SkinId.entries.first { it.rawName == case.text("skin") })
            val face = table.faces.getValue(SkinSlot(case.text("slot")))
            val tint = if (case["tint"] is JsonNull) SkinTint.Standard else SkinTint.Color(case.color("tint"))
            val ink = case.getValue("ink").jsonObject
            val expected = SkinInk(ink.color("primary"), ink.color("secondary"), ink.color("accent"))
            assertEquals(case.color("ground"), face.ground(tint), case.toString())
            assertEquals(expected, face.ink(tint), case.toString())
            assertEquals(case.number("contrast"), face.leastContrast(tint), absoluteTolerance = 1e-6)
        }
    }

    @Test
    fun slicesPiecesAsTheKitDoes() {
        for (case in cases("slices", 48)) {
            val caps = case.getValue("caps").jsonObject
            val layer = SkinLayer(
                paint = SkinLayer.Paint.Piece("piece"),
                caps = SkinLayer.Caps(caps.number("horizontal"), caps.number("vertical")),
                tallest = if (case["tallest"] is JsonNull) Double.POSITIVE_INFINITY else case.number("tallest"),
            )
            val slice = SkinSlice.of(case.size("piece"), case.size("view"), layer)
            assertEquals(SkinSlice(case.number("scale"), case.size("capsInPoints")), slice, case.toString())
        }
    }

    private fun cases(name: String, count: Int): List<JsonObject> {
        val cases = vectors.getValue(name).jsonArray.map(JsonElement::jsonObject)
        assertEquals(count, cases.size, "cases of $name")
        return cases
    }

    private fun JsonObject.number(key: String) = getValue(key).jsonPrimitive.double

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun JsonObject.color(key: String) = checkNotNull(HexColor.parse(text(key)))

    private fun JsonObject.size(key: String): SkinSize {
        val size = getValue(key).jsonObject
        return SkinSize(size.number("width"), size.number("height"))
    }
}
