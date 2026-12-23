package io.github.scooper4711.tabletopkit.http

/**
 * `text` as a JSON string, quotes included. Only what JSON asks for is escaped, and half a surrogate pair, which has
 * no UTF-8 of its own and would otherwise be sent as a question mark.
 */
internal fun jsonString(text: String): String = buildString {
    append('"')
    text.forEachIndexed { index, char -> append(jsonEscape(char, isHalfAPair(text, index))) }
    append('"')
}

private fun jsonEscape(char: Char, isHalfAPair: Boolean): String = when {
    char == '"' -> "\\\""
    char == '\\' -> "\\\\"
    char == '\n' -> "\\n"
    char == '\r' -> "\\r"
    char == '\t' -> "\\t"
    char < ' ' || isHalfAPair -> "\\u" + char.code.toString(16).padStart(4, '0')
    else -> char.toString()
}

/** True for a surrogate without its other half beside it. */
private fun isHalfAPair(text: String, index: Int): Boolean = when {
    text[index].isHighSurrogate() -> text.getOrNull(index + 1)?.isLowSurrogate() != true
    text[index].isLowSurrogate() -> text.getOrNull(index - 1)?.isHighSurrogate() != true
    else -> false
}
