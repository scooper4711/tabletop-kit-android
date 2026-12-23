package io.github.scooper4711.tabletopkit.files

/**
 * What went wrong reading or writing the app's files: what was being done, and why it failed. The message is
 * "<operation> failed: <failure>". An app makes a class of its own for each kind of file it keeps.
 *
 * These are not `IOException`s, so a failure message never takes one for a lost connection. The message never holds
 * the text of the exception that caused it, which can hold a path outside the app's folder, and that exception is
 * not kept as the cause either: a logged stack trace would print its message. The failure names its class instead.
 */
abstract class StorageError(val operation: String, val failure: String) : Exception("$operation failed: $failure") {
    override fun equals(other: Any?): Boolean =
        other != null && javaClass == other.javaClass && other is StorageError &&
            operation == other.operation && failure == other.failure

    override fun hashCode(): Int = 31 * operation.hashCode() + failure.hashCode()

    companion object {
        /** "the file can't be written (AccessDeniedException)": what failed, then the kind of failure. */
        fun describe(what: String, error: Throwable): String = describe(what, error.javaClass)

        /** The same, for a failure known by its class. */
        fun describe(what: String, kind: Class<*>): String = "$what (${kind.simpleName.ifEmpty { kind.name }})"
    }
}
