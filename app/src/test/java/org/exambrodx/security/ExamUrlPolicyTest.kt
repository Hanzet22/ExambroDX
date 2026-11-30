package org.exambrodx.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamUrlPolicyTest {
    @Test fun acceptsHttpsOnDefaultPort() {
        assertNotNull(ExamUrlPolicy.parseInitialUrl("https://exam.example/login"))
    }

    @Test fun rejectsCleartextAndScriptSchemes() {
        assertTrue(ExamUrlPolicy.parseInitialUrl("http://exam.example") == null)
        assertTrue(ExamUrlPolicy.parseInitialUrl("javascript:alert(1)") == null)
    }

    @Test fun rejectsUserInfoAndNonDefaultPorts() {
        assertTrue(ExamUrlPolicy.parseInitialUrl("https://user:pass@exam.example/") == null)
        assertTrue(ExamUrlPolicy.parseInitialUrl("https://exam.example:8443/") == null)
    }

    @Test fun onlyAllowsExactStartingHost() {
        val (_, origin) = ExamUrlPolicy.parseInitialUrl("https://exam.example/start")!!
        assertTrue(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example/next", origin))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example.attacker.test/", origin))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://other.example/", origin))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("http://exam.example/", origin))
    }
}
