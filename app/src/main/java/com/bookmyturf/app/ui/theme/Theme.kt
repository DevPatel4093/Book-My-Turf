package com.bookmyturf.app.ui.theme

import android.app.Activity
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.bookmyturf.app.R

val Ink = Color(0xFF08090B)
val Charcoal = Color(0xFF121418)
val Steel = Color(0xFF1B1F24)
val Line = Color(0xFF2A2E34)
val Lime = Color(0xFFB8F500)
val LimeDark = Color(0xFF7CA600)
val Orange = Color(0xFFFF7A18)
val TextPrimary = Color(0xFFF5F7F2)
val TextMuted = Color(0xFF9CA39A)
val Danger = Color(0xFFFF5C5C)
val PulsePurple = Color(0xFF6C42F5)
val PulsePurpleDark = Color(0xFF32127A)
val PulseLavender = Color(0xFFAE98FF)
val WarmWhite = Color(0xFFFFF8EA)

// Heavy weights draw one step lighter. Change the file on a line to make that weight bolder or lighter.
val AppFont = FontFamily(
    Font(R.font.poppins_regular, weight = FontWeight.Normal),
    Font(R.font.poppins_regular, weight = FontWeight.Medium),
    Font(R.font.poppins_medium, weight = FontWeight.SemiBold),
    Font(R.font.poppins_medium, weight = FontWeight.Bold),
    Font(R.font.poppins_semibold, weight = FontWeight.ExtraBold),
    Font(R.font.poppins_semibold, weight = FontWeight.Black)
)

private val DarkColors = darkColorScheme(
    primary = Lime,
    onPrimary = Ink,
    secondary = Orange,
    background = Ink,
    onBackground = TextPrimary,
    surface = Charcoal,
    onSurface = TextPrimary,
    surfaceVariant = Steel,
    onSurfaceVariant = TextMuted,
    outline = Line,
    error = Danger
)

val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 48.sp),
    displayMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
    bodyLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = 0.8.sp),
    labelMedium = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.55.sp),
    displaySmall = Typography().displaySmall.copy(fontFamily = AppFont),
    headlineSmall = Typography().headlineSmall.copy(fontFamily = AppFont),
    titleSmall = Typography().titleSmall.copy(fontFamily = AppFont),
    bodySmall = Typography().bodySmall.copy(fontFamily = AppFont),
    labelSmall = Typography().labelSmall.copy(fontFamily = AppFont)
)

private val AppShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(12),
    large = androidx.compose.foundation.shape.RoundedCornerShape(16),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(20)
)

val LocalAdminStyle = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun AdminAppearance(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalAdminStyle provides true) {
        MaterialTheme(colorScheme = DarkColors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

private val UserTypography = AppTypography.copy(
    displayLarge = AppTypography.displayLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 38.sp, lineHeight = 44.sp, letterSpacing = 0.sp),
    displayMedium = AppTypography.displayMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 39.sp, letterSpacing = 0.sp),
    headlineLarge = AppTypography.headlineLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 35.sp, letterSpacing = 0.sp),
    headlineMedium = AppTypography.headlineMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 31.sp, letterSpacing = 0.sp),
    titleLarge = AppTypography.titleLarge.copy(fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 27.sp, letterSpacing = 0.sp)
)

@Composable
fun BookMyTurfTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        if (!view.isInEditMode) {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
        onDispose { }
    }
    MaterialTheme(colorScheme = DarkColors.copy(primary = PulseLavender, onPrimary = Ink, secondary = PulsePurple), typography = UserTypography, shapes = AppShapes.copy(small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)), content = content)
}
