package io.github.scooper4711.tabletopkit.http

import java.io.IOException

/**
 * What an app takes as the answer to one request.
 *
 * @property maximumBytes the most bytes the answer's body may have, unpacked, or null for any size; a longer one ends
 *   in `AnswerTooLarge`, and never lies in memory whole
 * @property followsRedirects whether a redirect is followed, as `OkHttpHttpClient` says. When it isn't, the redirect
 *   is the answer.
 */
data class AnswerRules(val maximumBytes: Long? = null, val followsRedirects: Boolean = true) {
    init {
        require(maximumBytes == null || maximumBytes in 0 until Long.MAX_VALUE) { "Not a size: $maximumBytes" }
    }
}

/**
 * The answer was longer than the request's `AnswerRules` allow. Its status tells whether it was what the app asked for
 * or a long text about an error.
 */
class AnswerTooLarge(val statusCode: Int) : IOException("The server's answer is larger than the app takes.")
