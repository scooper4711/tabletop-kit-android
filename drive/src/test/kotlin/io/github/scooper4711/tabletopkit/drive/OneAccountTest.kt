package io.github.scooper4711.tabletopkit.drive

import io.github.scooper4711.tabletopkit.drive.MadeUpDrive.Trouble
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

private const val OURS = "sample-token"
private const val OTHER = "other-account"

/** A token that changes while a folder is in use: nothing may reach the Drive of another account. */
class OneAccountTest {
    private val drive = MadeUpDrive().apply { otherTokens[OTHER] = "2002" }

    /** The device's Google services, which give what they are told to. */
    private class Services(var next: String) : DriveGrants {
        override suspend fun ask(scope: String) = given(next)
        override suspend fun forget(token: String) = Unit
    }

    /** What was asked with this token, without the addresses' ends. */
    private fun asked(token: String) = drive.requests
        .filter { it.header("Authorization") == "Bearer $token" }
        .map { "${it.method.text} ${it.url.substringAfter("/drive/v3/").substringBefore('?')}" }

    private suspend fun code(call: suspend () -> Unit) = assertFailsWith<DriveError> { call() }.code

    @Test
    fun theAccountIsAskedOncePerToken() = runTest {
        val folder = drive.folder()
        folder.add("a", byteArrayOf(1))
        assertEquals("1001", folder.owner())
        folder.list()
        assertEquals(listOf("GET about", "POST files", "GET files"), asked(OURS))
    }

    @Test
    fun anAccountChosenMeanwhileGetsNothing() = runTest {
        val tokens = GrantedTokens(Services(OURS))
        val folder = drive.folder(tokens)
        val file = folder.add("a", byteArrayOf(1))
        tokens.accept(given(OTHER))
        val calls = listOf<suspend () -> Unit>(
            { folder.add("b", byteArrayOf(2)) }, { folder.remove(file) }, { folder.read(file, 10) }, { folder.list() },
            { folder.owner() }
        )
        for (call in calls) assertEquals(DriveError.Code.OtherAccount, code(call))
        assertEquals(List(5) { "GET about" }, asked(OTHER))
        assertEquals(listOf("a"), drive.names)
        tokens.accept(given(OURS))
        folder.add("c", byteArrayOf(3))
        assertEquals(listOf("a", "c"), drive.names)
    }

    @Test
    fun aReplacementForAnotherAccountGetsNothing() = runTest {
        val folder = drive.folder(SampleTokens(next = OTHER))
        folder.add("a", byteArrayOf(1))
        drive.token = null
        assertEquals(DriveError.Code.OtherAccount, code { folder.add("b", byteArrayOf(2)) })
        assertEquals(listOf("GET about"), asked(OTHER))
        assertEquals(listOf("a"), drive.names)
    }

    /** The user chooses another account just after the check: the question goes with the token that was checked. */
    @Test
    fun theCheckedTokenIsTheOneThatIsUsed() = runTest {
        val changing = object : DriveTokens {
            override suspend fun current() = if (drive.calls.isEmpty()) OURS else OTHER
            override suspend fun replacing(refused: String) = OTHER
        }
        drive.folder(changing).add("a", byteArrayOf(1))
        assertEquals(listOf("GET about", "POST files"), asked(OURS))
        assertEquals(emptyList(), asked(OTHER))
    }

    @Test
    fun aRemovalStopsWhereTheAccountChanges() = runTest {
        val tokens = GrantedTokens(Services(OURS))
        val real = drive.folder(tokens)
        val known = SharedFolder(real, "fg").start()
        repeat(3) { drive.put("fg-$it") }
        val changing = object : DriveFolder by real {
            override suspend fun remove(file: DriveFile) {
                if (file.name == "fg-1") tokens.accept(given(OTHER))
                real.remove(file)
            }
        }
        assertEquals(DriveError.Code.OtherAccount, code { SharedFolder(changing, "fg").remove(known) })
        assertEquals(listOf("fg-1", "fg-2"), drive.names)
    }

    @Test
    fun aNewTokenOfTheSameAccountGoesOn() = runTest {
        val folder = drive.folder(SampleTokens(next = "newer"))
        folder.add("a", byteArrayOf(1))
        drive.token = "newer"
        folder.add("b", byteArrayOf(2))
        assertEquals(listOf("a", "b"), drive.names)
        assertEquals(listOf("GET about", "POST files"), asked("newer"))
    }

    /** Refused at the check and once more after it: the second one is the user's to solve. */
    @Test
    fun aQuestionReplacesItsTokenOnce() = runTest {
        drive.token = "newer"
        assertEquals("1001", drive.folder(SampleTokens(next = "newer")).owner())
        val replaced = mutableListOf<String>()
        val endless = object : DriveTokens {
            override suspend fun current() = "old ${replaced.size}"
            override suspend fun replacing(refused: String): String {
                replaced += refused
                drive.token = current()
                drive.troubles += Trouble.TooFast
                return current().also { drive.token = null }
            }
        }
        assertEquals(DriveError.Code.SignInNeeded, code { drive.folder(endless).add("a", byteArrayOf(1)) })
        assertEquals(listOf("old 0"), replaced)
        assertEquals(emptyList(), drive.names)
    }

    @Test
    fun aCheckThatFailsSendsNothing() = runTest {
        for ((trouble, code) in listOf(
            List(1) { Trouble.Offline } to DriveError.Code.Offline, List(5) { Trouble.Broken } to DriveError.Code.Busy
        )) {
            drive.troubles += trouble
            assertEquals(code, code { drive.folder().add("a", byteArrayOf(1)) })
        }
        assertEquals(List(6) { "GET about" }, asked(OURS))
        assertEquals(emptyList(), drive.names)
    }

    @Test
    fun callsAtTheSameMomentAskOnce() = runTest {
        val whose = mutableListOf<String>()
        val account = OneAccount { token ->
            yield()
            whose += token
            "1001"
        }
        assertEquals(List(3) { "1001" }, List(3) { async { account.of("first") } }.awaitAll())
        assertEquals(listOf("first"), whose)
    }
}

private fun given(token: String) = DriveGrant.Given(token, setOf(DriveGrants.FOLDER_SCOPE))
