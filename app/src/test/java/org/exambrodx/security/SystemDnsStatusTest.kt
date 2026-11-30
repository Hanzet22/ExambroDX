package org.exambrodx.security

import org.exambrodx.network.SystemDnsStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemDnsStatusTest {
    @Test
    fun missingActiveNetworkIsReportedWithoutInventingDnsState() {
        val status = SystemDnsStatus.from(null)

        assertFalse(status.privateDnsActive)
        assertNull(status.privateDnsServerName)
        assertTrue(status.description.contains("no active network"))
        assertTrue(status.description.contains("Android connectivity"))
    }
}
