package org.exambrodx.security

/**
 * Human-readable descriptions of Android-owned exam environment signals.
 * These values are informational; they are not a cheating or device-integrity verdict.
 */
object ExamEnvironmentPolicy {
    fun lockTaskModeLabel(androidState: Int): String = when (androidState) {
        0 -> "standard (not pinned)"
        1 -> "screen pinned (user can exit)"
        2 -> "managed lock task (DPC-controlled)"
        else -> "unknown Android lock-task state"
    }

    fun screenRecordingLabel(androidState: Int?): String = when (androidState) {
        null -> "no current OS recording-visibility signal"
        0 -> "app is not visible in Android screen recording"
        1 -> "app is visible in Android screen recording"
        else -> "unknown Android recording-visibility state"
    }
}
