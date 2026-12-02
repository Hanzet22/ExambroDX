package org.exambrodx

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashRecoveryTrackerTest {
    @Test
    fun javaAndNativeCrashesAreRecognized() {
        assertTrue(CrashRecoveryTracker.isCrashReason(ApplicationExitInfo.REASON_CRASH))
        assertTrue(CrashRecoveryTracker.isCrashReason(ApplicationExitInfo.REASON_CRASH_NATIVE))
    }

    @Test
    fun nonCrashExitResetsConsecutiveCrashCount() {
        assertEquals(0, CrashRecoveryTracker.nextStreak(1, ApplicationExitInfo.REASON_EXIT_SELF))
    }

    @Test
    fun crashIncrementsConsecutiveCrashCount() {
        assertEquals(2, CrashRecoveryTracker.nextStreak(1, ApplicationExitInfo.REASON_CRASH))
    }

    @Test
    fun anrIsNotCountedAsCrash() {
        assertFalse(CrashRecoveryTracker.isCrashReason(ApplicationExitInfo.REASON_ANR))
    }
}
