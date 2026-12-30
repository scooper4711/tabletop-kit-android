package io.github.scooper4711.tabletopkit.drive.android

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

/** Whether the device has the Google services at all: without them, an app doesn't offer Drive. */
object GoogleServices {
    /** Services that are only out of date count as there: they update themselves, and it is "later" until then. */
    fun areThere(context: Context): Boolean =
        areThere(GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context))

    internal fun areThere(connection: Int): Boolean = connection !in MISSING

    private val MISSING = setOf(
        ConnectionResult.SERVICE_MISSING, ConnectionResult.SERVICE_DISABLED, ConnectionResult.SERVICE_INVALID
    )
}
