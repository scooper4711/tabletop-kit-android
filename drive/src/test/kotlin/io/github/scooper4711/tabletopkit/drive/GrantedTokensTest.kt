package io.github.scooper4711.tabletopkit.drive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest

class GrantedTokensTest {
    private val google = MadeUpGoogle()
    private val tokens = GrantedTokens(google)

    /** A device's Google services: they keep a token until they are told to forget it, as the real ones do. */
    private class MadeUpGoogle : DriveGrants {
        val answers = ArrayDeque<DriveGrant>()
        val asked = mutableListOf<String>()
        val forgotten = mutableListOf<String>()

        override suspend fun ask(scope: String): DriveGrant {
            delay(1)
            asked += scope
            return if (answers.size > 1) answers.removeFirst() else answers.first()
        }

        override suspend fun forget(token: String) {
            delay(1)
            forgotten += token
        }
    }

    private fun given(token: String, vararg scopes: String = arrayOf(DriveGrants.FOLDER_SCOPE)) =
        DriveGrant.Given(token, scopes.toSet())

    private suspend fun code(call: suspend () -> Unit) = assertFailsWith<DriveError> { call() }.code

    @Test
    fun aTokenIsAskedForOnceAndOnlyForTheFolder() = runTest {
        google.answers += given("first")
        val calls = List(3) { async { tokens.current() } }.awaitAll()
        assertEquals(listOf("first", "first", "first"), calls)
        assertEquals(listOf("https://www.googleapis.com/auth/drive.appdata"), google.asked)
    }

    @Test
    fun aRefusedTokenIsForgottenAndReplacedOnceForAll() = runTest {
        google.answers += listOf(given("first"), given("second"))
        tokens.current()
        val calls = List(3) { async { tokens.replacing("first") } }.awaitAll()
        assertEquals(listOf("second", "second", "second"), calls)
        assertEquals(listOf("first"), google.forgotten)
        assertEquals("second", tokens.current())
        assertEquals(2, google.asked.size)
    }

    /** Else a sync would ask for ever with a token that Drive doesn't take. */
    @Test
    fun aTokenThatComesBackAfterItWasRefusedNeedsTheUser() = runTest {
        google.answers += given("first")
        tokens.current()
        assertEquals(DriveError.Code.SignInNeeded, code { tokens.replacing("first") })
        tokens.accept(given("second"))
        assertEquals("second", tokens.current())
    }

    @Test
    fun aGrantWithoutTheFolderNeedsTheUser() = runTest {
        val email = "https://www.googleapis.com/auth/userinfo.email"
        for (answer in listOf(given("first", email), DriveGrant.Given("first", emptySet()), given(""))) {
            google.answers.clear()
            google.answers += answer
            assertEquals(DriveError.Code.SignInNeeded, code { tokens.current() })
        }
    }

    @Test
    fun aFailureIsNotKept() = runTest {
        google.answers += listOf(DriveGrant.NeedsUser, DriveGrant.Failed(7), given("first"))
        assertEquals(DriveError.Code.SignInNeeded, code { tokens.current() })
        assertEquals(DriveError.Code.Unreachable, code { tokens.current() })
        assertEquals("first", tokens.current())
    }

    @Test
    fun googlesNumbersAreTheUsersToSolveOrNot() = runTest {
        val user = setOf(4, 5, 6)
        for (status in -1..30) {
            google.answers.clear()
            google.answers += DriveGrant.Failed(status)
            val expected = when (status) {
                in user -> DriveError.Code.SignInNeeded
                10 -> DriveError.Code.Refused
                else -> DriveError.Code.Unreachable
            }
            assertEquals(expected, code { tokens.current() }, "status $status")
        }
    }

    /** The old token is another account's: with it, the app would go on in a Drive the user has left. */
    @Test
    fun whatTheUserChoseTakesTheHeldTokensPlace() = runTest {
        google.answers += given("first")
        tokens.current()
        tokens.accept(given("second"))
        assertEquals("second", tokens.current())
        assertEquals(DriveError.Code.SignInNeeded, code { tokens.accept(DriveGrant.NeedsUser) })
        assertEquals("first", tokens.current())
    }

    @Test
    fun theFolderWorksWithATokenThatRanOut() = runTest {
        val drive = MadeUpDrive().apply { token = "second" }
        google.answers += listOf(given("first"), given("second"))
        assertEquals("1001", drive.folder(tokens).owner())
        assertEquals(listOf("first"), google.forgotten)
    }

    @Test
    fun theTokenStaysOutOfALog() = assertFalse("first" in given("first").toString())
}
