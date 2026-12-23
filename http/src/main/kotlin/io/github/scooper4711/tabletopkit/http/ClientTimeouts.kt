package io.github.scooper4711.tabletopkit.http

import java.time.Duration

/** How long the client waits before a request has timed out. Each must be longer than zero. */
class ClientTimeouts(
    /**
     * How long the server may say nothing, while connected; it starts again whenever bytes arrive. Short by default,
     * so that a stuck call which is tried again doesn't hold everything up; a site that thinks long needs more.
     */
    val silence: Duration = Duration.ofSeconds(30),
    val connect: Duration = Duration.ofSeconds(20),
    /**
     * The whole call, answer included. It only ends an answer that trickles without end, so it is long enough for a
     * large PDF on a slow network, and an app that allows more silence may need more here too.
     */
    val call: Duration = Duration.ofMinutes(5)
) {
    init {
        // OkHttp takes zero for "no limit", and a wait without end is never what an app means.
        require(listOf(silence, connect, call).all { it > Duration.ZERO }) { "A timeout must be longer than zero" }
    }
}
