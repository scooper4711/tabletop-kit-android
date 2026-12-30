package io.github.scooper4711.tabletopkit.drive

import io.github.scooper4711.tabletopkit.http.AnswerRules
import io.github.scooper4711.tabletopkit.http.AnswerTooLarge
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse

/** One question to Drive, before it carries the token. */
internal class DriveQuestion(
    val url: String,
    val method: HttpMethod = HttpMethod.Get,
    val contentType: String? = null,
    val body: ByteArray? = null,
    val maximumBytes: Long = 4_000_000
)

/** Sends a question with the token, tries again when that can help, and gives a success or throws a `DriveError`. */
internal class DriveRequests(
    private val client: HttpClient, private val tokens: DriveTokens, private val patience: Patience
) {
    suspend fun send(question: DriveQuestion): HttpResponse = patience.tried { withToken(question) }

    /** A token can run out at any time, so one that is refused is replaced once. */
    private suspend fun withToken(question: DriveQuestion): HttpResponse {
        val token = tokens.current()
        return try {
            answer(question, token)
        } catch (failure: DriveError) {
            if (failure.code != DriveError.Code.SignInNeeded) throw failure
            answer(question, tokens.replacing(token))
        }
    }

    private suspend fun answer(question: DriveQuestion, token: String): HttpResponse {
        val answer = try {
            client.send(request(question, token))
        } catch (failure: AnswerTooLarge) {
            throw tooLarge(failure)
        } catch (failure: ConnectionError) {
            throw connectionError(failure)
        }
        if (answer.statusCode !in 200..299) throw DriveAnswers.error(answer.statusCode, answer.data)
        return answer
    }

    private fun request(question: DriveQuestion, token: String): HttpRequest {
        val type = question.contentType?.let { mapOf("Content-Type" to it) }.orEmpty()
        return HttpRequest(
            url = question.url,
            method = question.method,
            headers = type + ("Authorization" to "Bearer $token"),
            body = question.body,
            answerRules = AnswerRules(question.maximumBytes, followsRedirects = false)
        )
    }

    /** An app may remember a file as too large for good, so an error's long text must not count as one. */
    private fun tooLarge(failure: AnswerTooLarge): DriveError =
        if (failure.statusCode in 200..299) DriveError(DriveError.Code.TooLarge)
        else DriveAnswers.error(failure.statusCode, ByteArray(0))

    private fun connectionError(failure: ConnectionError): DriveError = when (failure.code) {
        ConnectionError.Code.NotConnectedToInternet, ConnectionError.Code.DataNotAllowed,
        ConnectionError.Code.InternationalRoamingOff -> DriveError(DriveError.Code.Offline)
        ConnectionError.Code.NetworkConnectionLost, ConnectionError.Code.TimedOut,
        ConnectionError.Code.CannotConnectToHost -> DriveError(DriveError.Code.Unreachable, mayPass = true)
        else -> DriveError(DriveError.Code.Unreachable)
    }
}
