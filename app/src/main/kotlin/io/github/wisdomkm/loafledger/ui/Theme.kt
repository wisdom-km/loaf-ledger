package io.github.wisdomkm.loafledger.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Authoritative warm-paper tokens. Stitch HTML hex values are not used. */
object LoafInk {
    val Paper = Color(0xFFF6F1E7)
    val Card = Color(0xFFFFFCF8)
    val Hairline = Color(0xFFD5CBB8)
    val Dock = Color(0xFFECE4D6)
    val CrustPrimary = Color(0xFF8C4A2F)
    val Apricot = Color(0xFFEFE1D6)
    val ApricotInk = Color(0xFF5A2B18)
    val Ink = Color(0xFF1D1C16)
    val InkMuted = Color(0xFF53433D)
    val Overdue = Color(0xFFC43C2D)
    val OverdueWash = Color(0xFFFBDED9)
    val PullToday = Color(0xFFC66A12)
    val PullTodayWash = Color(0xFFFCE6CB)
    val CalOverdue = Color(0xFFE02D24)
    val CalOverdueWash = Color(0xFFFDE8E6)
    val CalExpiry = Color(0xFFE56200)
    val CalExpiryWash = Color(0xFFFFF0DC)
    val CalRemind = Color(0xFF1677FF)
    val CalRemindWash = Color(0xFFE8F2FF)
    val Soon = Color(0xFF9A7418)
    val SoonWash = Color(0xFFFAF3DC)
    val Ready = Color(0xFF2E7D32)
    val ReadyWash = Color(0xFFE9F4EA)
    val AlarmStop = Color(0xFFD44828)
    val AlarmStopInk = Color(0xFFFFFFFF)
    val ZoomDark = Color(0xFF141210)
    val StepperFill = Color(0xFFF3EDE2)
}

@Composable
fun LoafTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = LoafInk.CrustPrimary,
            onPrimary = Color.White,
            primaryContainer = LoafInk.Apricot,
            onPrimaryContainer = LoafInk.ApricotInk,
            secondary = Color(0xFF7B5E4B),
            onSecondary = Color.White,
            secondaryContainer = LoafInk.Apricot,
            onSecondaryContainer = LoafInk.ApricotInk,
            background = LoafInk.Paper,
            onBackground = LoafInk.Ink,
            surface = LoafInk.Card,
            onSurface = LoafInk.Ink,
            surfaceVariant = LoafInk.StepperFill,
            onSurfaceVariant = LoafInk.InkMuted,
            surfaceContainerLowest = LoafInk.Card,
            surfaceContainerLow = LoafInk.Card,
            surfaceContainer = LoafInk.Paper,
            surfaceContainerHigh = LoafInk.Apricot,
            surfaceContainerHighest = LoafInk.Dock,
            outline = LoafInk.Hairline,
            outlineVariant = LoafInk.Hairline,
            error = LoafInk.Overdue,
            onError = Color.White,
        ),
        typography = Typography(
            headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = LoafInk.Ink),
            titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = LoafInk.Ink),
            titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = LoafInk.Ink),
            bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = LoafInk.Ink),
            bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = LoafInk.Ink),
            labelLarge = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
            labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
            labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
        ),
        content = content,
    )
}
