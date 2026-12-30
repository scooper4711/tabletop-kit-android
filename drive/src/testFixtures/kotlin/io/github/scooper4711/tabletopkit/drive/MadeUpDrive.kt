package io.github.scooper4711.tabletopkit.drive

import io.github.scooper4711.tabletopkit.http.AnswerTooLarge
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse
import java.net.URLDecoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A Google Drive in memory that speaks the same language, for tests. It never reaches a real site. What it answers
 * follows Google's pages as read on 2026-12-29; where they say nothing, a comment here has a "(?)", and only a trial
 * with a real account can tell.
 */
class MadeUpDrive {
    /** What the next calls meet, one each, before the drive answers as usual again. */
    enum class Trouble { TooFast, TooFastAs403, Broken, LostBefore, LostAfter, Offline }

    private class Stored(val id: String, val name: String, val bytes: ByteArray)

    private val stored = mutableListOf<Stored>()
    private var made = 0

    /** The account's number. */
    var owner = "1001"

    /** The token it lets in, or null when the user has removed the app's access. */
    var token: String? = "sample-token"

    /** The tokens of other accounts it lets in, each with the account's number. They all see the same files. */
    val otherTokens = mutableMapOf<String, String>()

    /** Set to have every call refused with this reason. */
    var refusal: String? = null
    var room = Int.MAX_VALUE
    var filesOnAPage = 1_000
    val troubles = ArrayDeque<Trouble>()

    internal val requests = mutableListOf<HttpRequest>()

    /** The methods and addresses of the calls that came, in order. */
    val calls get() = requests.map { "${it.method.text} ${it.url}" }
    val names get() = stored.map { it.name }

    /** The folder as an app gets it, without waiting between its tries. */
    fun folder(tokens: DriveTokens = SampleTokens()): DriveFolder =
        GoogleDriveFolder(Site(), tokens, Patience(sleep = {}))

    /** The folder in the middle of its work: it has asked whose Drive this is, and those calls are forgotten. */
    suspend fun folderInUse(tokens: DriveTokens = SampleTokens()): DriveFolder =
        folder(tokens).also { it.owner() }.also { forgetCalls() }

    fun forgetCalls() = requests.clear()

    /** The user empties the folder in Drive's settings. */
    fun empty() = stored.clear()

    /** A file from another device, or a second one of the same name. */
    fun put(name: String, bytes: ByteArray = ByteArray(0)): DriveFile {
        val file = Stored("file-${++made}", name, bytes)
        stored += file
        return DriveFile(file.id, name)
    }

    /** What Drive says to one request. */
    internal fun answer(request: HttpRequest): HttpResponse {
        requests += request
        val trouble = troubles.removeFirstOrNull()
        val answer = before(trouble) ?: refused(request) ?: asked(request)
        if (trouble == Trouble.LostAfter) throw ConnectionError(ConnectionError.Code.NetworkConnectionLost)
        val most = request.answerRules.maximumBytes
        if (most != null && answer.data.size > most) throw AnswerTooLarge(answer.statusCode)
        return answer
    }

    private fun before(trouble: Trouble?): HttpResponse? = when (trouble) {
        Trouble.TooFast -> error(429, "rateLimitExceeded")
        Trouble.TooFastAs403 -> error(403, "userRateLimitExceeded")
        Trouble.Broken -> HttpResponse("Bad Gateway".toByteArray(), 502)
        Trouble.LostBefore -> throw ConnectionError(ConnectionError.Code.NetworkConnectionLost)
        Trouble.Offline -> throw ConnectionError(ConnectionError.Code.NotConnectedToInternet)
        Trouble.LostAfter, null -> null
    }

    private val HttpRequest.token get() = header("Authorization")?.removePrefix("Bearer ")

    private fun refused(request: HttpRequest): HttpResponse? {
        val isLetIn = request.token in otherTokens || token != null && request.token == token
        // (?) That Drive says 401 after the user has removed the app's access, as for a token that ran out.
        if (!isLetIn) return error(401, "authError")
        return refusal?.let { error(403, it) }
    }

    private fun asked(request: HttpRequest): HttpResponse {
        val path = request.url.substringAfter("https://www.googleapis.com").substringBefore('?')
        return when {
            path == "/drive/v3/about" -> json("""{"user":{"permissionId":"${otherTokens[request.token] ?: owner}"}}""")
            path == "/upload/drive/v3/files" && request.method == HttpMethod.Post -> store(request)
            path == "/drive/v3/files" -> page(parameters(request.url))
            path.startsWith("/drive/v3/files/") -> file(request, path.substringAfterLast('/'))
            else -> error(400, "badRequest")
        }
    }

    private fun file(request: HttpRequest, id: String): HttpResponse {
        val file = stored.firstOrNull { it.id == id } ?: return error(404, "notFound")
        if (request.method != HttpMethod.Delete) {
            return if (request.url.endsWith("?alt=media")) HttpResponse(file.bytes) else json(described(file))
        }
        stored -= file
        // (?) That a file in this folder is removed as any other is.
        return HttpResponse(ByteArray(0), 204)
    }

    private fun page(parameters: Map<String, String>): HttpResponse {
        if (parameters["spaces"] != "appDataFolder") return error(400, "badRequest")
        val name = parameters["q"]?.let { NAME.matchEntire(it)?.groupValues?.get(1)?.replace(ESCAPED, "$1") }
        // (?) Whether Drive minds capitals in `name =`. The folder must not depend on it.
        val found = stored.filter { name == null || it.name.equals(name, ignoreCase = true) }
        val start = parameters["pageToken"]?.toInt() ?: 0
        val files = found.drop(start).take(filesOnAPage).joinToString(",", transform = ::described)
        val end = start + filesOnAPage
        val next = if (end < found.size) ""","nextPageToken":"$end"""" else ""
        return json("""{"files":[$files]$next}""")
    }

    private fun store(request: HttpRequest): HttpResponse {
        val body = request.body ?: return error(400, "badRequest")
        val boundary = "--" + request.header("Content-Type").orEmpty().substringAfter("boundary=")
        // One letter for each byte, so that places in the text are places in the bytes.
        val parts = body.toString(Charsets.ISO_8859_1).split("$boundary\r\n", "\r\n$boundary--\r\n")
        val (about, content) = parts.drop(1).map { it.substringAfter("\r\n\r\n") }
        val bytes = content.toByteArray(Charsets.ISO_8859_1)
        if (stored.sumOf { it.bytes.size } + bytes.size > room) return error(403, "storageQuotaExceeded")
        val described = Json.parseToJsonElement(about.toByteArray(Charsets.ISO_8859_1).toString(Charsets.UTF_8))
        if ("\"appDataFolder\"" !in described.jsonObject["parents"].toString()) return error(400, "badRequest")
        put(described.jsonObject.getValue("name").jsonPrimitive.content, bytes)
        return json(described(stored.last()))
    }

    private fun described(file: Stored) = """{"id":"${file.id}","name":${Json.encodeToString(file.name)}}"""

    private fun parameters(url: String): Map<String, String> = url.substringAfter('?', "").split("&")
        .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }

    private fun json(text: String) = HttpResponse(text.toByteArray())

    private fun error(status: Int, reason: String) = HttpResponse(
        """{"error":{"code":$status,"errors":[{"domain":"global","reason":"$reason","message":"Words of Google's"}]}}"""
            .toByteArray(),
        status
    )

    private inner class Site : HttpClient {
        override suspend fun send(request: HttpRequest): HttpResponse = answer(request)
        override fun freshSession(): HttpClient = this
        override fun forgetSession() = Unit
    }

    private companion object {
        val NAME = Regex("name = '(.*)'")
        val ESCAPED = Regex("""\\(.)""")
    }
}

/** Tokens for tests: `current` until Google refuses one, then `next`, and after that only the user can help. */
class SampleTokens(private var current: String = "sample-token", private var next: String? = null) : DriveTokens {
    override suspend fun current(): String = current

    override suspend fun replacing(refused: String): String {
        current = next ?: throw DriveError(DriveError.Code.SignInNeeded)
        next = null
        return current
    }
}
