package io.github.scooper4711.tabletopkit.skins

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private const val ROW = "skins/parchment/faces/row"
private const val LAYER = "$ROW/layers/0"

class SkinDataTest {
    @Test
    fun readsEveryValueOfTheKitsFormatFixture() {
        assertEquals(FixtureCatalog.catalog, SkinData.read(fixture("skin-format.json")))
    }

    @Test
    fun refusesAnotherFormatBeforeLookingAtAnythingElse() {
        val newer = """{"format": 2, "something": "new"}"""
        assertRefused(newer, "/format", "unsupported format 2")
        assertRefused("""{"format": "1"}""", "/format", "unsupported format \"1\"")
        assertRefused("{}", "/format", "unsupported format (none)")
        assertRefused("[]", "/format", "unsupported format (none)")
    }

    @Test
    fun refusesTextThatIsNotJson() {
        assertRefused("{\"format\": 1", "", "not JSON")
    }

    @Test
    fun refusesAnUnknownKeyAtEveryDepth() {
        val records = listOf(
            "", "skins/parchment", ROW, "$ROW/ink", "$ROW/wordsArea", LAYER, "$LAYER/paint", "$LAYER/caps",
            "$LAYER/reach", "$ROW/frame", "$ROW/frame/cornerSize", "$ROW/frame/edge", "$ROW/frame/corners",
        )
        for (record in records) {
            val key = if (record.isEmpty()) "surprise" else "$record/surprise"
            val path = if (record.isEmpty()) "" else "/$record"
            assertRefused(editedFormat(key) { JsonPrimitive(1) }, path, "unknown key \"surprise\"")
        }
    }

    @Test
    fun refusesAMissingKey() {
        for (key in listOf("extraPieces", "$ROW/frame", "$ROW/wordsArea", "$LAYER/tallest", "$LAYER/paint/kind")) {
            val parent = key.substringBeforeLast("/", "")
            val path = if (parent.isEmpty()) "" else "/$parent"
            assertRefused(editedFormat(key) { null }, path, "missing key \"${key.substringAfterLast("/")}\"")
        }
    }

    @Test
    fun refusesAValueOfTheWrongType() {
        assertWrong("$ROW/ground", JsonPrimitive(5), "expected a string")
        assertWrong("$ROW/contentOffset", JsonPrimitive("3"), "expected a number")
        assertWrong("$ROW/isTextShadowed", JsonPrimitive("true"), "expected true or false")
        assertWrong("$ROW/isTextShadowed", JsonPrimitive(1), "expected true or false")
        assertWrong("$ROW/layers", JsonPrimitive(1), "expected a list")
        assertWrong("$ROW/ink", JsonPrimitive(1), "expected an object")
    }

    @Test
    fun refusesWhatIsNotANumberInJson() {
        for (literal in listOf("NaN", "Infinity", "0x1p3", "1d", "1e999")) {
            @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
            assertWrong("$ROW/contentOffset", JsonUnquotedLiteral(literal), "expected a number")
        }
    }

    @Test
    fun refusesNullWhereTheFormatHasNone() {
        assertWrong("$ROW/ground", JsonNull, "expected a string")
        assertWrong("$ROW/contentOffset", JsonNull, "expected a number")
        assertWrong("$ROW/isTextShadowed", JsonNull, "expected true or false")
        assertWrong("$ROW/layers", JsonNull, "expected a list")
        assertWrong("$ROW/ink", JsonNull, "expected an object")
    }

    @Test
    fun takesNullForNoFrame() {
        val catalog = SkinData.read(editedFormat("$ROW/frame") { JsonNull })
        assertEquals(null, catalog.tables.getValue(SkinId.PARCHMENT).faces.getValue(SkinSlot("row")).frame)
    }

    @Test
    fun refusesUnknownKindsShapesAndMiddles() {
        assertKind("$LAYER/paint", "unknown kind of paint \"glow\"")
        assertKind("$ROW/frame/edge", "unknown kind of edge \"glow\"")
        assertKind("$ROW/frame/corners", "unknown kind of corners \"glow\"")
        assertWrong("$ROW/shape", JsonPrimitive("star"), "unknown value \"star\"")
        assertWrong("$LAYER/cut", JsonPrimitive("star"), "unknown value \"star\"")
        assertWrong("$LAYER/middle", JsonPrimitive("mirrored"), "unknown value \"mirrored\"")
    }

    @Test
    fun refusesASkinThatIsNotPainted() {
        for (name in listOf("flat", "neon")) {
            val text = editedFormat("skins/$name") { editedSkin() }
            assertRefused(text, "/skins/$name", "unknown skin \"$name\"")
            val extras = editedFormat("extraPiecesBySkin/$name") { JsonArray(emptyList()) }
            assertRefused(extras, "/extraPiecesBySkin/$name", "unknown skin \"$name\"")
        }
    }

    @Test
    fun refusesAColorNotWrittenAsTheFormatDoes() {
        for (color in listOf("#5a1312", "5A1312", "#5A131", "#5A13122", "#GGGGGG", "red")) {
            assertWrong("$ROW/ground", JsonPrimitive(color), "expected a color as #RRGGBB in upper case")
        }
    }

    @Test
    fun refusesCornersWithoutFourPieces() {
        val path = "skins/starship/faces/fixtureAppSlot/frame/corners/pieces"
        val three = JsonArray(List(3) { JsonPrimitive("piece") })
        assertWrong(path, three, "expected four pieces, found 3")
    }

    @Test
    fun saysWhatItWasDoingInTheMessage() {
        val error = assertFailsWith<SkinDataException> { SkinData.read("[]") }
        assertTrue(error.message.orEmpty().startsWith("Reading skin data at /format: "))
    }

    private fun editedSkin(): JsonElement = kotlinx.serialization.json.JsonObject(
        mapOf("faces" to kotlinx.serialization.json.JsonObject(emptyMap())),
    )

    private fun assertKind(record: String, problem: String) {
        assertRefused(editedFormat("$record/kind") { JsonPrimitive("glow") }, "/$record", problem)
    }

    private fun assertWrong(key: String, value: JsonElement, problem: String) {
        assertRefused(editedFormat(key) { value }, "/$key", problem)
    }

    private fun assertRefused(text: String, path: String, problem: String) {
        val error = assertFailsWith<SkinDataException> { SkinData.read(text) }
        assertEquals(path to problem, error.path to error.problem)
    }
}
