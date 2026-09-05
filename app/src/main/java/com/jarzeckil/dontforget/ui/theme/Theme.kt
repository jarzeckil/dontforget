package com.jarzeckil.dontforget.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jarzeckil.dontforget.data.AppSettings
import com.jarzeckil.dontforget.data.SettingsStore

private val DarkColorScheme = darkColorScheme(
    primary = FallbackDarkPrimary,
    secondary = FallbackDarkSecondary,
    tertiary = FallbackDarkTertiary,
    surface = FallbackDarkSurface,
    surfaceContainer = FallbackDarkSurfaceContainer,
    surfaceContainerLow = FallbackDarkSurfaceContainerLow,
    surfaceContainerHigh = FallbackDarkSurfaceContainerHigh,
    onSurface = FallbackDarkOnSurface,
    onSurfaceVariant = FallbackDarkOnSurfaceVariant,
    outline = FallbackDarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = FallbackLightPrimary,
    secondary = FallbackLightSecondary,
    tertiary = FallbackLightTertiary,
    surface = FallbackLightSurface,
    surfaceContainer = FallbackLightSurfaceContainer,
    surfaceContainerLow = FallbackLightSurfaceContainerLow,
    surfaceContainerHigh = FallbackLightSurfaceContainerHigh,
    onSurface = FallbackLightOnSurface,
    onSurfaceVariant = FallbackLightOnSurfaceVariant,
    outline = FallbackLightOutline
)

private val AppShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(36.dp)
)

@Composable
fun DontForgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val settingsStore = remember(context) { SettingsStore(context) }
    val settings by settingsStore.settings.collectAsState(initial = AppSettings())
    val baseColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    // Dynamic colors remain available to cards and accents. When the setting is
    // disabled, only the page/chrome surfaces are replaced with calm neutral
    // system-like tones so the screen is less visually saturated.
    val colorScheme = if (settings.dynamicAppBackground) {
        baseColorScheme
    } else {
        val neutral = if (darkTheme) DarkColorScheme else LightColorScheme
        baseColorScheme.copy(
            surface = neutral.surface,
            surfaceContainer = neutral.surfaceContainer,
            surfaceContainerLow = neutral.surfaceContainerLow,
            surfaceContainerHigh = neutral.surfaceContainerHigh,
            onSurface = neutral.onSurface,
            onSurfaceVariant = neutral.onSurfaceVariant,
            outline = neutral.outline
        )
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
