package org.exambrodx

import org.junit.Assert.assertEquals
import org.junit.Test

class ExamBridgeSnapshotTest {
    @Test
    fun updateStoresSnapshotFields() {
        ExamBridgeSnapshot.update(
            status = "Exam page loaded",
            currentUrl = "https://exam.example/session",
            allowedHostCount = 3,
            originHost = "exam.example",
            nativePolicyEngine = true
        )

        val snapshot = ExamBridgeSnapshot.read()
        assertEquals("Exam page loaded", snapshot.status)
        assertEquals("https://exam.example/session", snapshot.currentUrl)
        assertEquals(3, snapshot.allowedHostCount)
        assertEquals("exam.example", snapshot.originHost)
        assertEquals(ExamBridgeSnapshot.ENGINE_NATIVE, snapshot.policyEngine)
    }

    @Test
    fun updateNormalizesMissingUrlAndNegativeHostCount() {
        ExamBridgeSnapshot.update(
            status = "Waiting",
            currentUrl = null,
            allowedHostCount = -4,
            originHost = null,
            nativePolicyEngine = false
        )

        val snapshot = ExamBridgeSnapshot.read()
        assertEquals("", snapshot.currentUrl)
        assertEquals(0, snapshot.allowedHostCount)
        assertEquals("", snapshot.originHost)
        assertEquals(ExamBridgeSnapshot.ENGINE_KOTLIN_FALLBACK, snapshot.policyEngine)
    }
}
