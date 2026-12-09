package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF1C1F26),
    onPrimary = Color.White,
    primaryContainer = Color.White,
    onPrimaryContainer = DarkGrey,
    secondary = PunchyCoral,
    onSecondary = Color.White,
    tertiary = MintGreen,
    onTertiary = Color.White,
    background = DarkGrey,
    onBackground = Color.White,
    surface = Color(0xFF1C1F26),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2F36),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF4B5563),
    outlineVariant = Color(0xFF3F4452)
)

private val LightColorScheme = lightColorScheme(
    primary = DarkGrey,
    onPrimary = OffWhiteBg,
    primaryContainer = OffWhiteBg,
    onPrimaryContainer = DarkGrey,
    secondary = PunchyCoral,
    onSecondary = Color.White,
    secondaryContainer = MediumGrey,
    onSecondaryContainer = DarkText,
    tertiary = MintGreen,
    onTertiary = Color.White,
    background = OffWhiteBg,
    onBackground = DarkText,
    surface = LightGrey,
    onSurface = DarkText,
    surfaceVariant = MediumGrey,
    onSurfaceVariant = MutedText,
    outline = BorderGrey
)

@Composable
internal fun settingsSwitchColors(): SwitchColors {
    val colors = MaterialTheme.colorScheme
    return SwitchDefaults.colors(
        checkedThumbColor = colors.onPrimaryContainer,
        checkedTrackColor = colors.primaryContainer,
        uncheckedThumbColor = colors.onSurfaceVariant,
        uncheckedTrackColor = colors.surfaceVariant,
        uncheckedBorderColor = Color(0xFF697688)
    )
}

@Composable
fun MyApplicationTheme(
    // The interface is designed dark only: screens paint white text and dark surfaces directly,
    // so following a light system theme left much of the text invisible on a white background.
    // MainActivity keeps the system bar icons light to match.
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
