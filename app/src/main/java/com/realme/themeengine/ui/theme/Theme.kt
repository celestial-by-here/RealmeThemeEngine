package com.realme.themeengine.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val RteBg = Color(0xFF0B0F14)
val RteSurface = Color(0xFF151B23)
val RteSurfaceElevated = Color(0xFF1E2631)
val RteBorder = Color(0xFF283241)
val RtePrimary = Color(0xFF4ADE80)
val RteSecondary = Color(0xFF22D3EE)
val RteAccent = Color(0xFFA78BFA)
val RteWarning = Color(0xFFFBBF24)
val RteDanger = Color(0xFFF87171)
val RteTextPrimary = Color(0xFFF0F6FC)
val RteTextSecondary = Color(0xFF8B949E)

fun parseHexColor(hex: String, fallback: Color = RtePrimary): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

private val RteDarkScheme = darkColorScheme(
    primary = RtePrimary,
    onPrimary = Color(0xFF0B0F14),
    secondary = RteSecondary,
    onSecondary = Color(0xFF0B0F14),
    tertiary = RteAccent,
    background = RteBg,
    onBackground = RteTextPrimary,
    surface = RteSurface,
    onSurface = RteTextPrimary,
    surfaceVariant = RteSurfaceElevated,
    onSurfaceVariant = RteTextSecondary,
    outline = RteBorder,
    error = RteDanger
)

private val RteTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = RteTextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = RteTextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        color = RteTextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        color = RteTextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = RteTextPrimary
    )
)

@Composable
fun RteTheme(
    primaryColor: Color = RtePrimary,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RteDarkScheme.copy(primary = primaryColor),
        typography = RteTypography,
        content = content
    )
}
