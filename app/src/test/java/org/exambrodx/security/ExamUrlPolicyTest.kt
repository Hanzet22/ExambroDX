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

    @Test fun rejectsMalformedDnsLabelsBeforeInitialNavigation() {
        val invalidUrls = listOf(
            "https://-exam.example/",
            "https://exam-.example/",
            "https://exam..example/",
            "https://a".plus("a".repeat(63)).plus(".example/")
        )
        invalidUrls.forEach { candidate ->
            assertNull("Expected malformed host to be rejected: $candidate", ExamUrlPolicy.parseInitialUrl(candidate))
        }
    }

    @Test fun rejectsUserInfoAndNonDefaultPorts() {
        assertNull(ExamUrlPolicy.parseInitialUrl("https://user:pass@exam.example/"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://@exam.example/"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://exam.example:8443/"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://exam.example./"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://bad_host.example/"))
        assertNull(ExamUrlPolicy.parseInitialUrl("https://bücher.example/"))
    }

    @Test fun exactHostAllowlistRejectsHostnameLookalikes() {
        val allowed = setOf("exam.example", "login.example")
        assertTrue(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example/next", allowed))
        assertTrue(ExamUrlPolicy.allowsMainFrameNavigation("https://login.example/auth", allowed))
        assertTrue(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example/auth", setOf("EXAM.EXAMPLE")))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example/auth", setOf("*.example")))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example.attacker.test/", allowed))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("http://exam.example/", allowed))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://attacker.test/", allowed))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://exam.example./", allowed))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("https://@exam.example/", allowed))
    }

    @Test fun allowedHostInputMustBeAnExactHostname() {
        assertEquals("exam.example", ExamUrlPolicy.parseAllowedHost("exam.example"))
        assertNull(ExamUrlPolicy.parseAllowedHost("*.example.com"))
        assertNull(ExamUrlPolicy.parseAllowedHost("https://exam.example"))
        assertNull(ExamUrlPolicy.parseAllowedHost("exam.example/path"))
        assertNull(ExamUrlPolicy.parseAllowedHost("exam.example:8443"))
        assertNull(ExamUrlPolicy.parseAllowedHost("user@exam.example"))
        assertNull(ExamUrlPolicy.parseAllowedHost("bad_host.example"))
        assertNull(ExamUrlPolicy.parseAllowedHost("exam.example."))
        assertNull(ExamUrlPolicy.parseAllowedHost("bücher.example"))
    }

    @Test fun rejectsDnsLabelsOutsideAsciiHostnameSyntax() {
        val invalidHosts = listOf(
            "-exam.example",
            "exam-.example",
            "exam..example",
            "exam.example#fragment",
            "exam.example?query"
        )
        invalidHosts.forEach { candidate ->
            assertNull("Expected invalid hostname to be rejected: $candidate", ExamUrlPolicy.parseAllowedHost(candidate))
        }
    }

    @Test fun rejectsDnsNamesBeyondLabelAndTotalLengthLimits() {
        assertNull(ExamUrlPolicy.parseAllowedHost("a".repeat(64) + ".example"))
        assertNull(ExamUrlPolicy.parseAllowedHost((1..4).joinToString(".") { "a".repeat(63) }))
    }

    @Test fun acceptsCaseInsensitiveHostnameAndNormalizesIt() {
        assertEquals("exam.example", ExamUrlPolicy.parseAllowedHost(" EXAM.EXAMPLE "))
    }
}
