package org.exambrodx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExamTimeoutWarningTest {
    @Test
    fun warnsFiveMinutesBeforeTimeout() {
        assertEquals("session.time_warning_5m", examTimeoutWarningKey(300))
    }

    @Test
    fun warnsOneMinuteBeforeTimeout() {
        assertEquals("session.time_warning_1m", examTimeoutWarningKey(60))
    }

    @Test
    fun staysSilentOutsideWarningMarks() {
        assertNull(examTimeoutWarningKey(299))
        assertNull(examTimeoutWarningKey(61))
        assertNull(examTimeoutWarningKey(59))
        assertNull(examTimeoutWarningKey(1))
        assertNull(examTimeoutWarningKey(0))
        assertNull(examTimeoutWarningKey(-1))
    }
}
