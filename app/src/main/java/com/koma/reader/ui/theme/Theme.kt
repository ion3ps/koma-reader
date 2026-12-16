package com.koma.reader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.koma.reader.data.model.ThemeMode

private val InkDarkBackground = Color(0xFF0D0F12)
private val InkSurfaceLow = Color(0xFF13161B)
private val InkSurface = Color(0xFF181C22)
private val InkSurfaceHigh = Color(0xFF20252D)
private val InkSurfaceHighest = Color(0xFF282E38)

private val FallbackDarkColors = darkColorScheme(
    primary = Color(0xFF6ED8B4),
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF144B3B),
    onPrimaryContainer = Color(0xFFA7F3D8),
    secondary = Color(0xFFB5C9C1),
    onSecondary = Color(0xFF1E332C),
    secondaryContainer = Color(0xFF2A3A35),
    onSecondaryContainer = Color(0xFFD2E7DF),
    background = InkDarkBackground,
    onBackground = Color(0xFFECEFF2),
    surface = InkDarkBackground,
    onSurface = Color(0xFFECEFF2),
    surfaceVariant = InkSurfaceHigh,
    onSurfaceVariant = Color(0xFF9EA7B3),
    surfaceContainerLowest = Color(0xFF090B0D),
    surfaceContainerLow = InkSurfaceLow,
    surfaceContainer = InkSurface,
    surfaceContainerHigh = InkSurfaceHigh,
    surfaceContainerHighest = InkSurfaceHighest,
    outline = Color(0xFF47505C),
    outlineVariant = Color(0xFF2A313B)
)

private val FallbackLightColors = lightColorScheme(
    primary = Color(0xFF156952),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBCEFD9),
    onPrimaryContainer = Color(0xFF002117),
    secondary = Color(0xFF4A6058),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5E6DF),
    onSecondaryContainer = Color(0xFF0C2019),
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF14171A),
    surface = Color(0xFFF6F7F9),
    onSurface = Color(0xFF14171A),
    surfaceVariant = Color(0xFFE7EAEF),
    onSurfaceVariant = Color(0xFF565E68),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F3F6),
    surfaceContainer = Color(0xFFECEFF3),
    surfaceContainerHigh = Color(0xFFE5E9EE),
    surfaceContainerHighest = Color(0xFFDCE1E8),
    outline = Color(0xFF8C949E),
    outlineVariant = Color(0xFFD4DAE2)
)

val KomaTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 17.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.5.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.5.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.35.sp
    )
)

@Composable
fun KomaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    oledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val context = LocalContext.current
    var colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val dynamic = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (darkTheme) {
                // Keep Material You dynamic accent tokens while grounding surfaces in crisp ink-charcoal
                dynamic.copy(
                    background = InkDarkBackground,
                    surface = InkDarkBackground,
                    surfaceContainerLowest = Color(0xFF090B0D),
                    surfaceContainerLow = InkSurfaceLow,
                    surfaceContainer = InkSurface,
                    surfaceContainerHigh = InkSurfaceHigh,
                    surfaceContainerHighest = InkSurfaceHighest,
                    outlineVariant = Color(0xFF2B313B)
                )
            } else {
                dynamic.copy(
                    background = Color(0xFFF6F7F9),
                    surface = Color(0xFFF6F7F9),
                    surfaceContainerLowest = Color(0xFFFFFFFF),
                    surfaceContainerLow = Color(0xFFF1F3F6),
                    surfaceContainer = Color(0xFFECEFF3),
                    surfaceContainerHigh = Color(0xFFE5E9EE)
                )
            }
        }
        darkTheme -> FallbackDarkColors
        else -> FallbackLightColors
    }

    if (darkTheme && oledBlack) {
        colorScheme = colorScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF090A0C),
            surfaceContainer = Color(0xFF101216),
            surfaceContainerHigh = Color(0xFF181B20),
            outlineVariant = Color(0xFF22262E)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KomaTypography,
        content = content
    )
}
