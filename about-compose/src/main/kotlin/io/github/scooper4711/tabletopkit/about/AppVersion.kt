package io.github.scooper4711.tabletopkit.about

import android.content.Context

/** Which build of the app this is, for a tester to copy into a report. */
internal data class AppVersion(val name: String, val build: Long) {
    companion object {
        /** The installed app's own, so no app has to hand it in; null when its build gave it no name. */
        fun of(context: Context): AppVersion? {
            val app = context.packageManager.getPackageInfo(context.packageName, 0)
            return app.versionName?.takeIf { it.isNotEmpty() }?.let { AppVersion(it, app.longVersionCode) }
        }
    }
}
