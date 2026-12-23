package io.github.scooper4711.tabletopkit.http

/**
 * A site answered with a status that is no success: what the app was doing, in the app's words, and the status. It
 * never holds the address, which can be bound to the sign-in session. Not an `IOException`: there was an answer, so
 * it is not to be shown as a lost connection.
 */
data class HttpStatusError(val operation: String, val status: Int) :
    Exception("$operation failed: the server answered with HTTP $status.")
