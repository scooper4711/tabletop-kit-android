package io.github.scooper4711.tabletopkit.drive

import io.github.scooper4711.tabletopkit.drive.MadeUpDrive.Trouble
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest

private const val ACCOUNT = """{"user":{"permissionId":"1001"}}"""

/** What is tried again, what isn't, and what each failure is called. */
class DriveRequestsTest {
    private val drive = MadeUpDrive()
    private val passing = listOf(Trouble.TooFast, Trouble.TooFastAs403, Trouble.Broken, Trouble.LostBefore)

    private suspend fun code(folder: DriveFolder = drive.folder()): DriveError.Code =
        assertFailsWith<DriveError> { folder.owner() }.code

    /** A folder whose site gives this answer to everything, but says whose Drive it is when that `isInUse`. */
    private fun answering(
        status: Int, body: String, waits: MutableList<Duration> = mutableListOf(), isInUse: Boolean = false
    ): DriveFolder {
        val site = object : HttpClient {
            override suspend fun send(request: HttpRequest) =
                if (isInUse && "/about" in request.url) HttpResponse(ACCOUNT.toByteArray())
                else HttpResponse(body.toByteArray(), status)
            override fun freshSession() = this
            override fun forgetSession() = Unit
        }
        return GoogleDriveFolder(site, SampleTokens(), Patience(random = { 1.0 }, sleep = { waits += it }))
    }

    private fun failing(code: ConnectionError.Code): DriveFolder {
        val site = object : HttpClient {
            override suspend fun send(request: HttpRequest): HttpResponse = throw ConnectionError(code)
            override fun freshSession() = this
            override fun forgetSession() = Unit
        }
        return GoogleDriveFolder(site, SampleTokens(), Patience(sleep = {}))
    }

    @Test
    fun whatMayPassIsTriedFiveTimes() = runTest {
        for (trouble in passing) {
            drive.forgetCalls()
            drive.troubles += List(4) { trouble }
            assertEquals("1001", drive.folder().owner(), "$trouble")
            drive.troubles += List(5) { trouble }
            val expected = if (trouble == Trouble.LostBefore) DriveError.Code.Unreachable else DriveError.Code.Busy
            assertEquals(expected, code())
            assertEquals(10, drive.calls.size)
        }
    }

    @Test
    fun theWaitsGrow() = runTest {
        val waits = mutableListOf<Duration>()
        assertEquals(DriveError.Code.Busy, code(answering(503, "", waits)))
        assertEquals(listOf(1.5.seconds, 3.seconds, 6.seconds, 12.seconds), waits)
    }

    @Test
    fun offlineIsSaidAtOnce() = runTest {
        drive.troubles += Trouble.Offline
        assertEquals(DriveError.Code.Offline, code())
        assertEquals(1, drive.calls.size)
        assertEquals(DriveError.Code.Offline, code(failing(ConnectionError.Code.DataNotAllowed)))
        assertEquals(DriveError.Code.Unreachable, code(failing(ConnectionError.Code.SecureConnectionFailed)))
    }

    @Test
    fun aRefusedTokenIsReplacedOnce() = runTest {
        drive.token = "newer-token"
        assertEquals("1001", drive.folder(SampleTokens(next = "newer-token")).owner())
        assertEquals(2, drive.calls.size)
        drive.token = null
        drive.forgetCalls()
        assertEquals(DriveError.Code.SignInNeeded, code(drive.folder(SampleTokens(next = "newer-token"))))
        assertEquals(2, drive.calls.size)
        assertEquals(DriveError.Code.SignInNeeded, code())
    }

    @Test
    fun aRefusalIsNotTriedAgain() = runTest {
        for (reason in listOf("appNotAuthorizedToFile", "domainPolicy", "something new")) {
            drive.refusal = reason
            drive.forgetCalls()
            assertEquals(DriveError.Code.Refused, code())
            assertEquals(1, drive.calls.size)
        }
        drive.refusal = "dailyLimitExceeded"
        drive.forgetCalls()
        assertEquals(DriveError.Code.Busy, code())
        assertEquals(1, drive.calls.size)
    }

    @Test
    fun aSmallLimitLosesNoReason() = runTest {
        val file = drive.put("a", byteArrayOf(1))
        val folder = drive.folderInUse()
        drive.troubles += Trouble.TooFastAs403
        assertEquals(1, folder.read(file, maximumBytes = 1).size)
        assertEquals(2, drive.calls.size)
    }

    @Test
    fun everyRequestKeepsToTheRules() = runTest {
        val folder = drive.folder()
        folder.owner()
        folder.list()
        val file = folder.add("a", byteArrayOf(1))
        folder.read(file, maximumBytes = 10)
        folder.named("a")
        folder.remove(file)
        assertEquals(6, drive.requests.size)
        for (request in drive.requests) {
            assertTrue(request.url.startsWith("https://www.googleapis.com/"), request.url)
            assertFalse("sample-token" in request.url)
            assertEquals("Bearer sample-token", request.header("Authorization"))
            assertFalse(request.answerRules.followsRedirects)
            assertNotNull(request.answerRules.maximumBytes)
        }
    }

    @Test
    fun aLongErrorIsNoFileThatIsTooLarge() = runTest {
        val file = drive.put("a")
        val folder = drive.folderInUse()
        drive.refusal = "x".repeat(70_000)
        val failure = assertFailsWith<DriveError> { folder.read(file, maximumBytes = 10) }
        assertEquals(DriveError.Code.Refused, failure.code)
    }

    @Test
    fun anAnswerItCannotReadIsAnError() = runTest {
        val bodies = listOf(
            "", "<html>", "[]", "{}", """{"user":7}""", """{"user":{}}""", """{"user":{"permissionId":""}}""",
            "[".repeat(100_000)
        )
        for (body in bodies) assertEquals(DriveError.Code.Unreadable, code(answering(200, body)), body.take(40))
        for (status in listOf(302, 400, 418)) assertEquals(DriveError.Code.Unreadable, code(answering(status, "{}")))
        assertEquals(DriveError.Code.Refused, code(answering(403, "<html>")))
        assertEquals(DriveError.Code.Refused, code(answering(403, """{"error":{"errors":[7,{}]}}""")))
    }

    @Test
    fun aListItCannotReadIsAnError() = runTest {
        val bodies = listOf(
            "{}", """{"files":{}}""", """{"files":[7]}""", """{"files":[{"id":"a"}]}""", """{"files":[{"name":"a"}]}""",
            """{"files":[{"id":"../about","name":"a"}]}""", """{"files":[],"incompleteSearch":true}"""
        )
        for (body in bodies) {
            val failure = assertFailsWith<DriveError>(body) { answering(200, body, isInUse = true).list() }
            assertEquals(DriveError.Code.Unreadable, failure.code, body)
        }
        val whole = answering(200, """{"files":[],"incompleteSearch":false}""", isInUse = true)
        assertEquals(DriveList(emptyList(), true), whole.list())
    }

    @Test
    fun anErrorTellsNothing() = runTest {
        val folder = drive.folderInUse()
        drive.refusal = "domainPolicy"
        val failure = assertFailsWith<DriveError> { folder.named("secret name") }
        val told = failure.stackTraceToString()
        for (secret in listOf("secret", "sample-token", "googleapis", "Words of Google's")) assertFalse(secret in told)
        assertEquals("DriveError(Refused)", failure.toString())
    }
}
