package org.exambrodx.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings

/**
 * User-invoked screen-pinning entry point.
 *
 * A normal application cannot silently force managed Lock Task Mode.
 * startLockTask() enters user-controlled screen pinning unless an authorized
 * device-owner DPC has allowlisted this package for managed Lock Task Mode.
 */
object AppPinning {
    sealed interface Result {
        data object Requested : Result
        data object Unavailable : Result
    }

    fun request(activity: Activity): Result {
        return try {
            activity.startLockTask()
            Result.Requested
        } catch (_: SecurityException) {
            Result.Unavailable
        } catch (_: IllegalStateException) {
            Result.Unavailable
        }
    }

    fun openPinningHelp(activity: Activity) {
        val intent = Intent(Settings.ACTION_SETTINGS)
        try {
            activity.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Settings entry points vary by Android build; no fallback service is started.
        }
    }
}
