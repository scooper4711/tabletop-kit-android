package io.github.scooper4711.tabletopkit.accounts

import java.net.SocketTimeoutException
import kotlinx.coroutines.CompletableDeferred

/**
 * How many sign-ins each launch of an app sends. A site that refuses the password should see one at the first launch
 * and none after it: `[1, 0, 0]`. A test that keeps one session alive can't see what a launch does.
 *
 * `counted` says how many sign-ins the made-up site has seen so far. `launch` makes the app's session anew from the
 * same stored account and settings, as a launch does, through the app's real wiring, and waits for everything the app
 * starts by itself.
 */
suspend fun signInsPerLaunch(launches: Int = 3, counted: () -> Int, launch: suspend () -> Unit): List<Int> =
    List(launches) {
        val before = counted()
        launch()
        counted() - before
    }

/** A made-up site that counts the sign-ins it sees. It answers each as told, or not at all. */
class CountingSite(var behavior: Behavior) {
    enum class Behavior { Accepts, Refuses, LosesAnswer }

    var signIns = 0
        private set

    /** Holds every answer until it is completed, so that a test decides when callers meet. */
    var held: CompletableDeferred<Unit>? = null

    // The account is what an app sends; a made-up site has no use for it.
    suspend fun signIn(@Suppress("UNUSED_PARAMETER") account: Credentials): SignInAnswer {
        signIns += 1
        held?.await()
        return when (behavior) {
            Behavior.Accepts -> SignInAnswer.Accepted
            Behavior.Refuses -> SignInAnswer.Refused(REFUSAL)
            Behavior.LosesAnswer -> throw SocketTimeoutException("timeout")
        }
    }

    companion object {
        const val REFUSAL = "That email address and password combination is not valid."
    }
}

/** Keeps the mark in memory only; it outlives a session as a stored one outlives a launch. */
class InMemoryRefusalMark(override var isSet: Boolean = false) : RefusalMark {
    override fun set() {
        isSet = true
    }

    override fun clear() {
        isSet = false
    }
}
