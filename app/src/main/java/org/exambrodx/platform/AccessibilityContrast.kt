package org.exambrodx.platform

import kotlin.math.max
import kotlin.math.min

/** WCAG relative-luminance contrast calculation for opaque sRGB ARGB colors. */
object AccessibilityContrast {
    fun ratio(foreground: Int, background: Int): Double {
        require(((foreground ushr 24) and 0xFF) == 0xFF &&
            ((background ushr 24) and 0xFF) == 0xFF) {
            "Contrast calculation requires opaque colors."
        }
        val first = luminance(foreground)
        val second = luminance(background)
        return (max(first, second) + 0.05) / (min(first, second) + 0.05)
    }

    fun meetsNormalText(foreground: Int, background: Int): Boolean =
        ratio(foreground, background) >= 4.5

    fun meetsLargeText(foreground: Int, background: Int): Boolean =
        ratio(foreground, background) >= 3.0

    private fun luminance(color: Int): Double {
        fun linear(channel: Int): Double {
            val value = channel / 255.0
            return if (value <= 0.04045) value / 12.92
            else Math.pow((value + 0.055) / 1.055, 2.4)
        }
        val red = linear((color ushr 16) and 0xFF)
        val green = linear((color ushr 8) and 0xFF)
        val blue = linear(color and 0xFF)
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue
    }
}
