package com.syedtechdevelopers.karachijobs.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object KJ {
    val Navy = Color(0xFF0B2A63)
    val Brand = Color(0xFF1667E8)
    val BrandSoft = Color(0xFFE8F0FE)
    val Bg = Color(0xFFF6F7F9)
    val Surface = Color.White
    val Text = Color(0xFF141A26)
    val Text2 = Color(0xFF5A6476)
    val Text3 = Color(0xFF8A93A3)
    val Line = Color(0xFFE4E7EC)
    val Green = Color(0xFF12805C)
    val GreenSoft = Color(0xFFE3F5EE)
    val Red = Color(0xFFC62828)
    val RedSoft = Color(0xFFFDECEC)
    val Amber = Color(0xFF9A6700)
    val AmberSoft = Color(0xFFFFF4D6)

    /** One spacing scale used everywhere so screens line up. */
    val s4 = 4.dp
    val s8 = 8.dp
    val s12 = 12.dp
    val s16 = 16.dp
    val s20 = 20.dp
    val s24 = 24.dp
    val s32 = 32.dp
    val screen = 16.dp

    val card = RoundedCornerShape(14.dp)
    val field = RoundedCornerShape(12.dp)
    val pill = RoundedCornerShape(50)
}

private val colors = lightColorScheme(
    primary = KJ.Brand,
    onPrimary = Color.White,
    primaryContainer = KJ.BrandSoft,
    onPrimaryContainer = KJ.Navy,
    secondary = KJ.Navy,
    onSecondary = Color.White,
    background = KJ.Bg,
    onBackground = KJ.Text,
    surface = KJ.Surface,
    onSurface = KJ.Text,
    surfaceVariant = KJ.Bg,
    onSurfaceVariant = KJ.Text2,
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = KJ.Bg,
    surfaceContainerLowest = Color.White,
    outline = KJ.Line,
    outlineVariant = KJ.Line,
    error = KJ.Red,
)

private val type = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun KarachiJobsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colors,
        typography = type,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(20.dp),
        ),
        content = content,
    )
}
