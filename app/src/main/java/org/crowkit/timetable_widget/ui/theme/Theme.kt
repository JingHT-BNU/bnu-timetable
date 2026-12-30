package org.crowkit.timetable_widget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = BnuBlue,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = BnuBlueLight,
    onPrimaryContainer = BnuBlueDark,
    secondary = androidx.compose.ui.graphics.Color(0xFF3F6FA8),
    onSecondary = androidx.compose.ui.graphics.Color.White,
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFFD4E3FF),
    onSecondaryContainer = BnuBlueDark,
    tertiary = androidx.compose.ui.graphics.Color(0xFF00696E),
    onTertiary = androidx.compose.ui.graphics.Color.White,
    tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF9CF0F5),
    onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF002022),
    background = AppLightBackground,
    onBackground = AppLightOnSurface,
    surface = AppLightSurface,
    onSurface = AppLightOnSurface,
    surfaceVariant = AppLightSurfaceVariant,
    onSurfaceVariant = AppLightOnSurfaceVariant,
    outline = AppLightOutline,
    outlineVariant = androidx.compose.ui.graphics.Color(0xFFC7D2E0),
    surfaceContainerLowest = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
    surfaceContainerLow = androidx.compose.ui.graphics.Color(0xFFF1F5FA),
    surfaceContainer = androidx.compose.ui.graphics.Color(0xFFECF1F8),
    surfaceContainerHigh = androidx.compose.ui.graphics.Color(0xFFE7EDF5),
    surfaceContainerHighest = androidx.compose.ui.graphics.Color(0xFFE1E8F1),
)

private val DarkColors = darkColorScheme(
    primary = BnuBlueNight,
    onPrimary = BnuBlueDark,
    primaryContainer = androidx.compose.ui.graphics.Color(0xFF00497F),
    onPrimaryContainer = BnuBlueLight,
    secondary = androidx.compose.ui.graphics.Color(0xFFA9C7FF),
    onSecondary = androidx.compose.ui.graphics.Color(0xFF00315B),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFF284A73),
    onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFD4E3FF),
    tertiary = androidx.compose.ui.graphics.Color(0xFF80D4DA),
    onTertiary = androidx.compose.ui.graphics.Color(0xFF003739),
    tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF004F53),
    onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF9CF0F5),
    background = AppDarkBackground,
    onBackground = AppDarkOnSurface,
    surface = AppDarkSurface,
    onSurface = AppDarkOnSurface,
    surfaceVariant = AppDarkSurfaceVariant,
    onSurfaceVariant = AppDarkOnSurfaceVariant,
    outline = AppDarkOutline,
    outlineVariant = androidx.compose.ui.graphics.Color(0xFF3A4758),
    surfaceContainerLowest = androidx.compose.ui.graphics.Color(0xFF0C1118),
    surfaceContainerLow = androidx.compose.ui.graphics.Color(0xFF141B24),
    surfaceContainer = androidx.compose.ui.graphics.Color(0xFF1A222D),
    surfaceContainerHigh = androidx.compose.ui.graphics.Color(0xFF202A36),
    surfaceContainerHighest = androidx.compose.ui.graphics.Color(0xFF273240),
)

/** 应用主题：北师大蓝，不跟随系统动态取色，保证品牌色一致。 */
@Composable
fun BnuTimetableTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
