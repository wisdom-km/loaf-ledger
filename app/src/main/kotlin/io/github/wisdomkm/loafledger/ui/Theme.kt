package io.github.wisdomkm.loafledger.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Crust = Color(0xFF8C4A2F)
private val Paper = Color(0xFFF6F1E7)
private val Ink = Color(0xFF1C1916)
private val Card = Color(0xFFFFFCF8)
private val Apricot = Color(0xFFEFE1D6)
private val ApricotInk = Color(0xFF5A2B18)

@Composable
fun LoafTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Crust,
            onPrimary = Color.White,
            primaryContainer = Apricot,
            onPrimaryContainer = ApricotInk,
            secondary = Color(0xFF7B5E4B),
            onSecondary = Color.White,
            secondaryContainer = Apricot,
            onSecondaryContainer = Color(0xFF4A2E1E),
            background = Paper,
            onBackground = Ink,
            surface = Card,
            onSurface = Ink,
            surfaceVariant = Color(0xFFF0E9DD),
            onSurfaceVariant = Color(0xFF6B6259),
            surfaceContainerLowest = Card,
            surfaceContainerLow = Card,
            surfaceContainer = Color(0xFFF7F2E9),
            surfaceContainerHigh = Color(0xFFF0E9DD),
            surfaceContainerHighest = Color(0xFFEAE1D3),
            outline = Color(0xFF9C9184),
            outlineVariant = Color(0xFFDCD3C5),
        ),
        typography = Typography(
            headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
            titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
            titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
            bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
            labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
        ),
        content = content,
    )
}
