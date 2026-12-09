package io.github.scooper4711.tabletopkit.skins

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** A fixture of tabletop-kit's, as `scripts/update-skin-fixtures.sh` copied it. */
fun fixture(name: String): String =
    checkNotNull(object {}.javaClass.getResource("/tabletop-kit/$name")) { "No fixture $name" }.readText()

/**
 * The format fixture with the value at [path] (keys and list positions between slashes) replaced by what [change]
 * makes of it. A null from [change] removes the key; a missing key is given to it as null.
 */
fun editedFormat(path: String, change: (JsonElement?) -> JsonElement?): String {
    val root = Json.parseToJsonElement(fixture("skin-format.json"))
    return checkNotNull(edit(root, path.split("/"), change)).toString()
}

private fun edit(element: JsonElement?, path: List<String>, change: (JsonElement?) -> JsonElement?): JsonElement? {
    if (path.isEmpty()) return change(element)
    val key = path.first()
    val rest = path.drop(1)
    return when (element) {
        is JsonObject -> {
            val edited = edit(element[key], rest, change)
            JsonObject(if (edited == null) element - key else element + (key to edited))
        }
        is JsonArray -> JsonArray(element.mapIndexed { index, value ->
            if (index == key.toInt()) checkNotNull(edit(value, rest, change)) else value
        })
        else -> error("Nothing at $key to edit")
    }
}
