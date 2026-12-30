package io.github.scooper4711.tabletopkit.drive

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The tokens Google gives for the app's hidden folder. A token is kept in memory only, and until Google refuses it.
 * One question is asked at a time, so that calls that fail together don't each fetch a token.
 *
 * Which account a token is for isn't known here. `SharedFolder` asks Drive before anything is sent.
 */
class GrantedTokens(private val grants: DriveGrants) : DriveTokens {
    private val turn = Mutex()
    private var held: String? = null

    override suspend fun current(): String = turn.withLock { held ?: asked() }

    override suspend fun replacing(refused: String): String = turn.withLock {
        val other = held.takeIf { it != refused }
        other ?: another(refused)
    }

    /**
     * Takes what Google's window gave, after the user tapped for it. It counts from now on, also when a token is held
     * already: the user may have chosen another account.
     */
    suspend fun accept(answer: DriveGrant) = turn.withLock {
        held = null
        held = token(answer)
    }

    private suspend fun another(refused: String): String {
        held = null
        grants.forget(refused)
        val token = asked()
        if (token != refused) return token
        // The device insists on a token that Drive won't take: the user's word is the only way to another one.
        held = null
        throw DriveError(DriveError.Code.SignInNeeded)
    }

    private suspend fun asked(): String = token(grants.ask(DriveGrants.FOLDER_SCOPE)).also { held = it }

    private fun token(answer: DriveGrant): String = when (answer) {
        is DriveGrant.Given -> answer.token.takeIf { DriveGrants.FOLDER_SCOPE in answer.scopes && it.isNotEmpty() }
            ?: throw DriveError(DriveError.Code.SignInNeeded)
        DriveGrant.NeedsUser -> throw DriveError(DriveError.Code.SignInNeeded)
        is DriveGrant.Failed -> throw DriveError(meaning(answer.status))
    }

    private companion object {
        /**
         * What Google's number means for the user, after its page of 2026-12-30. (?) Which of them really come, only a
         * trial can tell. One this doesn't know isn't the user's to solve, and passes or stays without them.
         */
        fun meaning(status: Int): DriveError.Code = when (status) {
            SIGN_IN_REQUIRED, INVALID_ACCOUNT, RESOLUTION_REQUIRED -> DriveError.Code.SignInNeeded
            // The app isn't set up at Google for this device's copy of it. Asking again changes nothing.
            DEVELOPER_ERROR -> DriveError.Code.Refused
            else -> DriveError.Code.Unreachable
        }

        const val SIGN_IN_REQUIRED = 4
        const val INVALID_ACCOUNT = 5
        const val RESOLUTION_REQUIRED = 6
        const val DEVELOPER_ERROR = 10
    }
}
