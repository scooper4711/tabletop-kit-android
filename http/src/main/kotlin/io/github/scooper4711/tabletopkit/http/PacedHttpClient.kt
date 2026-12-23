package io.github.scooper4711.tabletopkit.http

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How a `PacedHttpClient` keeps its pace: the pause, how it waits, and the clock the pause is measured on. */
class Pacing(
    val pause: Duration = PacedHttpClient.PAUSE,
    /** Waits the pause out; tests pass one that only records it. */
    val sleep: suspend (Duration) -> Unit = { delay(it) },
    /** Where the time since the last answer is read; tests pass one they move by hand. */
    val timeSource: TimeSource = TimeSource.Monotonic
)

/**
 * Sends one request at a time, and waits a pause between one answer and the next request. It is for a site that
 * can't take many requests in a row, as paizo.com's Organized Play pages can't: they run on an old server.
 */
class PacedHttpClient private constructor(private val base: HttpClient, private val gate: RequestGate) : HttpClient {
    constructor(base: HttpClient, pacing: Pacing = Pacing()) : this(base, RequestGate(pacing))

    override suspend fun send(request: HttpRequest): HttpResponse = gate.letThrough { base.send(request) }

    /** A fresh session of the base behind the same queue, so the site still gets one call at a time. */
    override fun freshSession(): HttpClient = PacedHttpClient(base.freshSession(), gate)

    override fun forgetSession() = base.forgetSession()

    companion object {
        /** The pause a site gets, unless the app says otherwise, between one answer and the next request. */
        val PAUSE: Duration = 500.milliseconds
    }
}

/**
 * Lets one request through at a time, in the order they came, each a pause after the last one finished.
 *
 * `Mutex` is the queue, since it is fair: it hands the lock over first come, first served. A coroutine canceled while
 * it waits leaves the queue, and one canceled during the pause or the request gives the lock up on its way out, so the
 * next request is never held up by it. A request that was sent counts as finished when it ends, whether it was
 * answered, failed or was canceled; one canceled during the pause was never sent and leaves the time of the last
 * answer as it was.
 */
internal class RequestGate(private val pacing: Pacing) {
    private val mutex = Mutex()

    /** When the last request finished; read and written only while the lock is held. */
    private var lastFinished: TimeMark? = null

    suspend fun <T> letThrough(request: suspend () -> T): T = mutex.withLock {
        waitForThePause()
        try {
            request()
        } finally {
            lastFinished = pacing.timeSource.markNow()
        }
    }

    /** Waits what is left of the pause after the last request finished. */
    private suspend fun waitForThePause() {
        val finished = lastFinished ?: return
        val left = pacing.pause - finished.elapsedNow()
        if (left.isPositive()) pacing.sleep(left)
    }
}
