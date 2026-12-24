package io.github.scooper4711.tabletopkit.accounts

import io.github.scooper4711.tabletopkit.accounts.CountingSite.Behavior
import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** A password the site refused is never sent again by itself (tabletop-kit#262). */
class KeptPasswordTest {
    private val new = Credentials(SAMPLE_EMAIL, "another-sample-password")
    private val store = InMemoryCredentialStore(SAMPLE_ACCOUNT)
    private val mark = InMemoryRefusalMark()

    /** What a launch makes: a new fence over the same stored account and mark. */
    private fun launched(mark: RefusalMark = this.mark) = KeptPassword(store, mark)

    private suspend fun attempt(password: KeptPassword, site: CountingSite): Result<Unit> =
        runCatching { password.signIn(site::signIn) }

    // Refusals

    @Test
    fun `a refused password is sent once in all launches`() = runTest {
        val site = CountingSite(Behavior.Refuses)
        val sent = signInsPerLaunch(counted = { site.signIns }) {
            val password = launched()
            repeat(3) { attempt(password, site) }
        }
        assertEquals(listOf(1, 0, 0), sent)
        assertTrue(launched().isRefused)
    }

    @Test
    fun `a refusal says the site's words, and later that it was refused`() = runTest {
        val password = launched()
        val site = CountingSite(Behavior.Refuses)
        val first = assertFailsWith<KeptPasswordError.Refused> { password.signIn(site::signIn) }
        assertEquals("Signing in failed: “${CountingSite.REFUSAL}” Update your password under Accounts.", first.message)
        val later = assertFailsWith<KeptPasswordError.Refused> { password.signIn(site::signIn) }
        assertEquals("", later.words)
        assertEquals(
            "Signing in failed: the email address and password weren't accepted. Update your password under Accounts.",
            later.message
        )
    }

    @Test
    fun `a button doesn't send a refused password`() = runTest {
        val password = launched()
        val site = CountingSite(Behavior.Refuses)
        attempt(password, site)
        password.userAsked()
        attempt(password, site)
        assertEquals(1, site.signIns)
    }

    @Test
    fun `signing in ends a refusal`() = runTest {
        val password = launched()
        attempt(password, CountingSite(Behavior.Refuses))
        password.keep(new)
        assertFalse(password.isRefused)
        assertFalse(mark.isSet)
        val site = CountingSite(Behavior.Accepts)
        password.signIn(site::signIn)
        assertEquals(1, site.signIns)
    }

    @Test
    fun `signing out ends a refusal`() = runTest {
        val password = launched()
        attempt(password, CountingSite(Behavior.Refuses))
        password.forget()
        assertFalse(password.isRefused)
        assertFalse(mark.isSet)
        assertNull(password.email)
    }

    @Test
    fun `a mark without an account means nothing`() {
        store.delete()
        mark.set()
        assertFalse(launched().isRefused)
    }

    // Lost answers

    @Test
    fun `a password whose answer is lost is sent twice, whatever retries it`() = runTest {
        val password = launched()
        val site = CountingSite(Behavior.LosesAnswer)
        // The page's retry around the sign-in's own: they don't add up to six.
        repeat(3) { repeat(2) { attempt(password, site) } }
        assertEquals(2, site.signIns)
        assertFailsWith<KeptPasswordError.Unanswered> { password.signIn(site::signIn) }
        assertFalse(mark.isSet)
    }

    @Test
    fun `a lost answer is told as what was thrown`() = runTest {
        assertFailsWith<SocketTimeoutException> {
            launched().signIn(CountingSite(Behavior.LosesAnswer)::signIn)
        }
    }

    @Test
    fun `a button may send once more after lost answers, each time`() = runTest {
        val password = launched()
        val site = CountingSite(Behavior.LosesAnswer)
        repeat(3) { attempt(password, site) }
        repeat(2) {
            password.userAsked()
            repeat(3) { attempt(password, site) }
        }
        assertEquals(4, site.signIns)
    }

    @Test
    fun `lost answers are forgotten at the next launch`() = runTest {
        val site = CountingSite(Behavior.LosesAnswer)
        val password = launched()
        repeat(3) { attempt(password, site) }
        site.behavior = Behavior.Accepts
        launched().signIn(site::signIn)
        assertEquals(3, site.signIns)
    }

    @Test
    fun `an answer starts the count anew`() = runTest {
        val password = launched()
        val site = CountingSite(Behavior.LosesAnswer)
        attempt(password, site)
        site.behavior = Behavior.Accepts
        password.signIn(site::signIn)
        site.behavior = Behavior.LosesAnswer
        repeat(3) { attempt(password, site) }
        assertEquals(4, site.signIns)
    }

    @Test
    fun `a cancel after the request left counts as sent`() = runTest {
        val password = launched()
        val site = CountingSite(Behavior.Accepts).apply { held = CompletableDeferred() }
        repeat(2) {
            val job = launch { password.signIn(site::signIn) }
            runCurrent()
            job.cancelAndJoin()
        }
        assertEquals(2, site.signIns)
        assertFailsWith<KeptPasswordError.Unanswered> { password.signIn(site::signIn) }
    }

    // Several at once

    /** Five callers, of whom four wait when the site answers. */
    private suspend fun TestScope.fiveAtOnce(password: KeptPassword, site: CountingSite): List<Result<Unit>> {
        val answer = CompletableDeferred<Unit>()
        site.held = answer
        val callers = List(5) { async { attempt(password, site) } }
        runCurrent()
        assertEquals(1, site.signIns)
        answer.complete(Unit)
        return callers.awaitAll()
    }

    @Test
    fun `callers at once share an accepted sign-in`() = runTest {
        val site = CountingSite(Behavior.Accepts)
        assertTrue(fiveAtOnce(launched(), site).all { it.isSuccess })
        assertEquals(1, site.signIns)
    }

    @Test
    fun `callers at once share a refusal`() = runTest {
        val site = CountingSite(Behavior.Refuses)
        val failures = fiveAtOnce(launched(), site).map { it.exceptionOrNull() }
        assertEquals(List(5) { CountingSite.REFUSAL }, failures.map { (it as KeptPasswordError.Refused).words })
        assertEquals(1, site.signIns)
    }

    @Test
    fun `callers at once send a password whose answer is lost twice`() = runTest {
        val site = CountingSite(Behavior.LosesAnswer)
        val failures = fiveAtOnce(launched(), site).map { it.exceptionOrNull() }
        assertEquals(2, site.signIns)
        assertEquals(3, failures.count { it is KeptPasswordError.Unanswered })
    }

    @Test
    fun `a caller that stops waiting leaves the sign-in alone`() = runTest {
        val password = launched()
        val site = CountingSite(Behavior.Accepts).apply { held = CompletableDeferred() }
        val first = async { attempt(password, site) }
        val second = launch { password.signIn(site::signIn) }
        runCurrent()
        second.cancelAndJoin()
        site.held?.complete(Unit)
        assertTrue(first.await().isSuccess)
        assertEquals(1, site.signIns)
    }

    // The account changes while the answer is on its way

    @Test
    fun `a late refusal of the old password isn't held against the new one`() = runTest {
        val password = launched()
        assertFailsWith<KeptPasswordError.AccountChanged> {
            password.signIn {
                password.keep(new)
                SignInAnswer.Refused()
            }
        }
        assertFalse(password.isRefused)
        assertFalse(mark.isSet)
    }

    @Test
    fun `who waited for the old password's answer signs in with the new one`() = runTest {
        val password = launched()
        val site = CountingSite(Behavior.Refuses).apply { held = CompletableDeferred() }
        val sent = mutableListOf<Credentials>()
        val send: suspend (Credentials) -> SignInAnswer = { sent += it; site.signIn(it) }
        val callers = List(2) { async { runCatching { password.signIn(send) } } }
        runCurrent()
        password.keep(new)
        site.behavior = Behavior.Refuses
        site.held?.complete(Unit)
        val (first, second) = callers.awaitAll().map { it.exceptionOrNull() }
        assertTrue(first is KeptPasswordError.AccountChanged)
        assertTrue(second is KeptPasswordError.Refused)
        assertEquals(listOf(SAMPLE_ACCOUNT, new), sent)
    }

    // Without an account, and a storage that fails

    @Test
    fun `without a whole account nothing is sent`() = runTest {
        val site = CountingSite(Behavior.Accepts)
        store.save(Credentials(SAMPLE_EMAIL, ""))
        assertFailsWith<KeptPasswordError.NoAccount> { launched().signIn(site::signIn) }
        store.delete()
        assertFailsWith<KeptPasswordError.NoAccount> { launched().signIn(site::signIn) }
        assertEquals(0, site.signIns)
    }

    @Test
    fun `a refusal that can't be stored holds for this run, and signing out still works`() = runTest {
        val password = launched(BrokenMark())
        val site = CountingSite(Behavior.Refuses)
        repeat(3) { attempt(password, site) }
        assertEquals(1, site.signIns)
        assertTrue(password.isRefused)
        password.forget()
        assertFalse(password.isRefused)
    }

    @Test
    fun `an account that can't be saved leaves the refusal of the one before`() = runTest {
        val unsaved = object : CredentialStore by store {
            override fun save(credentials: Credentials) =
                throw CredentialStoreError.of("Saving the sample password", IllegalStateException())
        }
        val password = KeptPassword(unsaved, mark)
        attempt(password, CountingSite(Behavior.Refuses))
        assertFailsWith<CredentialStoreError> { password.keep(new) }
        assertTrue(password.isRefused)
        assertTrue(mark.isSet)
    }

    /** Before the save, so nobody is told they are signed in and then held back by a mark that stayed. */
    @Test
    fun `an account isn't saved while the old refusal can't be forgotten`() {
        assertFailsWith<CredentialStoreError> { launched(BrokenMark()).keep(new) }
        assertEquals(SAMPLE_ACCOUNT, store.load())
    }

    private class BrokenMark : RefusalMark {
        override val isSet = false

        override fun set() = throw CredentialStoreError.of("Noting", IllegalStateException())

        override fun clear() = throw CredentialStoreError.of("Forgetting", IllegalStateException())
    }
}
