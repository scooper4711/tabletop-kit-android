package io.github.scooper4711.tabletopkit.http

import io.github.scooper4711.tabletopkit.http.ConnectionError.Code
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.UnknownHostException
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.SocketEffect
import okhttp3.Dns

/** What OkHttp throws, as the code the failure messages read. No failure holds the library's own text. */
class ConnectionFailureTest {
    private val sites = LocalSites()

    @AfterTest
    fun closeServers() = sites.close()

    private suspend fun failureOf(url: String, client: HttpClient = sites.client()): ConnectionError {
        val failure = assertFailsWith<ConnectionError> { client.send(HttpRequest(url)) }
        assertFalse("example.org" in failure.toString() + failure.message, "the address is in the message")
        assertTrue(failure.cause == null && failure.suppressed.isEmpty())
        return failure
    }

    @Test
    fun aServerThatClosesInTheMiddleOfTheAnswerIsAConnectionThatDidNotAnswer() = runTest {
        val server = sites.start()
        server.enqueue(
            MockResponse.Builder().body("x".repeat(20_000)).onResponseBody(SocketEffect.CloseSocket()).build()
        )
        assertEquals(ConnectionError(Code.CannotConnectToHost), failureOf(sites.address(server)))
    }

    @Test
    fun aServerThatNeverAnswersTimesOutAndIsNotACancellation() = runTest {
        val server = sites.start()
        server.enqueue(MockResponse.Builder().headersDelay(20, TimeUnit.SECONDS).build())
        val client = sites.client(settings = sites.settings(readTimeoutMillis = 300))
        val failure = failureOf(sites.address(server), client)
        assertEquals(ConnectionError(Code.TimedOut), failure)
        assertFalse((failure as Throwable) is CancellationException)
    }

    /** The guard on the whole call ends an answer that never stops arriving; it is no cancellation either. */
    @Test
    fun anAnswerThatOutlastsTheWholeCallTimesOutAndIsNotACancellation() = runTest {
        val server = sites.start()
        server.enqueue(MockResponse.Builder().body("x".repeat(40)).throttleBody(1, 100, TimeUnit.MILLISECONDS).build())
        val client = sites.client(settings = sites.settings(callTimeoutMillis = 500))
        val failure = failureOf(sites.address(server), client)
        assertEquals(ConnectionError(Code.TimedOut), failure)
        assertFalse((failure as Throwable) is CancellationException)
    }

    /** The limit is on silence: an answer that takes longer than that but keeps arriving is read whole. */
    @Test
    fun anAnswerThatKeepsArrivingIsNotCutOffByTheSilenceItNeverHad() = runTest {
        val server = sites.start()
        server.enqueue(MockResponse.Builder().body("x".repeat(8)).throttleBody(1, 150, TimeUnit.MILLISECONDS).build())
        val client = sites.client(settings = sites.settings(readTimeoutMillis = 600))
        assertEquals("x".repeat(8), client.send(HttpRequest(sites.address(server))).text)
    }

    @Test
    fun aServerThatStopsSendingTheBodyTimesOutOnTheRead() = runTest {
        val server = sites.start()
        server.enqueue(MockResponse.Builder().body("slow").bodyDelay(20, TimeUnit.SECONDS).build())
        val client = sites.client(settings = sites.settings(readTimeoutMillis = 300))
        assertEquals(ConnectionError(Code.TimedOut), failureOf(sites.address(server), client))
    }

    @Test
    fun aNameThatCannotBeLookedUpIsNoSuchHostWhenTheSystemIsOnline() = runTest {
        val client = sites.client(settings = settingsWith(Dns { throw UnknownHostException("gamma.example.org") }))
        assertEquals(ConnectionError(Code.CannotFindHost), failureOf("http://gamma.example.org/", client))
    }

    @Test
    fun aNameThatCannotBeLookedUpIsNoInternetWhenTheSystemHasNoNetwork() = runTest {
        val settings = settingsWith(Dns { throw UnknownHostException("gamma.example.org") })
        val client = sites.client(isOnline = { false }, settings = settings)
        assertEquals(ConnectionError(Code.NotConnectedToInternet), failureOf("http://gamma.example.org/", client))
    }

    @Test
    fun aPortNobodyListensOnIsACannotConnect() = runTest {
        val server = sites.start()
        val address = sites.address(server)
        server.close()
        assertEquals(ConnectionError(Code.CannotConnectToHost), failureOf(address))
    }

    @Test
    fun aServerThatHangsUpOnTheHandshakeIsASecureConnectionFailure() = runTest {
        // A socket on this machine that answers the hello with what is no TLS. It reads the hello first: closing
        // with it unread would reset the connection, which is a lost connection and not a failed handshake.
        ServerSocket(0, 1, InetAddress.getByName("localhost")).use { socket ->
            val listener = thread(isDaemon = true) {
                runCatching { while (true) socket.accept().use { answerWith("not a handshake", it) } }
            }
            val settings = ClientSettings(ClientTimeouts(call = Duration.ofSeconds(10)), sites.dns)
            val client = OkHttpHttpClient(SAMPLE_AGENT, setOf(LocalSites.ALPHA), { true }, settings)
            val failure = failureOf("https://alpha.example.org:${socket.localPort}/", client)
            assertEquals(ConnectionError(Code.SecureConnectionFailed), failure)
            listener.interrupt()
        }
    }

    @Test
    fun anAnswerThatIsNotHttpIsABadServerResponse() = runTest {
        ServerSocket(0, 1, InetAddress.getByName("localhost")).use { socket ->
            val listener = thread(isDaemon = true) {
                runCatching { while (true) socket.accept().use { answerWith("NOT A STATUS LINE\r\n\r\n", it) } }
            }
            val failure = failureOf("http://${LocalSites.ALPHA}:${socket.localPort}/")
            assertEquals(ConnectionError(Code.BadServerResponse), failure)
            listener.interrupt()
        }
    }

    /** Reads what the client sent first, then answers with `text` whatever it was. */
    private fun answerWith(text: String, connection: Socket) {
        val input = connection.getInputStream()
        val buffer = ByteArray(8192)
        input.read(buffer)
        while (input.available() > 0) input.read(buffer)
        connection.getOutputStream().apply {
            write(text.toByteArray())
            flush()
        }
    }

    private fun settingsWith(dns: Dns) = ClientSettings(dns = dns, allowsCleartext = true)
}
