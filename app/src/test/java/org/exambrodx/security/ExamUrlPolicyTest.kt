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

    @Test fun preservesQueryAndFragmentWhileNormalizingDotSegments() {
        val parsed = ExamUrlPolicy.parseInitialUrl(
            "https://EXAM.example:443/a/../paper?attempt=7#section"
        )
        assertNotNull(parsed)
        assertEquals("exam.example", parsed?.second?.host)
        assertEquals(443, parsed?.second?.port)
        assertEquals("/paper", parsed?.first?.rawPath)
        assertEquals("attempt=7", parsed?.first?.rawQuery)
        assertEquals("section", parsed?.first?.rawFragment)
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

    @Test fun detectsLegacyIdnaSharpSMappingForNativeCrossCheck() {
        val parsed = ExamUrlPolicy.parseInitialUrl("https://faß.de/")
        assertNotNull(parsed)
        assertEquals("fass.de", parsed?.second?.host)
    }

    @Test fun canonicalizesInternationalizedDomainNames() {
        assertEquals("xn--bcher-kva.example", ExamUrlPolicy.parseAllowedHost("bücher.example"))
        assertEquals(
            "xn--bcher-kva.example",
            ExamUrlPolicy.parseInitialUrl("https://bücher.example/exam")?.second?.host
        )
    }

    @Test fun rejectsBackslashesAndMalformedAuthorities() {
        assertNull(ExamUrlPolicy.parseInitialUrl("https://exam.example\\\\@attacker.test/"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://user@exam.example/"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://exam.example:444/"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://%65xample.example/"))
        assertNull(ExamUrlPolicy.parseAllowedHost("exam..example"))
        assertNull(ExamUrlPolicy.parseAllowedHost("exam.example."))
        assertNull(ExamUrlPolicy.parseAllowedHost("exam_example.test"))
        assertNull(ExamUrlPolicy.parseAllowedHost("%65xample.test"))
        assertNull(ExamUrlPolicy.parseAllowedHost("127.0.0.1"))
        assertNull(ExamUrlPolicy.parseAllowedHost("2130706433"))
        assertNull(ExamUrlPolicy.parseAllowedHost("0x7f000001"))
        assertNull(ExamUrlPolicy.parseAllowedHost("0x"))
        assertNull(ExamUrlPolicy.parseAllowedHost("example.123"))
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
