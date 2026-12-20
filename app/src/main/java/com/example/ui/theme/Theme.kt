package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnForestPrimary,
    primaryContainer = ForestContainer,
    onPrimaryContainer = OnForestContainer,
    secondary = SlateSecondary,
    onSecondary = OnSlateSecondary,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = OnSlateContainer,
    tertiary = OchreTertiary,
    onTertiary = OnOchreTertiary,
    tertiaryContainer = OchreContainer,
    onTertiaryContainer = OnOchreContainer,
    background = LedgerBackground,
    onBackground = LedgerOnBackground,
    surface = LedgerSurface,
    onSurface = LedgerOnBackground,
    surfaceVariant = LedgerSurfaceVariant,
    onSurfaceVariant = LedgerOnSurfaceVariant,
    outline = LedgerOutline,
    outlineVariant = LedgerOutlineVariant,
    error = LedgerError,
    errorContainer = LedgerErrorContainer,
    onErrorContainer = OnLedgerErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkForestPrimary,
    onPrimary = DarkOnForestPrimary,
    primaryContainer = DarkForestContainer,
    onPrimaryContainer = DarkOnForestContainer,
    secondary = DarkSlateSecondary,
    onSecondary = DarkOnSlateSecondary,
    secondaryContainer = DarkSlateContainer,
    onSecondaryContainer = DarkOnSlateContainer,
    tertiary = DarkOchreTertiary,
    onTertiary = DarkOnOchreTertiary,
    tertiaryContainer = DarkOchreContainer,
    onTertiaryContainer = DarkOnOchreContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

val FreeQuestShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun FreeQuestTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Intentionally preserve FreeQuest's Civic Field Ledger semantic colors
    // so eligibility tiers remain consistent and unambiguous across devices.
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FreeQuestTypography,
        shapes = FreeQuestShapes,
        content = content
    )
}
