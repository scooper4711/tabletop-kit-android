package io.github.scooper4711.tabletopkit.drive

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds a folder to the account it began with. The token can change at any time, when one runs out or when the user
 * chooses another account, and nothing about a token tells whose it is. So a new one is asked for its account before
 * its first use.
 *
 * @param ask asks Drive whose this token is
 */
internal class OneAccount(private val ask: suspend (token: String) -> String) {
    private val turn = Mutex()
    private var owner: String? = null
    private var checked: String? = null

    /** The folder's account, once it is certain that the token is for it. Calls at the same moment ask once. */
    suspend fun of(token: String): String = turn.withLock {
        val known = owner
        if (known != null && token == checked) return known
        val found = ask(token)
        if (known != null && found != known) throw DriveError(DriveError.Code.OtherAccount)
        owner = found
        checked = token
        found
    }
}
