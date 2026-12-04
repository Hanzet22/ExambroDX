package org.exambrodx.platform

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityContrastTest {
    @Test
    fun blackOnWhiteMeetsNormalTextContrast() {
        assertTrue(AccessibilityContrast.meetsNormalText(0xFF000000.toInt(), 0xFFFFFFFF.toInt()))
    }

    @Test
    fun whiteOnPrimaryMeetsNormalTextContrast() {
        assertTrue(AccessibilityContrast.meetsNormalText(0xFFFFFFFF.toInt(), 0xFF2457C5.toInt()))
    }

    @Test
    fun lowContrastPairDoesNotMeetNormalTextContrast() {
        assertFalse(AccessibilityContrast.meetsNormalText(0xFFCCCCCC.toInt(), 0xFFFFFFFF.toInt()))
    }

    @Test
    fun grayTextCanMeetLargeTextButNotNormalTextThreshold() {
        val gray = 0xFF777777.toInt()
        val white = 0xFFFFFFFF.toInt()
        assertTrue(AccessibilityContrast.meetsLargeText(gray, white))
        assertFalse(AccessibilityContrast.meetsNormalText(gray, white))
    }

    @Test(expected = IllegalArgumentException::class)
    fun translucentColorsAreRejected() {
        AccessibilityContrast.ratio(0x00000000, 0xFFFFFFFF.toInt())
    }
}
