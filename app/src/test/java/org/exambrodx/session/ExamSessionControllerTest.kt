package org.exambrodx.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamSessionControllerTest {
    @Test
    fun startsWithNormalizedExamHost() {
        val controller = ExamSessionController()

        assertTrue(controller.start(" EXAM.EXAMPLE "))
        assertEquals(ExamSessionPhase.ACTIVE, controller.phase)
        assertEquals("exam.example", controller.snapshot.host)
    }

    @Test
    fun rejectsBlankHostAndDuplicateStart() {
        val controller = ExamSessionController()

        assertFalse(controller.start("  "))
        assertTrue(controller.start("exam.example"))
        assertFalse(controller.start("other.example"))
        assertEquals("exam.example", controller.snapshot.host)
    }

    @Test
    fun endClearsHostAndResetReturnsToIdle() {
        val controller = ExamSessionController()
        assertTrue(controller.start("exam.example"))

        assertTrue(controller.end())
        assertEquals(ExamSessionPhase.ENDED, controller.phase)
        assertNull(controller.snapshot.host)
        assertFalse(controller.start("next.example"))
        assertFalse(controller.isActive)

        assertTrue(controller.reset())
        assertEquals(ExamSessionPhase.IDLE, controller.phase)
    }

    @Test
    fun cannotEndIdleOrResetActiveSession() {
        val controller = ExamSessionController()

        assertFalse(controller.end())
        assertFalse(controller.reset())
        assertTrue(controller.start("exam.example"))
        assertFalse(controller.reset())
    }

    @Test
    fun rejectsNonHostnameSessionIdentifiers() {
        val controller = ExamSessionController()

        assertFalse(controller.start("https://exam.example"))
        assertFalse(controller.start("*.example"))
        assertFalse(controller.start("exam_bad.example"))
        assertFalse(controller.start("exam.example:8443"))
        assertEquals(ExamSessionPhase.IDLE, controller.phase)
        assertNull(controller.snapshot.host)
    }
}
