package io.github.scooper4711.tabletopkit.skins

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * The painted skins as tabletop-kit writes them (`docs/specs/tabletop-kit/skin-data-format.md`). The reader is strict:
 * it refuses anything the format doesn't have, since a field it ignored would be drawn wrong.
 */
object SkinData {
    const val FORMAT = 1

    /** The catalog in a skins file. Throws [SkinDataException] for anything else. */
    fun read(text: String): SkinCatalog {
        val element = parse(text)
        // Before anything else: another format's keys would only be reported as unknown.
        checkFormat(element)
        return SkinDataNode("", element).record {
            this["format"]
            SkinCatalog(
                tables = this["skins"].entries(::table).associateBy { it.id },
                extraPieces = pieces(this["extraPieces"]),
                extraPiecesBySkin = this["extraPiecesBySkin"]
                    .entries { name, node -> paintedSkin(name, node) to pieces(node) }
                    .toMap(),
            )
        }
    }

    private fun parse(text: String): JsonElement =
        try {
            Json.parseToJsonElement(text)
        } catch (error: SerializationException) {
            throw SkinDataException("", "not JSON", error)
        }

    private fun checkFormat(element: JsonElement) {
        val format = (element as? JsonObject)?.get("format")?.toString()
        if (format != FORMAT.toString()) {
            throw SkinDataException("/format", "unsupported format ${format ?: "(none)"}")
        }
    }

    private fun pieces(node: SkinDataNode): Set<String> = node.list { it.string() }.toSet()

    private fun paintedSkin(name: String, node: SkinDataNode): SkinId =
        SkinId.entries.firstOrNull { it != SkinId.FLAT && it.rawName == name }
            ?: node.fail("unknown skin \"$name\"")

    private fun table(name: String, node: SkinDataNode): SkinTable {
        val id = paintedSkin(name, node)
        val faces = node.record {
            this["faces"].entries { slot, face -> SkinSlot(slot) to face(face) }
        }
        return SkinTable(id, faces.toMap())
    }

    private fun face(node: SkinDataNode): SkinFace = node.record {
        SkinFace(
            layers = this["layers"].list(::layer),
            ground = this["ground"].color(),
            ink = ink(this["ink"]),
            front = this["front"].list(::layer),
            frame = this["frame"].orNull(::frame),
            otherInks = this["otherInks"].list(::ink),
            shape = shape(this["shape"]),
            contentOffset = this["contentOffset"].number(),
            wordsArea = this["wordsArea"].orNull(::rect),
            isTextShadowed = this["isTextShadowed"].boolean(),
            runsUnderSafeArea = this["runsUnderSafeArea"].boolean(),
        )
    }

    private fun ink(node: SkinDataNode): SkinInk = node.record {
        SkinInk(this["primary"].color(), this["secondary"].color(), this["accent"].color())
    }

    private fun rect(node: SkinDataNode): SkinRect = node.record {
        SkinRect(this["x"].number(), this["y"].number(), this["width"].number(), this["height"].number())
    }
}
