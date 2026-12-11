package org.exambrodx.platform

import android.app.Activity
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import android.net.Uri
import android.os.Build
import java.io.File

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
        runCatching { releasePersistedUriGrants(activity) }
        runCatching { deleteAppSpecificExternalStorage(activity) }
        runCatching { activity.stopLockTask() }
        runCatching {
            (activity.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancelAll()
        }
        runCatching { activity.getSystemService(ShortcutManager::class.java)?.removeAllDynamicShortcuts() }
        runCatching { clearClipboard(activity) }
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

    /**
     * clearApplicationUserData() does not remove OBB expansion files, and on
     * some OEM builds it leaves app-specific external directories on
     * removable media untouched. Delete every app-owned external root by hand
     * before the system wipe so the reset cannot leave residue behind.
     */
    private fun deleteAppSpecificExternalStorage(activity: Activity) {
        val roots = sequence<File?> {
            yieldAll(activity.getExternalFilesDirs(null).asSequence())
            yieldAll(activity.getExternalCacheDirs().asSequence())
            yieldAll(activity.obbDirs.asSequence())
        }
        roots.filterNotNull().forEach { root ->
            if (root.exists()) root.deleteRecursively()
        }
    }

    /**
     * The system wipe does not touch the shared clipboard, so anything a
     * student copied out of the exam would survive. Clear it explicitly:
     * clearPrimaryClip on API 33+, otherwise overwrite with an empty clip.
     */
    private fun clearClipboard(activity: Activity) {
        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }

    /**
     * The system clears persisted URI grants during the wipe; releasing them
     * first is defensive and keeps SAF access from lingering if the system
     * wipe is refused.
     */
    private fun releasePersistedUriGrants(activity: Activity) {
        val resolver = activity.contentResolver
        resolver.persistedUriPermissions.forEach { permission ->
            resolver.releasePersistableUriPermission(
                permission.uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }
}
