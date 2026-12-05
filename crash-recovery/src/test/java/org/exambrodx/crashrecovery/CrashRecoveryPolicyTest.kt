package org.exambrodx.crashrecovery

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrashRecoveryPolicyTest {
    private val process = "org.exambrodx"
    private fun record(
        reason: Int,
        timestamp: Long,
        pid: Int = timestamp.toInt(),
        name: String = process
    ) = CrashRecoveryPolicy.ExitRecord(name, pid, reason, timestamp)

    private fun evaluate(
        records: List<CrashRecoveryPolicy.ExitRecord>,
        baseline: Long = 0L,
        notified: Long = -1L
    ) = CrashRecoveryPolicy.newestConsecutiveCrash(records, process, baseline, notified)

    @Test fun twoConsecutiveCrashesAreDetected() {
        assertEquals(300L, evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH, 300, pid = 300),
            record(ApplicationExitInfo.REASON_CRASH, 200, pid = 200)
        ), baseline = 100))
    }

    @Test fun nativeCrashCounts() {
        assertEquals(300L, evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH_NATIVE, 300, pid = 300),
            record(ApplicationExitInfo.REASON_CRASH, 200, pid = 200)
        ), baseline = 100))
    }

    @Test fun duplicateResourceExitForSamePidDoesNotBreakCrashSequence() {
        assertEquals(335L, evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH, 320, pid = 2861),
            record(ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE, 335, pid = 2861),
            record(ApplicationExitInfo.REASON_CRASH, 200, pid = 2281)
        ), baseline = 100))
    }

    @Test fun twoCrashRecordsForSamePidCountAsOneProcessCrash() {
        assertNull(evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH, 320, pid = 2861),
            record(ApplicationExitInfo.REASON_CRASH_NATIVE, 335, pid = 2861)
        ), baseline = 100))
    }

    @Test fun differentPidResourceExitBreaksCrashSequence() {
        assertNull(evaluate(listOf(
            record(ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE, 350, pid = 350),
            record(ApplicationExitInfo.REASON_CRASH, 300, pid = 300),
            record(ApplicationExitInfo.REASON_CRASH, 200, pid = 200)
        ), baseline = 100))
    }

    @Test fun oneCrashIsInsufficient() {
        assertNull(evaluate(listOf(record(ApplicationExitInfo.REASON_CRASH, 300)), baseline = 100))
    }

    @Test fun normalExitBreaksSequence() {
        assertNull(evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH, 300),
            record(ApplicationExitInfo.REASON_EXIT_SELF, 200),
            record(ApplicationExitInfo.REASON_CRASH, 100)
        )))
    }

    @Test fun otherProcessIsIgnored() {
        assertNull(evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH, 300, name = "$process:worker"),
            record(ApplicationExitInfo.REASON_CRASH, 200)
        ), baseline = 100))
    }

    @Test fun historyBeforeFeatureBaselineIsIgnored() {
        assertNull(evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH, 90),
            record(ApplicationExitInfo.REASON_CRASH, 80)
        ), baseline = 100))
    }

    @Test fun crashesBeforeLastNotificationAreIgnored() {
        assertNull(evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH, 300),
            record(ApplicationExitInfo.REASON_CRASH, 200)
        ), baseline = 100, notified = 200))
    }

    @Test fun twoNewCrashesAfterNotificationTriggerRecovery() {
        assertEquals(500L, evaluate(listOf(
            record(ApplicationExitInfo.REASON_CRASH, 500),
            record(ApplicationExitInfo.REASON_CRASH, 400),
            record(ApplicationExitInfo.REASON_CRASH, 300)
        ), baseline = 100, notified = 300))
    }

    @Test fun anrDoesNotCountAsCrash() {
        assertNull(evaluate(listOf(
            record(ApplicationExitInfo.REASON_ANR, 300),
            record(ApplicationExitInfo.REASON_CRASH, 200)
        ), baseline = 100))
    }

    @Test fun api29FallbackRequiresTwoRecentUncaughtCrashes() {
        assertEquals(
            900L,
            CrashRecoveryPolicy.newestFallbackCrash(
                timestamps = listOf(800L, 900L),
                baselineTimestamp = 700L,
                lastNotifiedTimestamp = 700L,
                nowTimestamp = 1_000L,
                maxAgeMs = 500L
            )
        )
    }

    @Test fun api29FallbackDoesNotTriggerForOneCrash() {
        assertNull(
            CrashRecoveryPolicy.newestFallbackCrash(
                timestamps = listOf(900L),
                baselineTimestamp = 700L,
                lastNotifiedTimestamp = 700L,
                nowTimestamp = 1_000L,
                maxAgeMs = 500L
            )
        )
    }

    @Test fun api29FallbackIgnoresMarkersBeforeBaselineOrNotification() {
        assertNull(
            CrashRecoveryPolicy.newestFallbackCrash(
                timestamps = listOf(600L, 800L, 900L),
                baselineTimestamp = 700L,
                lastNotifiedTimestamp = 850L,
                nowTimestamp = 1_000L,
                maxAgeMs = 500L
            )
        )
    }

    @Test fun api29FallbackIgnoresStaleAndFutureMarkers() {
        assertNull(
            CrashRecoveryPolicy.newestFallbackCrash(
                timestamps = listOf(100L, 1_100L),
                baselineTimestamp = 0L,
                lastNotifiedTimestamp = -1L,
                nowTimestamp = 1_000L,
                maxAgeMs = 500L
            )
        )
    }

    @Test fun api29FallbackDeduplicatesTimestamps() {
        assertNull(
            CrashRecoveryPolicy.newestFallbackCrash(
                timestamps = listOf(800L, 800L, 900L),
                baselineTimestamp = 700L,
                lastNotifiedTimestamp = 850L,
                nowTimestamp = 1_000L,
                maxAgeMs = 500L
            )
        )
    }
}
