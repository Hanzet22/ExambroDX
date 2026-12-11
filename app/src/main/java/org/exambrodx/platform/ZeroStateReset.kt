package org.exambrodx.platform

import android.app.Activity
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import android.net.Uri

/**
 * EDX Zero-State Reset (ZSR): return ExambroDX to the exact state of a freshly
 * downloaded install.
 *
 * Android's user-level ActivityManager.clearApplicationUserData() removes
 * every byte the application owns on the device (preferences, files, caches,
 * databases, WebView storage) and force-stops the process. The next launch
 * is therefore identical to a fresh install, which is strictly stronger than
 * the Clear website data action that only removes browser data. No device
 * administrator or device-owner right is involved.
 *
 * The optional ACTION_DELETE path hands the package to the system uninstaller
 * so the user can remove the application itself; the system always asks for
 * explicit confirmation on its own surface.
 */
object ZeroStateReset {
    sealed interface Result {
        data object ResetStarted : Result
        data object UninstallRequested : Result
        data object Unavailable : Result
    }

    fun wipeAllData(activity: Activity): Result {
        runCatching { activity.stopLockTask() }
        runCatching {
            (activity.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancelAll()
        }
        runCatching { activity.getSystemService(ShortcutManager::class.java)?.removeAllDynamicShortcuts() }
        val activityManager = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return Result.Unavailable
        return if (activityManager.clearApplicationUserData()) {
            Result.ResetStarted
        } else {
            Result.Unavailable
        }
    }

    fun requestSystemUninstall(activity: Activity): Result {
        return try {
            val intent = Intent(Intent.ACTION_DELETE)
                .setData(Uri.parse("package:${activity.packageName}"))
            activity.startActivity(intent)
            Result.UninstallRequested
        } catch (_: Exception) {
            Result.Unavailable
        }
    }
}
