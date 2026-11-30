package org.exambrodx.security

import org.junit.Assert.assertEquals
import org.junit.Test

class ExamEnvironmentPolicyTest {
    @Test
    fun distinguishesStandardPinnedAndManagedLockTaskModes() {
        assertEquals("standard (not pinned)", ExamEnvironmentPolicy.lockTaskModeLabel(0))
        assertEquals("screen pinned (user can exit)", ExamEnvironmentPolicy.lockTaskModeLabel(1))
        assertEquals("managed lock task (DPC-controlled)", ExamEnvironmentPolicy.lockTaskModeLabel(2))
    }

    @Test
    fun describesScreenRecordingVisibilityWithoutClaimingNoRecording() {
        assertEquals("app is not visible in Android screen recording", ExamEnvironmentPolicy.screenRecordingLabel(0))
        assertEquals("app is visible in Android screen recording", ExamEnvironmentPolicy.screenRecordingLabel(1))
        assertEquals("no current OS recording-visibility signal", ExamEnvironmentPolicy.screenRecordingLabel(null))
    }

    @Test
    fun unknownPlatformStatesRemainExplicit() {
        assertEquals("unknown Android lock-task state", ExamEnvironmentPolicy.lockTaskModeLabel(99))
        assertEquals("unknown Android recording-visibility state", ExamEnvironmentPolicy.screenRecordingLabel(99))
    }
}
