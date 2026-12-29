package io.github.scooper4711.tabletopkit.http

import java.net.URLEncoder

/** The network access an app needs. Tests replace it with a stub; the real one is `OkHttpHttpClient`. */
interface HttpClient {
    /**
     * The site's answer, whatever its status. Throws `ConnectionError` when none came, and `AnswerTooLarge` for one
     * past the request's `AnswerRules`.
     */
    suspend fun send(request: HttpRequest): HttpResponse

    /**
     * Another session with the same settings but cookies of its own, such as for checking a new password without
     * touching the signed-in session. No default: a wrapper must pass it on (the pacing keeps its one queue), and a
     * default that gave the client itself would check a new password in the signed-in session, which accepts any.
     */
    fun freshSession(): HttpClient

    /** Drops the session's cookies, so the next page that needs a sign-in asks for one. */
    fun forgetSession()
}

/** The methods the apps' sites are asked with. */
enum class HttpMethod(val text: String) {
    Get("GET"),
    Post("POST"),

    /** Never has a body, goes only where a body may go, and never follows a redirect: it would delete there. */
    Delete("DELETE")
}

/**
 * One request. The address is text with the page's own characters (a boon link may hold raw spaces): the real client
 * encodes it. The address and the body are left out of `toString`, since an address can be bound to the sign-in
 * session and a body can hold the password.
 */
class HttpRequest(
    val url: String,
    val method: HttpMethod = HttpMethod.Get,
    val headers: Map<String, String> = emptyMap(),
    body: ByteArray? = null,
    val answerRules: AnswerRules = AnswerRules()
) {
    private val bodyBytes = body?.copyOf()

    /** A copy of the body, or null for a request without one. */
    val body: ByteArray?
        get() = bodyBytes?.copyOf()

    /** The header's value, whatever the case of its name, as HTTP has it. */
    fun header(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    override fun toString(): String = "HttpRequest(${method.text} ${addressWithoutPath(url)})"

    companion object {
        /** A form post the way a page's Ajax buttons send it. */
        fun postAjaxForm(url: String, fields: List<FormField>): HttpRequest = HttpRequest(
            url = url,
            method = HttpMethod.Post,
            headers = mapOf(
                "Content-Type" to "application/x-www-form-urlencoded; charset=UTF-8",
                "X-Requested-With" to "XMLHttpRequest"
            ),
            body = formBody(fields)
        )

        /** A form post the way a page's plain form sends it. */
        fun postForm(url: String, fields: List<FormField>): HttpRequest = HttpRequest(
            url = url,
            method = HttpMethod.Post,
            headers = mapOf("Content-Type" to "application/x-www-form-urlencoded"),
            body = formBody(fields)
        )

        /**
         * A post of one JSON object with the fields in the order given, every value a string. The order matters:
         * Paizo's download API reads the fields by position.
         */
        fun postJson(url: String, fields: List<FormField>): HttpRequest = HttpRequest(
            url = url,
            method = HttpMethod.Post,
            headers = mapOf("Content-Type" to "application/json"),
            body = fields.joinToString(",", "{", "}") { "${jsonString(it.name)}:${jsonString(it.value)}" }
                .toByteArray(Charsets.UTF_8)
        )

        fun ajaxGet(url: String): HttpRequest =
            HttpRequest(url, headers = mapOf("X-Requested-With" to "XMLHttpRequest"))

        private fun formBody(fields: List<FormField>): ByteArray =
            fields.joinToString("&") { "${formEncode(it.name)}=${formEncode(it.value)}" }.toByteArray(Charsets.UTF_8)

        /**
         * Everything but ASCII letters, digits and `-._*` is escaped as UTF-8, then a space is written as `+`: how a
         * browser sends a form.
         */
        internal fun formEncode(text: String): String = URLEncoder.encode(text, "UTF-8")
    }
}

/** One field of a form or a JSON object to post. Its value can be the password, so `toString` names the field only. */
data class FormField(val name: String, val value: String) {
    override fun toString(): String = "FormField($name)"
}

/** A site's answer. Its `toString` shows no header, address or text of it: each can hold a session. */
class HttpResponse(
    /** The body as it came. Not to be changed: it is shared, not copied, since a PDF can be large. */
    val data: ByteArray,
    val statusCode: Int = 200,
    /** Where the answer came from after redirects, when the client knows. */
    val finalURL: String? = null,
    headers: Map<String, String> = emptyMap()
) {
    /**
     * The headers, their names in lower case. One sent more than once has its values in one text, after commas. The
     * real client leaves out `Set-Cookie`: a cookie is the session, and it stays in the client.
     */
    val headers: Map<String, String> = headers.mapKeys { it.key.lowercase() }

    /** The body as UTF-8 text. Invalid bytes are replaced rather than losing the whole page. */
    val text: String
        get() = String(data, Charsets.UTF_8)

    /** The header's value, whatever the case of its name, as HTTP has it. */
    fun header(name: String): String? = headers[name.lowercase()]

    /** Returns the response, or throws `HttpStatusError` when the status is not a success. */
    fun validated(operation: String): HttpResponse {
        if (statusCode in 200 until 300) return this
        throw HttpStatusError(operation, statusCode)
    }

    override fun toString(): String = "HttpResponse(HTTP $statusCode, ${data.size} bytes)"
}

/**
 * "https://example.org/..." of an address: enough to tell where a request goes, without a session-bound path or query.
 */
internal fun addressWithoutPath(url: String): String {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd < 0) return "..."
    val pathStart = url.indexOfAny(charArrayOf('/', '?', '#'), schemeEnd + 3)
    return if (pathStart < 0) url else url.substring(0, pathStart) + "/..."
}
