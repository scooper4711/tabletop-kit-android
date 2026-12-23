package io.github.scooper4711.tabletopkit.accounts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The account, which never prints itself, and its store in memory. */
class CredentialsTest {
    private val account = Credentials(email = "player@example.com", password = "correct horse")

    @Test
    fun theAccountNeverPrintsItself() {
        val printed = listOf(account.toString(), "$account", listOf(account).toString(), Pair(account, 1).toString())
        for (text in printed) {
            assertFalse("player" in text || "example" in text || "correct" in text || "horse" in text, text)
        }
        assertEquals("Credentials(hidden)", account.toString())
    }

    @Test
    fun anAccountIsCompleteWithBothParts() {
        assertTrue(account.isComplete)
        assertFalse(account.copy(email = "").isComplete)
        assertFalse(account.copy(password = "").isComplete)
        assertEquals(Credentials("player@example.com", "correct horse"), account)
        assertNotEquals(account.copy(password = "other"), account)
    }

    @Test
    fun theStoreInMemoryKeepsAndForgets() {
        val store = InMemoryCredentialStore()
        assertNull(store.load())
        store.save(account)
        assertEquals(account, store.load())
        store.delete()
        assertNull(store.load())
        assertEquals(account, InMemoryCredentialStore(account).load())
    }
}
