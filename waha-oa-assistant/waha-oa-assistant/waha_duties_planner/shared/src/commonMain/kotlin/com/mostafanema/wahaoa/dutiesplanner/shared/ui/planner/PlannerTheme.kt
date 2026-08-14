package com.mostafanema.wahaoa.dutiesplanner.shared.ui.planner

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PlannerSpacing {
    val xSmall = 4.dp
    val small = 8.dp
    val medium = 12.dp
    val large = 16.dp
    val xLarge = 24.dp
}

private val PlannerLightColors = lightColorScheme(
    primary = Color(0xFF245E3C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8EEDD),
    onPrimaryContainer = Color(0xFF103C24),
    secondary = Color(0xFF8A5017),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5C5),
    onSecondaryContainer = Color(0xFF5B3008),
    tertiary = Color(0xFF2F6A45),
    background = Color(0xFFEEF2ED),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE3E9E3),
    onSurfaceVariant = Color(0xFF5F6D64),
    outline = Color(0xFF748078),
    outlineVariant = Color(0xFFD5DDD6),
    error = Color(0xFFA33D35),
)

private val PlannerDarkColors = darkColorScheme(
    primary = Color(0xFF88D39E),
    onPrimary = Color(0xFF102116),
    primaryContainer = Color(0xFF21402B),
    onPrimaryContainer = Color(0xFFB8E8C4),
    secondary = Color(0xFFE7B16F),
    onSecondary = Color(0xFF40280D),
    secondaryContainer = Color(0xFF3E2B19),
    onSecondaryContainer = Color(0xFFF3CC95),
    tertiary = Color(0xFF8BD0A0),
    background = Color(0xFF101512),
    surface = Color(0xFF181F1A),
    surfaceVariant = Color(0xFF252D27),
    onSurfaceVariant = Color(0xFFA7B4AA),
    outline = Color(0xFF8F9D92),
    outlineVariant = Color(0xFF303A32),
    error = Color(0xFFFFB4AB),
)

private val PlannerCompactTypography = Typography(
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 9.sp, lineHeight = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
)

@Composable
fun PlannerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    compactTypography: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) PlannerDarkColors else PlannerLightColors,
        typography = if (compactTypography) PlannerCompactTypography else Typography(),
        content = content,
    )
}
