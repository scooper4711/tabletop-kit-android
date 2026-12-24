package io.github.scooper4711.tabletopkit.accounts

import io.github.scooper4711.tabletopkit.files.StorageError
import kotlinx.coroutines.CompletableDeferred

/**
 * The only way an app sends the password it keeps for an account (tabletop-kit#262). Once the site has refused it, it
 * isn't sent again by itself, also not at the next launch: a row of refused sign-ins could lock the account.
 *
 * Make one for each account and share it in the whole app, since it counts what is sent. Give it the store and keep no
 * other reference to that: the password comes out only in `signIn`. Every call reads or writes the store, which may be
 * a file, so none belongs on the main thread.
 *
 * The Swift's `KeptPassword` also knows when the account was last changed, since iCloud Keychain can bring a new
 * password from another device. Here the account never leaves the device, so a yes or a no is enough.
 */
class KeptPassword(private val store: CredentialStore, private val mark: RefusalMark) {
    private val lock = Any()

    /** The sign-in under way; its answer is null when none came that says anything about the account now kept. */
    private var underWay: CompletableDeferred<SignInAnswer?>? = null
    private var unanswered = 0

    /** Holds for this run of the app also when the mark couldn't be stored. */
    private var wasRefused = false

    /** Grows when the user signs in or out, so an answer about the account before isn't taken for this one's. */
    private var generation = 0

    /** The kept account's email address, for showing who is signed in; null without an account. */
    val email: String?
        get() = store.load()?.email

    /**
     * Whether the site refused the kept password, so that only the user's sign-in helps. An app can say so at launch,
     * before it asks the site for anything. A mark without an account means nothing.
     */
    val isRefused: Boolean
        get() = synchronized(lock) { isMarked() && store.load() != null }

    /**
     * Signs in with the kept password, unless it may not be sent. One sign-in runs at a time: another caller waits for
     * its answer, and returns without sending anything when it was accepted.
     *
     * `attempt` sends the account and says what the site answered. Whatever it throws counts as sent without an
     * answer, a cancellation too: load the sign-in page before, so that a failure there doesn't count.
     *
     * Throws a `KeptPasswordError`, or what `attempt` threw.
     */
    suspend fun signIn(attempt: suspend (Credentials) -> SignInAnswer) {
        while (true) {
            val turn = nextTurn()
            if (turn is Turn.Mine) return send(turn, attempt)
            when (val answer = (turn as Turn.Another).answer.await()) {
                SignInAnswer.Accepted -> return
                is SignInAnswer.Refused -> throw KeptPasswordError.Refused(answer.words)
                null -> Unit
            }
        }
    }

    /**
     * The user pressed a button that asks the site for something, such as Refresh. After too many sends without an
     * answer, the password may then be sent once more. A refusal stays one.
     */
    fun userAsked() = synchronized(lock) {
        unanswered = minOf(unanswered, SENDS_WITHOUT_ANSWER - 1)
    }

    /**
     * Keeps the account the user just signed in with, after the site accepted it. Throws a `StorageError` when it can't
     * be saved; the account before then stays as it was, a refusal of it included.
     */
    fun keep(credentials: Credentials) = synchronized(lock) {
        val wasMarked = isMarked()
        // Before the save: a mark that stays would hold a good password back.
        mark.clear()
        try {
            store.save(credentials)
        } catch (error: Exception) {
            if (wasMarked) noteRefusal()
            throw error
        }
        startAnew()
    }

    /** Forgets the account, as when signing out. Throws a `StorageError` when it can't be removed. */
    fun forget() = synchronized(lock) {
        store.delete()
        startAnew()
        try {
            mark.clear()
        } catch (_: StorageError) {
            // Without an account it means nothing, and `keep` clears it before it saves one.
        }
    }

    private suspend fun send(turn: Turn.Mine, attempt: suspend (Credentials) -> SignInAnswer) {
        var answer: SignInAnswer? = null
        try {
            val received = attempt(turn.credentials)
            take(received, turn.generation)
            answer = received
        } finally {
            synchronized(lock) { underWay = null }
            turn.answer.complete(answer)
        }
        if (answer is SignInAnswer.Refused) throw KeptPasswordError.Refused(answer.words)
    }

    /** The caller's own turn to send the password, or the answer to wait for. Throws when it may not be sent. */
    private fun nextTurn(): Turn = synchronized(lock) {
        underWay?.let { return Turn.Another(it) }
        val kept = store.load()?.takeIf { it.isComplete } ?: throw KeptPasswordError.NoAccount()
        if (isMarked()) throw KeptPasswordError.Refused()
        if (unanswered >= SENDS_WITHOUT_ANSWER) throw KeptPasswordError.Unanswered()
        unanswered += 1
        val answer = CompletableDeferred<SignInAnswer?>()
        underWay = answer
        Turn.Mine(kept, generation, answer)
    }

    private fun take(answer: SignInAnswer, asked: Int) = synchronized(lock) {
        if (asked != generation) throw KeptPasswordError.AccountChanged()
        unanswered = 0
        if (answer is SignInAnswer.Refused) noteRefusal()
    }

    private fun isMarked(): Boolean = wasRefused || mark.isSet

    private fun noteRefusal() {
        wasRefused = true
        try {
            mark.set()
        } catch (_: StorageError) {
            // It holds for this run all the same, and costs one more try at the next launch.
        }
    }

    private fun startAnew() {
        wasRefused = false
        unanswered = 0
        generation += 1
    }

    private sealed class Turn {
        class Mine(
            val credentials: Credentials,
            val generation: Int,
            val answer: CompletableDeferred<SignInAnswer?>
        ) : Turn()

        class Another(val answer: CompletableDeferred<SignInAnswer?>) : Turn()
    }

    private companion object {
        /**
         * How often the password is sent in one run of the app without an answer: once, and once more. The site may
         * have refused it each time without the app hearing of it.
         */
        const val SENDS_WITHOUT_ANSWER = 2
    }
}
