package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = WarmAmberGlow,
    onPrimary = NightWalnut,
    primaryContainer = HoneyOakDark,
    onPrimaryContainer = CreamInk,
    secondary = SageLeaf,
    onSecondary = CreamInk,
    secondaryContainer = Color(0xFF253C28),
    onSecondaryContainer = SageContainer,
    tertiary = BrassAccent,
    onTertiary = NightWalnut,
    background = NightWalnut,
    onBackground = CreamInk,
    surface = NightBark,
    onSurface = CreamInk,
    surfaceVariant = NightBarkHigh,
    onSurfaceVariant = CreamMuted,
    outline = Color(0xFF6B5445),
    outlineVariant = Color(0xFF47362C),
    error = TerracottaCoral,
    onError = Color.White,
    errorContainer = Color(0xFF5B251D),
    onErrorContainer = TerracottaContainer,
)

private val LightColorScheme = lightColorScheme(
    primary = HoneyOak,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6DFC3),
    onPrimaryContainer = WalnutEspresso,
    secondary = SageLeaf,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = Color(0xFF1F3822),
    tertiary = BrassAccent,
    onTertiary = WalnutEspresso,
    background = ParlorCream,
    onBackground = WalnutEspresso,
    surface = BirchSurface,
    onSurface = WalnutEspresso,
    surfaceVariant = BirchSurfaceHigh,
    onSurfaceVariant = WalnutMuted,
    outline = TrayBorder,
    outlineVariant = Color(0xFFDACBB3),
    error = TerracottaCoral,
    onError = Color.White,
    errorContainer = TerracottaContainer,
    onErrorContainer = Color(0xFF5D1D14),
)

@Composable
fun TimberFitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
