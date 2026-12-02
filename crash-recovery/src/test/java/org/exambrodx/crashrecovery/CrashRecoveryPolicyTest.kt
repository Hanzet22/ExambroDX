package org.exambrodx.crashrecovery

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrashRecoveryPolicyTest {
    private val process = "org.exambrodx"
    private fun record(reason: Int, timestamp: Long, name: String = process) =
        CrashRecoveryPolicy.ExitRecord(name, reason, timestamp)

    @Test fun twoConsecutiveCrashesAreDetected() {
        assertEquals(300L, CrashRecoveryPolicy.newestConsecutiveCrash(
            listOf(record(ApplicationExitInfo.REASON_CRASH, 300), record(ApplicationExitInfo.REASON_CRASH, 200)),
            process, 100, -1
        ))
    }

    @Test fun nativeCrashCounts() {
        assertEquals(300L, CrashRecoveryPolicy.newestConsecutiveCrash(
            listOf(record(ApplicationExitInfo.REASON_CRASH_NATIVE, 300), record(ApplicationExitInfo.REASON_CRASH, 200)),
            process, 100, -1
        ))
    }

    @Test fun oneCrashIsInsufficient() {
        assertNull(CrashRecoveryPolicy.newestConsecutiveCrash(
            listOf(record(ApplicationExitInfo.REASON_CRASH, 300)), process, 100, -1
        ))
    }

    @Test fun normalExitBreaksSequence() {
        assertNull(CrashRecoveryPolicy.newestConsecutiveCrash(
            listOf(record(ApplicationExitInfo.REASON_CRASH, 300), record(ApplicationExitInfo.REASON_EXIT_SELF, 200), record(ApplicationExitInfo.REASON_CRASH, 100)),
            process, 0, -1
        ))
    }

    @Test fun otherProcessIsIgnored() {
        assertNull(CrashRecoveryPolicy.newestConsecutiveCrash(
            listOf(record(ApplicationExitInfo.REASON_CRASH, 300, "$process:worker"), record(ApplicationExitInfo.REASON_CRASH, 200)),
            process, 100, -1
        ))
    }

    @Test fun oldHistoryIsIgnored() {
        assertNull(CrashRecoveryPolicy.newestConsecutiveCrash(
            listOf(record(ApplicationExitInfo.REASON_CRASH, 90), record(ApplicationExitInfo.REASON_CRASH, 80)),
            process, 100, -1
        ))
    }

    @Test fun notifiedCrashIsNotRepeated() {
        assertNull(CrashRecoveryPolicy.newestConsecutiveCrash(
            listOf(record(ApplicationExitInfo.REASON_CRASH, 300), record(ApplicationExitInfo.REASON_CRASH, 200)),
            process, 100, 300
        ))
    }

    @Test fun anrDoesNotCountAsCrash() {
        assertNull(CrashRecoveryPolicy.newestConsecutiveCrash(
            listOf(record(ApplicationExitInfo.REASON_ANR, 300), record(ApplicationExitInfo.REASON_CRASH, 200)),
            process, 100, -1
        ))
    }
}
