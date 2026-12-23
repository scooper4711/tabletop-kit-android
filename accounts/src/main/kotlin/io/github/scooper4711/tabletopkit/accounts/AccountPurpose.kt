package io.github.scooper4711.tabletopkit.accounts

/**
 * What an app's sealed account is for. A file opens only for the purpose it was sealed for, so an app must never change
 * the text once it has saved an account: the user would have to sign in again.
 */
class AccountPurpose(
    /** The app and the site, as in "org.example.app: example.org account". ASCII, since each byte of it counts. */
    text: String,
    /** The words for the password in a failure's message, as in "the example.org password". */
    val password: String
) {
    init {
        require(text.isNotEmpty() && text.all { it in ' '..'~' }) { "An account's purpose is printable ASCII text" }
    }

    /** The text, then a zero byte, which no text holds, so that what follows can't be taken for more of it. */
    internal val sealedBytes: ByteArray = text.toByteArray(Charsets.US_ASCII) + 0
}
