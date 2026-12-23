package io.github.scooper4711.tabletopkit.http

import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.NoRouteToHostException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** Each failure of a connection has its code, and none keeps the text of the exception it came from. */
class ConnectionErrorTest {
    @Test
    fun eachJavaFailureHasItsConnectionCode() {
        val cases = listOf<Pair<IOException, ConnectionError.Code>>(
            UnknownHostException("alpha.example.org") to ConnectionError.Code.CannotFindHost,
            SocketTimeoutException() to ConnectionError.Code.TimedOut,
            InterruptedIOException("timeout") to ConnectionError.Code.TimedOut,
            ConnectException() to ConnectionError.Code.CannotConnectToHost,
            NoRouteToHostException() to ConnectionError.Code.CannotConnectToHost,
            SSLHandshakeException("bad") to ConnectionError.Code.SecureConnectionFailed,
            MalformedURLException() to ConnectionError.Code.BadUrl,
            ProtocolException("odd") to ConnectionError.Code.BadServerResponse,
            SocketException("reset") to ConnectionError.Code.NetworkConnectionLost,
            EOFException() to ConnectionError.Code.NetworkConnectionLost,
            IOException("other") to ConnectionError.Code.Other
        )
        for ((failure, code) in cases) {
            val error = ConnectionError.from(failure)
            assertEquals(code, error.code, "$failure")
            assertEquals(code.description, error.message)
            assertNull(error.cause, "the library's exception isn't kept")
        }
    }

    @Test
    fun aConnectionErrorStaysAsItIs() {
        val offline = ConnectionError(ConnectionError.Code.NotConnectedToInternet)
        assertSame(offline, ConnectionError.from(offline))
        assertEquals(ConnectionError(ConnectionError.Code.NotConnectedToInternet), offline)
        assertEquals(ConnectionError(ConnectionError.Code.NotConnectedToInternet).hashCode(), offline.hashCode())
        assertNotEquals<Any>(ConnectionError(ConnectionError.Code.TimedOut), offline)
        assertEquals("ConnectionError(NotConnectedToInternet)", offline.toString())
    }
}
