/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package me.kavishdevar.librepods.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val ColorScheme.sectionHeader: Color
    get() = onBackground.copy(alpha = 0.6f)

private val AppleDarkColorScheme = darkColorScheme(
    surfaceContainer = Color(0xFF000000), // for some reason background is not used as the background in gmail and settings app, but surfacecontainer, so using that
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceDim = Color(0x40888888),
    primary = Color(0xFF0091FF),
    secondaryContainer = Color(0xFF366AA8),
    onSecondaryContainer = Color(0xFF0091FF),
    onPrimary = Color(0xFFFFFFFF)
)

private val AppleLightColorScheme = lightColorScheme(
    surfaceContainer = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceDim = Color(0x40D9D9D9),
    secondaryContainer = Color(0xFF6BC0FF),
    onSecondaryContainer = Color(0xFF0088FF),
    primary = Color(0xFF0088FF),
    onPrimary = Color(0xFFFFFFFF)
)

// One UI: grey page with white rounded cards in light mode, black page with dark grey cards in dark mode
private val OneUILightColorScheme = lightColorScheme(
    surfaceContainer = Color(0xFFF6F6F6),
    background = Color(0xFFF6F6F6),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    onSurfaceVariant = Color(0xFF757575),
    surfaceDim = Color(0x14000000),
    surfaceBright = Color(0xFFFFFFFF),
    primary = Color(0xFF0381FE),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF0060C7),
    secondaryContainer = Color(0xFFE6E6E6),
    onSecondaryContainer = Color(0xFF000000),
    tertiaryContainer = Color(0xFFDCEBFF),
    outlineVariant = Color(0xFFE3E3E3),
    outline = Color(0xFFBDBDBD),
    // Roles One UI has no equivalent for, kept neutral/blue so Material components never show the baseline purple
    secondary = Color(0xFF5E5E5E),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF0381FE),
    onTertiary = Color(0xFFFFFFFF),
    onTertiaryContainer = Color(0xFF0060C7),
    surfaceVariant = Color(0xFFEDEDED),
    surfaceTint = Color(0xFF0381FE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAFA),
    surfaceContainerHigh = Color(0xFFEFEFEF),
    surfaceContainerHighest = Color(0xFFE8E8E8),
    inverseSurface = Color(0xFF2B2B2B),
    inverseOnSurface = Color(0xFFF5F5F5),
    inversePrimary = Color(0xFF3E91FF),
    error = Color(0xFFE5352B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF8C1D18),
    primaryFixed = Color(0xFFDCEBFF),
    onPrimaryFixed = Color(0xFF00305F),
    secondaryFixed = Color(0xFFE6E6E6),
    onSecondaryFixed = Color(0xFF1A1A1A),
    tertiaryFixed = Color(0xFFDCEBFF),
    onTertiaryFixed = Color(0xFF00305F)
)

private val OneUIDarkColorScheme = darkColorScheme(
    surfaceContainer = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF171717),
    onSurface = Color(0xFFFAFAFA),
    onSurfaceVariant = Color(0xFF9A9A9A),
    surfaceDim = Color(0x1FFFFFFF),
    surfaceBright = Color(0xFF171717),
    primary = Color(0xFF3E91FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF13325A),
    onPrimaryContainer = Color(0xFFB5D4FF),
    secondaryContainer = Color(0xFF2B2B2B),
    onSecondaryContainer = Color(0xFFFAFAFA),
    tertiaryContainer = Color(0xFF13325A),
    outlineVariant = Color(0xFF2A2A2A),
    outline = Color(0xFF555555),
    secondary = Color(0xFFB5B5B5),
    onSecondary = Color(0xFF1A1A1A),
    tertiary = Color(0xFF3E91FF),
    onTertiary = Color(0xFFFFFFFF),
    onTertiaryContainer = Color(0xFFB5D4FF),
    surfaceVariant = Color(0xFF242424),
    surfaceTint = Color(0xFF3E91FF),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0D0D0D),
    surfaceContainerHigh = Color(0xFF222222),
    surfaceContainerHighest = Color(0xFF2B2B2B),
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF1A1A1A),
    inversePrimary = Color(0xFF0381FE),
    error = Color(0xFFFF6B60),
    onError = Color(0xFF000000),
    errorContainer = Color(0xFF5C1410),
    onErrorContainer = Color(0xFFFFDAD6),
    primaryFixed = Color(0xFFDCEBFF),
    onPrimaryFixed = Color(0xFF00305F),
    secondaryFixed = Color(0xFFE6E6E6),
    onSecondaryFixed = Color(0xFF1A1A1A),
    tertiaryFixed = Color(0xFFDCEBFF),
    onTertiaryFixed = Color(0xFF00305F)
)

@Composable
fun LibrePodsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    m3eEnabled: Boolean = false,
    designSystem: DesignSystem = if (m3eEnabled) DesignSystem.Material else DesignSystem.Apple,
    content: @Composable () -> Unit
) {
    val colorScheme = when (designSystem) {
        DesignSystem.Material -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        DesignSystem.OneUI -> if (darkTheme) OneUIDarkColorScheme else OneUILightColorScheme
        DesignSystem.Apple -> if (darkTheme) AppleDarkColorScheme else AppleLightColorScheme
    }

    CompositionLocalProvider(
        LocalDesignSystem provides designSystem
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = if (designSystem == DesignSystem.OneUI) MotionScheme.standard() else MotionScheme.expressive(),
            typography = when (designSystem) {
                DesignSystem.Material -> MaterialTypography
                DesignSystem.OneUI -> OneUITypography
                DesignSystem.Apple -> AppleTypography
            },
            content = content
        )
    }
}
