package org.exambrodx

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.exambrodx.platform.AccessibilityContrast
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceContrastTest {
    private val schemes = listOf(
        "Light" to LightScheme,
        "IpsBlack" to IpsBlackScheme,
        "AmoledBlack" to AmoledBlackScheme,
        "SuperAmoledBlack" to SuperAmoledBlackScheme,
        "BlackNormal" to BlackNormalScheme,
        "HighContrastDark" to HighContrastDarkScheme,
        "HighContrastLight" to HighContrastLightScheme
    )

    private fun assertReadable(foreground: Color, background: Color) {
        assertTrue(
            AccessibilityContrast.meetsNormalText(foreground.toArgb(), background.toArgb())
        )
    }

    @Test
    fun everySchemeMeetsNormalTextContrastOnCoreSurfaces() {
        schemes.forEach { (_, scheme) ->
            assertReadable(scheme.onBackground, scheme.background)
            assertReadable(scheme.onSurface, scheme.surface)
            assertReadable(scheme.onSurfaceVariant, scheme.surfaceVariant)
            assertReadable(scheme.onPrimary, scheme.primary)
            assertReadable(scheme.onPrimaryContainer, scheme.primaryContainer)
            assertReadable(scheme.onSecondary, scheme.secondary)
        }
    }

    @Test
    fun errorTextStaysReadableOnSurfacesAndAsForeground() {
        schemes.forEach { (_, scheme) ->
            assertReadable(scheme.onError, scheme.error)
            assertReadable(scheme.error, scheme.background)
            assertReadable(scheme.error, scheme.surface)
        }
    }
}
