package io.github.scooper4711.tabletopkit.drive

import io.github.scooper4711.tabletopkit.http.HttpResponse
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** One page of the folder's list, and the token of the next page unless it is the last. */
internal class DrivePage(val files: List<DriveFile>, val next: String?)

/** Reads what Drive says. Anything it can't make out is `Unreadable`, never an empty answer. */
internal object DriveAnswers {
    fun owner(answer: HttpResponse): String {
        val user = json(answer)["user"] as? JsonObject
        return user?.text("permissionId") ?: unreadable()
    }

    fun file(answer: HttpResponse): DriveFile = file(json(answer))

    fun page(answer: HttpResponse): DrivePage {
        val page = json(answer)
        if (page.text("incompleteSearch") == "true") unreadable()
        val files = page["files"] as? JsonArray ?: unreadable()
        return DrivePage(files.map(::file), page.text("nextPageToken"))
    }

    /** What went wrong, for an answer that isn't a success. */
    fun error(status: Int, body: ByteArray): DriveError = when (status) {
        401 -> DriveError(DriveError.Code.SignInNeeded)
        403 -> refusal(body)
        404 -> DriveError(DriveError.Code.NotThere)
        429, in 500..599 -> DriveError(DriveError.Code.Busy, mayPass = true)
        else -> DriveError(DriveError.Code.Unreadable)
    }

    /** Google says 403 for a full Drive and for too many questions too: only the reason tells them apart. */
    private fun refusal(body: ByteArray): DriveError {
        val reasons = reasons(body)
        return when {
            "storageQuotaExceeded" in reasons -> DriveError(DriveError.Code.Full)
            reasons.any { it in TOO_FAST } -> DriveError(DriveError.Code.Busy, mayPass = true)
            "dailyLimitExceeded" in reasons -> DriveError(DriveError.Code.Busy)
            else -> DriveError(DriveError.Code.Refused)
        }
    }

    private fun reasons(body: ByteArray): List<String> {
        val error = parsed(body)?.get("error") as? JsonObject
        return (error?.get("errors") as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.text("reason") }
    }

    private fun file(value: JsonElement): DriveFile {
        val file = value as? JsonObject ?: unreadable()
        val id = file.text("id")?.takeIf { ID.matches(it) } ?: unreadable()
        return DriveFile(id, file.text("name") ?: unreadable())
    }

    private fun json(answer: HttpResponse): JsonObject = parsed(answer.data) ?: unreadable()

    private fun parsed(body: ByteArray): JsonObject? = try {
        Json.parseToJsonElement(body.toString(Charsets.UTF_8)) as? JsonObject
    } catch (failure: SerializationException) {
        // Its message holds a piece of the answer: it is not passed on.
        null
    }

    private fun JsonObject.text(key: String): String? =
        (get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }

    private fun unreadable(): Nothing = throw DriveError(DriveError.Code.Unreadable)

    private val TOO_FAST = setOf("rateLimitExceeded", "userRateLimitExceeded")

    /** An ID becomes part of an address, and must not lead to another one. */
    private val ID = Regex("[A-Za-z0-9_-]+")
}
