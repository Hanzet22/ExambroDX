package org.exambrodx

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashRecoveryPolicyTest {
    private val mainProcess = "org.exambrodx"

    private fun exit(
        reason: Int,
        timestamp: Long,
        processName: String = mainProcess
    ) = CrashRecoveryPolicy.ExitRecord(processName, reason, timestamp)

    @Test
    fun twoConsecutiveJavaCrashesTriggerRecovery() {
        val result = CrashRecoveryPolicy.crashTimestampToNotify(
            records = listOf(
                exit(ApplicationExitInfo.REASON_CRASH, 300L),
                exit(ApplicationExitInfo.REASON_CRASH, 200L)
            ),
            currentProcessName = mainProcess,
            baselineTimestamp = 100L,
            lastNotifiedTimestamp = -1L
        )

        assertEquals(300L, result)
    }

    @Test
    fun nativeCrashCountsAsCrash() {
        val result = CrashRecoveryPolicy.crashTimestampToNotify(
            records = listOf(
                exit(ApplicationExitInfo.REASON_CRASH_NATIVE, 300L),
                exit(ApplicationExitInfo.REASON_CRASH, 200L)
            ),
            currentProcessName = mainProcess,
            baselineTimestamp = 100L,
            lastNotifiedTimestamp = -1L
        )

        assertEquals(300L, result)
    }

    @Test
    fun oneCrashIsNotEnough() {
        val result = CrashRecoveryPolicy.crashTimestampToNotify(
            records = listOf(exit(ApplicationExitInfo.REASON_CRASH, 300L)),
            currentProcessName = mainProcess,
            baselineTimestamp = 100L,
            lastNotifiedTimestamp = -1L
        )

        assertNull(result)
    }

    @Test
    fun nonCrashExitBreaksTheConsecutiveCrashSequence() {
        val result = CrashRecoveryPolicy.crashTimestampToNotify(
            records = listOf(
                exit(ApplicationExitInfo.REASON_CRASH, 300L),
                exit(ApplicationExitInfo.REASON_EXIT_SELF, 200L),
                exit(ApplicationExitInfo.REASON_CRASH, 100L)
            ),
            currentProcessName = mainProcess,
            baselineTimestamp = 0L,
            lastNotifiedTimestamp = -1L
        )

        assertNull(result)
    }

    @Test
    fun exitsFromOtherProcessesAreIgnored() {
        val result = CrashRecoveryPolicy.crashTimestampToNotify(
            records = listOf(
                exit(ApplicationExitInfo.REASON_CRASH, 400L, "org.exambrodx:other"),
                exit(ApplicationExitInfo.REASON_CRASH, 300L),
                exit(ApplicationExitInfo.REASON_EXIT_SELF, 200L, "org.exambrodx:other")
            ),
            currentProcessName = mainProcess,
            baselineTimestamp = 100L,
            lastNotifiedTimestamp = -1L
        )

        assertNull(result)
    }

    @Test
    fun oldExitHistoryBeforeFeatureBaselineIsIgnored() {
        val result = CrashRecoveryPolicy.crashTimestampToNotify(
            records = listOf(
                exit(ApplicationExitInfo.REASON_CRASH, 90L),
                exit(ApplicationExitInfo.REASON_CRASH, 80L)
            ),
            currentProcessName = mainProcess,
            baselineTimestamp = 100L,
            lastNotifiedTimestamp = -1L
        )

        assertNull(result)
    }

    @Test
    fun alreadyNotifiedCrashIsNotShownAgain() {
        val result = CrashRecoveryPolicy.crashTimestampToNotify(
            records = listOf(
                exit(ApplicationExitInfo.REASON_CRASH, 300L),
                exit(ApplicationExitInfo.REASON_CRASH, 200L)
            ),
            currentProcessName = mainProcess,
            baselineTimestamp = 100L,
            lastNotifiedTimestamp = 300L
        )

        assertNull(result)
    }

    @Test
    fun anrIsNotClassifiedAsCrash() {
        assertFalse(CrashRecoveryPolicy.isCrashReason(ApplicationExitInfo.REASON_ANR))
        assertTrue(CrashRecoveryPolicy.isCrashReason(ApplicationExitInfo.REASON_CRASH))
        assertTrue(CrashRecoveryPolicy.isCrashReason(ApplicationExitInfo.REASON_CRASH_NATIVE))
    }
}
