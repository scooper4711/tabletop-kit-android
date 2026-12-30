package io.github.scooper4711.tabletopkit.drive

/**
 * Google's part of a device, which knows whether the user lets the app into its folder. It never opens a window: that
 * is the app's to do, when the user taps for it. What goes wrong is an answer too, never an exception.
 */
interface DriveGrants {
    /** Asks for a token that lets the app do what `scope` names, and nothing else. */
    suspend fun ask(scope: String): DriveGrant

    /**
     * Has the device throw a token away, so that the next answer brings another one. That it failed shows by the same
     * token coming back.
     */
    suspend fun forget(token: String)

    companion object {
        /** The app's own hidden folder: not one of the user's files, and not who the user is. */
        const val FOLDER_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    }
}

/** What Google answered. */
sealed interface DriveGrant {
    /** @property scopes what the user has allowed, which can be less than was asked for */
    class Given(val token: String, val scopes: Set<String>) : DriveGrant {
        /** The token stays out of a log. */
        override fun toString(): String = "Given"
    }

    /** Only the user can go on: Google wants to show them a window, or they closed it. */
    data object NeedsUser : DriveGrant

    /** @property status Google's number for what went wrong, from its list of common status codes */
    data class Failed(val status: Int) : DriveGrant
}
