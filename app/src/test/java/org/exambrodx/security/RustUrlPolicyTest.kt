package org.exambrodx.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RustUrlPolicyTest {
    @Test
    fun policyAllowsExactHostAndRejectsLookalikes() {
        assertTrue(RustUrlPolicy.allowsMainFrameNavigation(
            "https://exam.example/path", setOf("exam.example")
        ))
        assertFalse(RustUrlPolicy.allowsMainFrameNavigation(
            "https://evil-exam.example/path", setOf("exam.example")
        ))
    }
}
