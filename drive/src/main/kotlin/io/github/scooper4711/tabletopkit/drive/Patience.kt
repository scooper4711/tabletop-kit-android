package io.github.scooper4711.tabletopkit.drive

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * How often a call is tried, and the waits between: each twice as long as the last, and up to half as long again by
 * chance, so that two devices don't keep asking at the same moment.
 */
internal class Patience(
    private val random: () -> Double = { Random.nextDouble() },
    private val sleep: suspend (Duration) -> Unit = { delay(it) }
) {
    suspend fun <T> tried(call: suspend () -> T): T {
        for (wait in WAITS) {
            try {
                return call()
            } catch (failure: DriveError) {
                if (!failure.mayPass) throw failure
            }
            sleep(wait * (1 + random() / 2))
        }
        return call()
    }

    private companion object {
        /** Five tries in all. */
        val WAITS = listOf(1.seconds, 2.seconds, 4.seconds, 8.seconds)
    }
}
