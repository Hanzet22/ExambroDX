package org.exambrodx.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZsrExitGateTest {
    @Test
    fun derivesStableTokenFromSecret() {
        assertEquals("57B23FAF74", ZsrExitGate.expectedToken("test-secret-1234567890"))
    }

    @Test
    fun usesFallbackSecretWhenBlank() {
        assertEquals("C2D0941C5F", ZsrExitGate.expectedToken(""))
        assertEquals("C2D0941C5F", ZsrExitGate.expectedToken("   "))
    }

    @Test
    fun acceptsTokenCaseInsensitiveAndTrimmed() {
        assertTrue(ZsrExitGate.tokenMatches("test-secret-1234567890", "57B23FAF74"))
        assertTrue(ZsrExitGate.tokenMatches("test-secret-1234567890", "  57b23faf74  "))
    }

    @Test
    fun rejectsWrongOrBlankToken() {
        assertFalse(ZsrExitGate.tokenMatches("test-secret-1234567890", "0000000000"))
        assertFalse(ZsrExitGate.tokenMatches("test-secret-1234567890", ""))
        assertFalse(ZsrExitGate.tokenMatches("test-secret-1234567890", "   "))
        assertFalse(ZsrExitGate.tokenMatches("", "57B23FAF74"))
    }
}
