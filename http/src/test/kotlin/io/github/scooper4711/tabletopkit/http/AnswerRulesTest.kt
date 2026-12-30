package io.github.scooper4711.tabletopkit.http

import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import okio.Buffer
import okio.GzipSink
import okio.buffer

/** Deleting, and what a request takes as its answer. */
class AnswerRulesTest {
    private val sites = LocalSites()
    private val tenBytes = AnswerRules(maximumBytes = 10)

    @AfterTest
    fun closeServers() = sites.close()

    @Test
    fun deletesWithoutABody() = runTest {
        val server = sites.start()
        server.enqueue(answer(code = 204))
        val headers = mapOf("Authorization" to "Bearer sample")
        val response = sites.client().send(HttpRequest(sites.address(server, "/file"), HttpMethod.Delete, headers))
        assertEquals(204, response.statusCode)
        val sent = server.takeRequest()
        assertEquals("DELETE", sent.method)
        assertEquals("Bearer sample", sent.headers["Authorization"])
        assertNull(sent.body?.takeIf { it.size > 0 })
    }

    @Test
    fun deletesOnlyWhereABodyMayGo() = runTest {
        val server = sites.start()
        val elsewhere = HttpRequest(sites.address(server, name = LocalSites.BETA), HttpMethod.Delete)
        val refused = assertFailsWith<ConnectionError> { sites.client().send(elsewhere) }
        assertEquals(ConnectionError.Code.BadUrl, refused.code)
        val withBody = HttpRequest(sites.address(server), HttpMethod.Delete, body = byteArrayOf(1))
        assertFailsWith<ConnectionError> { sites.client().send(withBody) }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun aDeleteFollowsNoRedirect() = runTest {
        for (code in listOf(301, 302, 303, 307, 308)) {
            val server = sites.start()
            server.enqueue(redirect(code, "/other"))
            val response = sites.client().send(HttpRequest(sites.address(server), HttpMethod.Delete))
            assertEquals(code, response.statusCode)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun aRedirectCanBeTheAnswer() = runTest {
        val server = sites.start()
        server.enqueue(redirect(302, "/other"))
        val rules = AnswerRules(followsRedirects = false)
        val response = sites.client().send(HttpRequest(sites.address(server), answerRules = rules))
        assertEquals(302, response.statusCode)
        assertEquals("/other", response.header("Location"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun takesAnAnswerUpToTheLimit() = runTest {
        val server = sites.start()
        server.enqueue(answer("0123456789"))
        server.enqueue(chunked("0123456789"))
        repeat(2) {
            val response = sites.client().send(HttpRequest(sites.address(server), answerRules = tenBytes))
            assertEquals("0123456789", response.text)
        }
    }

    @Test
    fun refusesALongerAnswer() = runTest {
        val server = sites.start()
        for (long in listOf(answer("0123456789a"), chunked("0123456789a"), answer("0123456789a", code = 403))) {
            server.enqueue(long)
            val refused = assertFailsWith<AnswerTooLarge> {
                sites.client().send(HttpRequest(sites.address(server), answerRules = tenBytes))
            }
            assertEquals(long.code, refused.statusCode)
        }
    }

    /** What comes over the network is far below the limit, and what it unpacks to is far above. */
    @Test
    fun countsAnAnswerUnpacked() = runTest {
        val server = sites.start()
        val packed = gzip("a".repeat(5_000))
        assertTrue(packed.size < 100)
        repeat(2) {
            server.enqueue(MockResponse.Builder().addHeader("Content-Encoding", "gzip").body(packed.copy()).build())
        }
        val request = { most: Long -> HttpRequest(sites.address(server), answerRules = AnswerRules(most)) }
        assertFailsWith<AnswerTooLarge> { sites.client().send(request(100)) }
        assertEquals(5_000, sites.client().send(request(5_000)).data.size)
    }

    @Test
    fun aLimitIsASize() {
        assertFailsWith<IllegalArgumentException> { AnswerRules(maximumBytes = -1) }
        assertFailsWith<IllegalArgumentException> { AnswerRules(maximumBytes = Long.MAX_VALUE) }
        assertEquals(0, AnswerRules(maximumBytes = 0).maximumBytes)
    }

    /** The whole answer would take the server 100 seconds, longer than the client waits. */
    @Test
    fun stopsReadingAtTheLimit() = runTest {
        val server = sites.start()
        server.enqueue(
            MockResponse.Builder().chunkedBody("a".repeat(100_000), 100)
                .throttleBody(1_000, 1, TimeUnit.SECONDS).build()
        )
        assertFailsWith<AnswerTooLarge> {
            sites.client().send(HttpRequest(sites.address(server), answerRules = tenBytes))
        }
    }

    /** Without its length said beforehand. */
    private fun chunked(text: String) = MockResponse.Builder().chunkedBody(text, 4).build()

    private fun gzip(text: String) = Buffer().also { packed -> GzipSink(packed).buffer().use { it.writeUtf8(text) } }
}
