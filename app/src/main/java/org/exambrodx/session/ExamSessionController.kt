package org.exambrodx.session

import org.exambrodx.security.ExamUrlPolicy

enum class ExamSessionPhase {
    IDLE,
    ACTIVE,
    ENDED
}

data class ExamSessionSnapshot(
    val phase: ExamSessionPhase,
    val host: String? = null
)

/**
 * In-memory exam session state. It intentionally stores no credentials,
 * answers, page contents, cookies, or persistent session history.
 */
class ExamSessionController {
    var snapshot: ExamSessionSnapshot = ExamSessionSnapshot(ExamSessionPhase.IDLE)
        private set

    val phase: ExamSessionPhase
        get() = snapshot.phase

    val isActive: Boolean
        get() = phase == ExamSessionPhase.ACTIVE

    fun start(exactHost: String): Boolean {
        val host = ExamUrlPolicy.parseAllowedHost(exactHost) ?: return false
        if (phase != ExamSessionPhase.IDLE) return false
        snapshot = ExamSessionSnapshot(ExamSessionPhase.ACTIVE, host)
        return true
    }

    fun end(): Boolean {
        if (!isActive) return false
        snapshot = ExamSessionSnapshot(ExamSessionPhase.ENDED)
        return true
    }

    fun reset(): Boolean {
        if (phase != ExamSessionPhase.ENDED) return false
        snapshot = ExamSessionSnapshot(ExamSessionPhase.IDLE)
        return true
    }
}
