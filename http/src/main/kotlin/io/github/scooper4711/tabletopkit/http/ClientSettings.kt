package io.github.scooper4711.tabletopkit.http

import java.time.Duration
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.Protocol

/**
 * What the tests change about the client: a name lookup of their own and plain `http` to a server on this machine. It
 * is `internal`, so no app can make one: an app's client has the defaults, which allow only `https`.
 */
internal class ClientSettings(
    val timeouts: ClientTimeouts = ClientTimeouts(),
    val dns: Dns = Dns.SYSTEM,
    val allowsCleartext: Boolean = false,
    /** Told of each call's events, so a test can see that a canceled coroutine canceled its call. */
    val listener: EventListener = EventListener.NONE,
    /**
     * How long a connection is kept open with nothing to do. Short, since a site closes an idle one without telling.
     */
    val idleTime: Duration = Duration.ofSeconds(5),
    /** What the client may speak; null for OkHttp's own choice, HTTP/2 where the site has it. */
    val protocols: List<Protocol>? = null
)
