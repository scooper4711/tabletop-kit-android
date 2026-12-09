package io.github.scooper4711.tabletopkit.skins

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Skin data that isn't as the format writes it, at [path] (keys and positions, from the file's root). */
class SkinDataException(val path: String, val problem: String, cause: Throwable? = null) :
    Exception("Reading skin data at ${path.ifEmpty { "/" }}: $problem", cause)

private val jsonNumber = Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")

/** A value in the file and where it is. Each reading function refuses a value of any other type, null included. */
internal class SkinDataNode(private val path: String, private val element: JsonElement) {
    /** Reads an object whose keys the format names: a key [read] never asked for is refused. */
    fun <T> record(read: SkinDataFields.() -> T): T {
        val fields = SkinDataFields(path, asObject())
        val result = fields.read()
        fields.refuseUnread()
        return result
    }

    /** Reads an object whose keys are names, such as the faces by slot. */
    fun <T> entries(read: (String, SkinDataNode) -> T): List<T> =
        asObject().map { (name, value) -> read(name, SkinDataNode("$path/$name", value)) }

    fun <T> list(read: (SkinDataNode) -> T): List<T> {
        val array = element as? JsonArray ?: fail("expected a list")
        return array.mapIndexed { index, value -> read(SkinDataNode("$path/$index", value)) }
    }

    /** What [read] makes of the value, or null where the file says null. */
    fun <T> orNull(read: (SkinDataNode) -> T): T? = if (element is JsonNull) null else read(this)

    fun string(): String {
        val primitive = element as? JsonPrimitive
        return primitive?.takeIf { it.isString }?.content ?: fail("expected a string")
    }

    fun number(): Double {
        val primitive = element as? JsonPrimitive
        val text = primitive?.takeUnless { it.isString }?.content?.takeIf(jsonNumber::matches)
        return text?.toDouble()?.takeIf { it.isFinite() } ?: fail("expected a number")
    }

    fun boolean(): Boolean {
        val primitive = element as? JsonPrimitive
        val text = primitive?.takeUnless { it.isString }?.content
        return text?.toBooleanStrictOrNull() ?: fail("expected true or false")
    }

    fun color(): HexColor = HexColor.parse(string()) ?: fail("expected a color as #RRGGBB in upper case")

    /** The choice the string names. */
    fun <T> oneOf(choices: Iterable<T>, name: (T) -> String): T {
        val given = string()
        return choices.firstOrNull { name(it) == given } ?: fail("unknown value \"$given\"")
    }

    fun fail(problem: String): Nothing = throw SkinDataException(path, problem)

    private fun asObject(): JsonObject = element as? JsonObject ?: fail("expected an object")
}

/** The keys of one object, remembering which were read. */
internal class SkinDataFields(private val path: String, private val values: JsonObject) {
    private val read = mutableSetOf<String>()

    operator fun get(key: String): SkinDataNode {
        val value = values[key] ?: throw SkinDataException(path, "missing key \"$key\"")
        read += key
        return SkinDataNode("$path/$key", value)
    }

    fun refuseUnread() {
        val unknown = values.keys.firstOrNull { it !in read } ?: return
        throw SkinDataException(path, "unknown key \"$unknown\"")
    }
}
