package io.github.scooper4711.tabletopkit.accounts

import io.github.scooper4711.tabletopkit.files.StorageError

/**
 * Saving or removing the account failed. The operation names the password in the app's words (`AccountPurpose`).
 *
 * The failure is the class of what went wrong, never its message, and that exception is not kept as the cause: a
 * library's message can hold a path, and nothing of the account may reach a log through a stack trace. A
 * `StorageError`, not an `IOException`, so it is never shown as a lost connection.
 */
class CredentialStoreError private constructor(operation: String, failure: String) :
    StorageError(operation, failure) {
    companion object {
        /** The error for `operation`, naming only the class of `error`. */
        fun of(operation: String, error: Throwable): CredentialStoreError {
            val kind = error.javaClass
            return CredentialStoreError(operation, kind.simpleName.ifEmpty { kind.name })
        }
    }
}
