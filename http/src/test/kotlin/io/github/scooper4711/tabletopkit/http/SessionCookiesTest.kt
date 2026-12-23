package io.github.scooper4711.tabletopkit.http

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/**
 * The client's sessions: a fresh one starts without the cookies of a session already signed in as someone else
 * and keeps its own to itself, and a forgotten one sends no cookie again.
 */
class SessionCookiesTest {
    private val sites = LocalSites()

    @AfterTest
    fun closeServers() = sites.close()

    @Test
    fun aFreshSessionHasCookiesOfItsOwn() = runTest {
        val server = sites.start()
        server.enqueue(cookieAnswer("session=someone-else; Path=/"))
        server.enqueue(cookieAnswer("session=checking; Path=/"))
        server.enqueue(answer())
        server.enqueue(answer())
        val working = sites.client()
        working.send(HttpRequest(sites.address(server)))
        val fresh = working.freshSession()
        fresh.send(HttpRequest(sites.address(server)))
        fresh.send(HttpRequest(sites.address(server, "/check")))
        working.send(HttpRequest(sites.address(server, "/next")))
        server.takeRequest()
        assertNull(server.takeRequest().headers["Cookie"])
        assertEquals("session=checking", server.takeRequest().headers["Cookie"])
        assertEquals("session=someone-else", server.takeRequest().headers["Cookie"])
    }

    @Test
    fun aForgottenSessionSendsNoCookie() = runTest {
        val server = sites.start()
        server.enqueue(cookieAnswer("session=abc; Path=/"))
        server.enqueue(answer())
        val client = sites.client()
        client.send(HttpRequest(sites.address(server)))
        client.forgetSession()
        client.send(HttpRequest(sites.address(server, "/next")))
        server.takeRequest()
        assertNull(server.takeRequest().headers["Cookie"])
    }

    @Test
    fun anAnswersHeadersLeaveOutTheCookieThatTheClientKeeps() = runTest {
        val server = sites.start()
        server.enqueue(cookieAnswer("session=abc; Path=/; Expires=Thu, 31 Dec 2099 23:59:59 GMT"))
        server.enqueue(answer())
        val client = sites.client()
        val response = client.send(HttpRequest(sites.address(server)))
        client.send(HttpRequest(sites.address(server, "/next")))
        assertNull(response.header("Set-Cookie"))
        assertFalse("session" in response.headers.toString())
        server.takeRequest()
        assertEquals("session=abc", server.takeRequest().headers["Cookie"])
    }
}
