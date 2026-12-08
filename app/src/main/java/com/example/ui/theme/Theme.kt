package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.model.AccentTheme
import com.example.model.ThemeMode

private fun accentPair(accent: AccentTheme, isDark: Boolean): Pair<Color, Color> {
    return when (accent) {
        AccentTheme.CYAN -> if (isDark) CyanPrimary to CyanContainer else Color(0xFF006874) to Color(0xFF97F0FF)
        AccentTheme.EMERALD -> if (isDark) EmeraldPrimary to EmeraldContainer else Color(0xFF047857) to Color(0xFFD1FAE5)
        AccentTheme.AMBER -> if (isDark) AmberPrimary to AmberContainer else Color(0xFFB45309) to Color(0xFFFEF3C7)
        AccentTheme.VIOLET -> if (isDark) VioletPrimary to VioletContainer else Color(0xFF6D28D9) to Color(0xFFEDE9FE)
        AccentTheme.CRIMSON -> if (isDark) CrimsonPrimary to CrimsonContainer else Color(0xFFBE123C) to Color(0xFFFFE4E6)
        AccentTheme.DYNAMIC -> CyanPrimary to CyanContainer
    }
}

fun buildLauncherColorScheme(
    themeMode: ThemeMode,
    accentTheme: AccentTheme,
    systemDark: Boolean,
    dynamicDark: ColorScheme? = null,
    dynamicLight: ColorScheme? = null,
    customAccentHex: Long = 0xFF00E5FFL,
    customBackgroundHex: Long = 0xFF070C18L,
    customSurfaceHex: Long = 0xFF10192DL
): ColorScheme {
    if (themeMode == ThemeMode.CUSTOM) {
        val accent = Color(customAccentHex.toInt())
        val bg = Color(customBackgroundHex.toInt())
        val surf = Color(customSurfaceHex.toInt())
        val bgLum = (bg.red * 0.299f + bg.green * 0.587f + bg.blue * 0.114f)
        val isDarkCustom = bgLum < 0.5f
        val accentLum = (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f)
        val onAccent = if (accentLum > 0.55f) Color(0xFF081018) else Color.White

        return if (isDarkCustom) {
            val surfVar = Color(
                red = (surf.red + 0.05f).coerceAtMost(1f),
                green = (surf.green + 0.05f).coerceAtMost(1f),
                blue = (surf.blue + 0.06f).coerceAtMost(1f),
                alpha = 1f
            )
            darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accent.copy(alpha = 0.26f),
                onPrimaryContainer = Color.White,
                secondary = accent.copy(alpha = 0.8f),
                tertiary = AmberPrimary,
                background = bg,
                onBackground = DarkOnSurface,
                surface = surf,
                onSurface = DarkOnSurface,
                surfaceVariant = surfVar,
                onSurfaceVariant = DarkOnSurfaceVariant,
                error = SemanticError
            )
        } else {
            val surfVar = Color(
                red = (surf.red - 0.05f).coerceAtLeast(0f),
                green = (surf.green - 0.05f).coerceAtLeast(0f),
                blue = (surf.blue - 0.04f).coerceAtLeast(0f),
                alpha = 1f
            )
            lightColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accent.copy(alpha = 0.18f),
                onPrimaryContainer = Color(0xFF0E1726),
                secondary = accent.copy(alpha = 0.85f),
                tertiary = AmberPrimary,
                background = bg,
                onBackground = LightOnSurface,
                surface = surf,
                onSurface = LightOnSurface,
                surfaceVariant = surfVar,
                onSurfaceVariant = LightOnSurfaceVariant,
                error = SemanticError
            )
        }
    }

    val effectiveDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED, ThemeMode.CUSTOM -> true
        ThemeMode.SYSTEM -> systemDark
    }

    if (accentTheme == AccentTheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = if (effectiveDark) dynamicDark else dynamicLight
        if (dyn != null) {
            return if (themeMode == ThemeMode.AMOLED) {
                dyn.copy(
                    background = AmoledBackground,
                    surface = AmoledSurface,
                    surfaceVariant = AmoledSurfaceVariant
                )
            } else {
                dyn
            }
        }
    }

    val (primary, container) = accentPair(accentTheme, effectiveDark)

    return when {
        themeMode == ThemeMode.AMOLED -> darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF00141A),
            primaryContainer = container,
            onPrimaryContainer = Color.White,
            secondary = primary.copy(alpha = 0.8f),
            tertiary = AmberPrimary,
            background = AmoledBackground,
            onBackground = DarkOnSurface,
            surface = AmoledSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = AmoledSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceVariant,
            error = SemanticError
        )
        effectiveDark -> darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF00141A),
            primaryContainer = container,
            onPrimaryContainer = Color.White,
            secondary = primary.copy(alpha = 0.8f),
            tertiary = AmberPrimary,
            background = DarkBackground,
            onBackground = DarkOnSurface,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceVariant,
            error = SemanticError
        )
        else -> lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = container,
            onPrimaryContainer = Color(0xFF0E1726),
            secondary = primary.copy(alpha = 0.85f),
            tertiary = AmberPrimary,
            background = LightBackground,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightOnSurfaceVariant,
            error = SemanticError
        )
    }
}

@Composable
fun ZLauncherTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentTheme: AccentTheme = AccentTheme.CYAN,
    customAccentHex: Long = 0xFF00E5FFL,
    customBackgroundHex: Long = 0xFF070C18L,
    customSurfaceHex: Long = 0xFF10192DL,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current
    val dynamicDark = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicDarkColorScheme(context) else null
    val dynamicLight = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicLightColorScheme(context) else null

    val colorScheme = buildLauncherColorScheme(
        themeMode = themeMode,
        accentTheme = accentTheme,
        systemDark = systemDark,
        dynamicDark = dynamicDark,
        dynamicLight = dynamicLight,
        customAccentHex = customAccentHex,
        customBackgroundHex = customBackgroundHex,
        customSurfaceHex = customSurfaceHex
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZLauncherTypography,
        content = content
    )
}
