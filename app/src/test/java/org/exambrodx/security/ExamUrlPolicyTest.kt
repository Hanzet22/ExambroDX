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
        assertTrue(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example/next", allowed))
        assertTrue(ExamUrlPolicy.allowsMainFrameNavigation("https://login.example/auth", allowed))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example.attacker.test/", allowed))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("http://exam.example/", allowed))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://attacker.test/", allowed))
    }

    @Test fun proctorBlocklistWinsOverAllowlist() {
        val blocked = setOf("evil.test")
        assertTrue(ExamUrlPolicy.blocksMainFrameNavigation("https://evil.test/exam", blocked))
        assertTrue(ExamUrlPolicy.blocksMainFrameNavigation("https://EVIL.test:443/exam?x=1", blocked))
        assertFalse(ExamUrlPolicy.blocksMainFrameNavigation("https://login.evil.test/", blocked))
        assertFalse(ExamUrlPolicy.blocksMainFrameNavigation("https://example.com/", blocked))
        assertFalse(ExamUrlPolicy.blocksMainFrameNavigation("https://evil.test/", setOf("*.evil.test", "evil.test.", "not a host")))
        assertFalse(ExamUrlPolicy.blocksMainFrameNavigation("not a url", blocked))
    }

    @Test fun sessionOriginPinsTheOpenedHost() {
        assertTrue(ExamUrlPolicy.allowsSessionOrigin("https://exam.example/next?step=2", "EXAM.example"))
        assertFalse(ExamUrlPolicy.allowsSessionOrigin("https://login.example/exam", "exam.example"))
        assertFalse(ExamUrlPolicy.allowsSessionOrigin("http://exam.example/", "exam.example"))
        assertFalse(ExamUrlPolicy.allowsSessionOrigin("https://exam.example/", "attacker.test"))
        assertFalse(ExamUrlPolicy.allowsSessionOrigin("https://exam.example/", "not a host"))
        assertFalse(ExamUrlPolicy.allowsSessionOrigin("not a url", "exam.example"))
    }

    @Test fun rejectsNumericAndNonAsciiHostFormsInKotlinFallback() {
        for (url in listOf(
            "https://127.0.0.1/",
            "https://2130706433/",
            "https://0x7f000001/",
            "https://example.123/",
            "https://example.0x/",
            "https://[::1]/",
            "https://faß.de/"
        )) {
            assertNull(url, ExamUrlPolicy.parseInitialUrl(url))
        }
        assertNotNull(ExamUrlPolicy.parseInitialUrl("HTTPS://EXAMPLE.COM/"))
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
