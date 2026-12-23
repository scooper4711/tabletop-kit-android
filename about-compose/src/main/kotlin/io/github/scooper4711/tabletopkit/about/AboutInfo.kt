package io.github.scooper4711.tabletopkit.about

/**
 * What differs from app to app in the About screen (tabletop-kit's `AboutInfo`); Paizo's notices are this module's.
 *
 * The licenses are read from the app's assets when the screen opens, and a folder without any shows no list, without a
 * word: an app whose content needs its licenses shipped checks in its build that they are there.
 */
data class AboutInfo(
    val appName: String,
    /** One line saying what the app is. */
    val tagline: String,
    /** One line for each kind of third-party content the app ships, with its license. */
    val credits: List<String>,
    /** Where to reach the author, which the Community Use Policy requires. */
    val contactUrl: String,
    val privacyUrl: String,
    /** Where to leave a tip. Empty leaves the note and the link out, for a store that doesn't allow them. */
    val tipUrl: String,
    /** The assets folder with the full texts of the licenses, a file each, named as its title. */
    val licensesFolder: String
)
