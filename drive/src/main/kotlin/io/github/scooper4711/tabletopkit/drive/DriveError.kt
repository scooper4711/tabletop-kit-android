package io.github.scooper4711.tabletopkit.drive

import java.io.IOException

/**
 * Why a call to the folder failed. The message is a fixed text for each code: it never shows an address, a file's
 * name, the token or Google's own words. **None of them means that a file is to be deleted on the device.**
 *
 * @property mayPass whether the same call can work a moment later; the folder has then tried several times already
 */
class DriveError(val code: Code, internal val mayPass: Boolean = false) : IOException(code.description) {
    enum class Code(val description: String) {
        SignInNeeded("Google asks for the user's permission again."),
        Refused("Google Drive doesn't let the app in."),
        OtherAccount("The Google account has changed."),
        Full("The user's Google Drive is full."),
        NotThere("The file isn't in Google Drive anymore."),
        TooLarge("The file is larger than the app takes."),
        Offline("The device has no internet connection."),
        Unreachable("Google Drive could not be reached."),
        Busy("Google Drive asks the app to wait."),
        Unreadable("Google Drive gave an answer the app doesn't understand.")
    }

    override fun toString(): String = "DriveError($code)"
}
