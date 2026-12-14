package io.github.wisdomkm.loafledger.ui

import androidx.compose.material3.MaterialTheme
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

@Composable
fun LoafTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Crust,
            onPrimary = Color.White,
            background = Paper,
            surface = Card,
            onBackground = Ink,
            onSurface = Ink,
        ),
        typography = androidx.compose.material3.Typography(
            headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
            titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium),
            bodyLarge = TextStyle(fontSize = 18.sp),
        ),
        content = content,
    )
}
