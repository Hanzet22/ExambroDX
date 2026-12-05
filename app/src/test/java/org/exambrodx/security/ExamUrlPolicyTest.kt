package org.exambrodx.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamUrlPolicyTest {
    @Test fun acceptsHttpsOnDefaultPort() {
        assertNotNull(ExamUrlPolicy.parseInitialUrl("https://exam.example/login"))
    }

    @Test fun rejectsCleartextAndScriptSchemes() {
        assertNull(ExamUrlPolicy.parseInitialUrl("http://exam.example"))
        assertNull(ExamUrlPolicy.parseInitialUrl("javascript:alert(1)"))
    }

    @Test fun rejectsUserInfoAndNonDefaultPorts() {
        assertNull(ExamUrlPolicy.parseInitialUrl("https://user:pass@exam.example/"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://exam.example:8443/"))
    }

    @Test fun exactHostAllowlistRejectsHostnameLookalikes() {
        val allowed = setOf("exam.example", "login.example")
        assertTrue(ExamUrlPolicy.allowsNavigation("https://exam.example/next", allowed))
        assertTrue(ExamUrlPolicy.allowsNavigation("https://login.example/auth", allowed))
        assertFalse(ExamUrlPolicy.allowsNavigation("https://exam.example.attacker.test/", allowed))
        assertFalse(ExamUrlPolicy.allowsNavigation("http://exam.example/", allowed))
        assertFalse(ExamUrlPolicy.allowsNavigation("https://attacker.test/", allowed))
        assertFalse(ExamUrlPolicy.allowsNavigation("https://user@exam.example/", allowed))
        assertFalse(ExamUrlPolicy.allowsNavigation("https://exam.example:8443/", allowed))
    }

    @Test fun allowedHostInputMustBeAnExactHostname() {
        assertEquals("exam.example", ExamUrlPolicy.parseAllowedHost("exam.example"))
        assertNull(ExamUrlPolicy.parseAllowedHost("*.example.com"))
        assertNull(ExamUrlPolicy.parseAllowedHost("https://exam.example"))
        assertNull(ExamUrlPolicy.parseAllowedHost("exam.example/path"))
        assertNull(ExamUrlPolicy.parseAllowedHost("exam.example:8443"))
        assertNull(ExamUrlPolicy.parseAllowedHost("user@exam.example"))
    }
}
