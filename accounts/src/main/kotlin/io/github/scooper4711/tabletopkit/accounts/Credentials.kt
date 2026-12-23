package io.github.scooper4711.tabletopkit.accounts

import java.util.concurrent.atomic.AtomicReference

/**
 * A site account's email address and password. `toString` shows neither, so they can't reach a log, an exception's
 * message or a test's failure message.
 */
data class Credentials(val email: String, val password: String) {
    val isComplete: Boolean
        get() = email.isNotEmpty() && password.isNotEmpty()

    override fun toString(): String = "Credentials(hidden)"
}

/**
 * Where the account is kept between launches. The real one is `SealedCredentialFile`, with a key in the Android
 * Keystore.
 */
interface CredentialStore {
    fun load(): Credentials?

    fun save(credentials: Credentials)

    fun delete()
}

/** Keeps the account in memory only. For an app's demo mode and for tests. */
class InMemoryCredentialStore(credentials: Credentials? = null) : CredentialStore {
    private val stored = AtomicReference(credentials)

    override fun load(): Credentials? = stored.get()

    override fun save(credentials: Credentials) {
        stored.set(credentials)
    }

    override fun delete() {
        stored.set(null)
    }
}
