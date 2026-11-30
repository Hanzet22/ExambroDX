package org.exambrodx.platform

import android.graphics.Color
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityContrastTest {
    @Test
    fun blackOnWhiteMeetsNormalTextContrast() {
        assertTrue(AccessibilityContrast.meetsNormalText(Color.BLACK, Color.WHITE))
    }

    @Test
    fun whiteOnPrimaryMeetsNormalTextContrast() {
        assertTrue(AccessibilityContrast.meetsNormalText(Color.WHITE, Color.rgb(36, 87, 197)))
    }

    @Test
    fun lowContrastPairDoesNotMeetNormalTextContrast() {
        assertFalse(AccessibilityContrast.meetsNormalText(Color.LTGRAY, Color.WHITE))
    }

    @Test(expected = IllegalArgumentException::class)
    fun translucentColorsAreRejected() {
        AccessibilityContrast.ratio(Color.TRANSPARENT, Color.WHITE)
    }
}
