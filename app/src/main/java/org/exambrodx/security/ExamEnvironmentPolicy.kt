package org.exambrodx.security

import android.app.ActivityManager

/**
 * Human-readable descriptions of Android-owned exam environment signals.
 * These values are informational; they are not a cheating or device-integrity verdict.
 */
object ExamEnvironmentPolicy {
    fun lockTaskModeLabel(androidState: Int): String = when (androidState) {
        ActivityManager.LOCK_TASK_MODE_NONE -> "standard (not pinned)"
        ActivityManager.LOCK_TASK_MODE_LOCKED -> "managed lock task (DPC-controlled)"
        ActivityManager.LOCK_TASK_MODE_PINNED -> "screen pinned (user can exit)"
        else -> "unknown Android lock-task state"
    }

    fun screenRecordingLabel(androidState: Int?): String = when (androidState) {
        null -> "no current OS recording-visibility signal"
        0 -> "app is not visible in Android screen recording"
        1 -> "app is visible in Android screen recording"
        else -> "unknown Android recording-visibility state"
    }
}
