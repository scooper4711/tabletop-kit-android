package io.github.scooper4711.tabletopkit.drive

import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.OkHttpHttpClient
import io.github.scooper4711.tabletopkit.http.suiteUserAgent
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.UUID
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The hidden folder through Google Drive's web interface, version 3. Everything goes to `www.googleapis.com` and
 * nowhere else. A call that Google was too busy for, or whose connection was lost, is tried five times in all.
 *
 * It stays with the account it began with: when the tokens turn out to be another one's, a call fails with
 * `DriveError.Code.OtherAccount` before anything is sent, read or removed there. So an app makes a new one for each
 * sync, and asks `SharedFolder` first.
 */
class GoogleDriveFolder internal constructor(
    client: HttpClient, tokens: DriveTokens, patience: Patience = Patience()
) : DriveFolder {
    /** The folder for an app: its name and version go into every request, as `FieldGuideAndroid` and `1.0`. */
    constructor(app: String, version: String, tokens: DriveTokens, isOnline: () -> Boolean) :
        this(OkHttpHttpClient(suiteUserAgent(app, version), setOf(HOST), isOnline = isOnline), tokens)

    private val requests = DriveRequests(client, tokens, patience)

    override suspend fun owner(): String = requests.owner()

    override suspend fun list(): DriveList = list(query = "")

    override suspend fun named(name: String): List<DriveFile> {
        val quoted = name.replace("\\", "\\\\").replace("'", "\\'")
        return list("&q=${encoded("name = '$quoted'")}").files.filter { it.name == name }
    }

    override suspend fun has(file: DriveFile): Boolean =
        unlessGone { requests.send(DriveQuestion("${address(file)}?fields=id")) }

    override suspend fun read(file: DriveFile, maximumBytes: Long): ByteArray {
        val most = maxOf(maximumBytes, ERROR_BYTES)
        val bytes = requests.send(DriveQuestion("${address(file)}?alt=media", maximumBytes = most)).data
        if (bytes.size > maximumBytes) throw DriveError(DriveError.Code.TooLarge)
        return bytes
    }

    override suspend fun add(name: String, bytes: ByteArray): DriveFile {
        if (bytes.size > DriveFolder.MAXIMUM_BYTES) throw DriveError(DriveError.Code.TooLarge)
        val boundary = "kit-${UUID.randomUUID()}"
        val question = DriveQuestion(
            url = "$UPLOAD/files?uploadType=multipart&fields=${encoded("id,name")}",
            method = HttpMethod.Post,
            contentType = "multipart/related; boundary=$boundary",
            body = parts(name, bytes, boundary)
        )
        return DriveAnswers.file(requests.send(question))
    }

    override suspend fun remove(file: DriveFile) {
        unlessGone { requests.send(DriveQuestion(address(file), HttpMethod.Delete)) }
    }

    /** Makes the call. False when Drive says that the file isn't there; any other failure is thrown. */
    private suspend fun unlessGone(call: suspend () -> Unit): Boolean = try {
        call()
        true
    } catch (failure: DriveError) {
        if (failure.code != DriveError.Code.NotThere) throw failure
        false
    }

    private suspend fun list(query: String): DriveList {
        val files = mutableListOf<DriveFile>()
        var next: String? = null
        repeat(MOST_PAGES) {
            val page = DriveAnswers.page(requests.send(DriveQuestion(LIST + query + pageToken(next))))
            files += page.files
            next = page.next ?: return DriveList(files, isWhole = true)
            if (files.size >= MOST_FILES) return DriveList(files, isWhole = false)
        }
        throw DriveError(DriveError.Code.Unreadable)
    }

    private fun pageToken(token: String?): String = token?.let { "&pageToken=${encoded(it)}" }.orEmpty()

    /** An app can make a `DriveFile` itself, so its ID is checked here too, not only in Google's answers. */
    private fun address(file: DriveFile): String {
        if (!file.hasUsableId) throw DriveError(DriveError.Code.Unreadable)
        return "$API/files/${file.id}"
    }

    /** The file's name and its bytes as the two parts Drive wants. */
    private fun parts(name: String, bytes: ByteArray, boundary: String): ByteArray {
        val about = JsonObject(
            mapOf("name" to JsonPrimitive(name), "parents" to JsonArray(listOf(JsonPrimitive(FOLDER))))
        )
        val body = ByteArrayOutputStream()
        fun text(text: String) = body.write(text.toByteArray(Charsets.UTF_8))
        text("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$about\r\n")
        text("--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n")
        body.write(bytes)
        text("\r\n--$boundary--\r\n")
        return body.toByteArray()
    }

    internal companion object {
        private const val HOST = "www.googleapis.com"
        const val API = "https://$HOST/drive/v3"
        private const val UPLOAD = "https://$HOST/upload/drive/v3"
        private const val FOLDER = "appDataFolder"

        /** Room for what Drive says when a call fails, however small the file may be. */
        private const val ERROR_BYTES = 64_000L

        /** The most files the app takes from a list. */
        private const val MOST_FILES = 10_000

        /** Google may send pages with few files on them or none, but not without end. */
        private const val MOST_PAGES = 100
        private val LIST = "$API/files?spaces=$FOLDER&pageSize=1000&fields=" +
            encoded("nextPageToken,incompleteSearch,files(id,name)")

        private fun encoded(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
    }
}
