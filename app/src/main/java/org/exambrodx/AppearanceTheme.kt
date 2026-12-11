package org.exambrodx

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.isSystemInDarkTheme

internal enum class AppearanceProfile(
    val title: String,
    val description: String
) {
    IPS_BLACK("IPS Black", "Deep charcoal surfaces with restrained blue accents."),
    AMOLED_BLACK("AMOLED Black", "Pure-black canvas with clear elevated surfaces."),
    SUPER_AMOLED_BLACK("Super AMOLED Black", "Pure-black canvas with brighter accents and stronger surface separation."),
    LIGHT("Light", "Bright neutral surfaces."),
    HIGH_CONTRAST("High Contrast", "High-separation foregrounds, controls and focus states."),
    BLACK_NORMAL("Black Normal", "Near-black surfaces with conventional dark-theme contrast."),
    DYNAMIC_COLOR("Dynamic Color System", "Uses the Android wallpaper palette when available."),
    FOLLOW_APP_DEFAULT("Follow App Default", "Follows the device's app/system appearance.")
}

internal enum class NativeTypefaceProfile(val title: String) {
    SYSTEM_DEFAULT("System default"),
    SIMPLEX_SANS("SimpleX Sans"),
    AMARNA("Amarna"),
    PAPERLOGY("Paperlogy"),
    OLD_NEWSPAPER("Old Newspaper"),
    ORBIX("Orbix"),
    TORONTO("Toronto"),
    HS_LUNA_OBSCURA("HS Luna Obscura")
}

@Composable
internal fun ExambroDxTheme(
    profile: AppearanceProfile,
    nativeTypefaceProfile: NativeTypefaceProfile,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val colors = when (profile) {
        AppearanceProfile.IPS_BLACK -> IpsBlackScheme
        AppearanceProfile.AMOLED_BLACK -> AmoledBlackScheme
        AppearanceProfile.SUPER_AMOLED_BLACK -> SuperAmoledBlackScheme
        AppearanceProfile.LIGHT -> LightScheme
        AppearanceProfile.HIGH_CONTRAST -> if (systemDark) HighContrastDarkScheme else HighContrastLightScheme
        AppearanceProfile.BLACK_NORMAL -> BlackNormalScheme
        AppearanceProfile.DYNAMIC_COLOR -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (systemDark) BlackNormalScheme else LightScheme
        AppearanceProfile.FOLLOW_APP_DEFAULT -> if (systemDark) BlackNormalScheme else LightScheme
    }
    MaterialTheme(
        colorScheme = colors,
        typography = nativeTypography(nativeTypefaceProfile),
        shapes = ExambroShapes,
        content = content
    )
}

internal object ExambroSpacing {
    val xSmall = 4.dp
    val small = 8.dp
    val medium = 12.dp
    val large = 16.dp
    val xLarge = 24.dp
    val xxLarge = 32.dp
}

internal fun nativeTypefaceFamily(profile: NativeTypefaceProfile): FontFamily =
    when (profile) {
        NativeTypefaceProfile.SYSTEM_DEFAULT -> FontFamily.Default
        NativeTypefaceProfile.SIMPLEX_SANS -> FontFamily(Font(R.font.simplex_sans_regular))
        NativeTypefaceProfile.AMARNA -> FontFamily(Font(R.font.amarna_regular))
        NativeTypefaceProfile.PAPERLOGY -> FontFamily(Font(R.font.paperlogy_regular))
        NativeTypefaceProfile.OLD_NEWSPAPER -> FontFamily(Font(R.font.old_newspaper_regular))
        NativeTypefaceProfile.ORBIX -> FontFamily(Font(R.font.orbix_regular))
        NativeTypefaceProfile.TORONTO -> FontFamily(Font(R.font.toronto_regular))
        NativeTypefaceProfile.HS_LUNA_OBSCURA -> FontFamily(Font(R.font.hs_luna_obscura_regular))
    }

internal fun supportsDynamicColor(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.S

@Composable
private fun nativeTypography(profile: NativeTypefaceProfile): Typography {
    val base = MaterialTheme.typography
    if (profile == NativeTypefaceProfile.SYSTEM_DEFAULT) return base
    val family = nativeTypefaceFamily(profile)

    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family)
    )
}

private val ExambroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

internal val LightScheme = lightColorScheme(
    primary = Color(0xFF2457C5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF071B49),
    secondary = Color(0xFF465B83),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF151B2B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF151B2B),
    surfaceVariant = Color(0xFFE9EDF5),
    onSurfaceVariant = Color(0xFF414B5E),
    outline = Color(0xFF68758A),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF)
)

internal val IpsBlackScheme = darkColorScheme(
    primary = Color(0xFF9ABEFF),
    onPrimary = Color(0xFF09234D),
    primaryContainer = Color(0xFF1D3B68),
    onPrimaryContainer = Color(0xFFD9E5FF),
    secondary = Color(0xFFB7C8E7),
    onSecondary = Color(0xFF202D43),
    background = Color(0xFF10151D),
    onBackground = Color(0xFFF0F3FA),
    surface = Color(0xFF151C26),
    onSurface = Color(0xFFF0F3FA),
    surfaceVariant = Color(0xFF252F3C),
    onSurfaceVariant = Color(0xFFD0D9E7),
    outline = Color(0xFF9AA9BC),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

internal val AmoledBlackScheme = darkColorScheme(
    primary = Color(0xFFB5C8FF),
    onPrimary = Color(0xFF102B60),
    primaryContainer = Color(0xFF294780),
    onPrimaryContainer = Color(0xFFDCE2FF),
    secondary = Color(0xFFC1C7D8),
    onSecondary = Color(0xFF292E3D),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF17191F),
    onSurfaceVariant = Color(0xFFE0E2EB),
    outline = Color(0xFF9BA3B5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

internal val SuperAmoledBlackScheme = darkColorScheme(
    primary = Color(0xFF8FC7FF),
    onPrimary = Color(0xFF002F4D),
    primaryContainer = Color(0xFF004A70),
    onPrimaryContainer = Color(0xFFC9E7FF),
    secondary = Color(0xFF8CE8D4),
    onSecondary = Color(0xFF00382F),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF050505),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF111A20),
    onSurfaceVariant = Color(0xFFE0F1F7),
    outline = Color(0xFF9CC5D5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

internal val BlackNormalScheme = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF102F60),
    primaryContainer = Color(0xFF294777),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = Color(0xFFC0C7D5),
    onSecondary = Color(0xFF29303D),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE6E1E5),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFE6E1E5),
    surfaceVariant = Color(0xFF2B2B2B),
    onSurfaceVariant = Color(0xFFD0C9D2),
    outline = Color(0xFF938F99),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410)
)

internal val HighContrastDarkScheme = darkColorScheme(
    primary = Color(0xFFFFFF00),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF242400),
    onPrimaryContainer = Color(0xFFFFFFA8),
    secondary = Color(0xFF00FFFF),
    onSecondary = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF171717),
    onSurfaceVariant = Color(0xFFFFFFFF),
    outline = Color(0xFFFFFFFF),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF000000)
)

internal val HighContrastLightScheme = lightColorScheme(
    primary = Color(0xFF001F8A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2E8FF),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF004D4D),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE8E8E8),
    onSurfaceVariant = Color(0xFF000000),
    outline = Color(0xFF333333),
    error = Color(0xFF8B0000),
    onError = Color(0xFFFFFFFF)
)
