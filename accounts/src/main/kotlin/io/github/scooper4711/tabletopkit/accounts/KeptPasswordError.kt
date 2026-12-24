package io.github.scooper4711.tabletopkit.accounts

/** How a site answered a sign-in. */
sealed class SignInAnswer {
    data object Accepted : SignInAnswer()

    /**
     * The site didn't let the account in, with its own words if it had any. Only for an answer the app recognizes as
     * a refusal; for any other, such as an outage page, the app throws.
     */
    data class Refused(val words: String = "") : SignInAnswer()
}

/** Why the kept password wasn't sent, or didn't help. An app may say it in words of its own. */
sealed class KeptPasswordError(message: String) : Exception(message) {
    /** No account is kept. */
    class NoAccount : KeptPasswordError("Signing in failed: no account is set up.")

    /** The site refused the password, now (with its own words, if any) or earlier (empty). */
    class Refused(val words: String = "") : KeptPasswordError(
        if (words.isEmpty()) {
            "Signing in failed: the email address and password weren't accepted. Update your password under Accounts."
        } else {
            "Signing in failed: “$words” Update your password under Accounts."
        }
    )

    /** The password was sent as often as it may be without an answer. */
    class Unanswered : KeptPasswordError("Signing in failed: the site didn't answer. Try again later.")

    /** The user signed in or out while the answer was on its way, so it says nothing about the account now kept. */
    class AccountChanged : KeptPasswordError("Signing in failed: the account has changed meanwhile.")
}
