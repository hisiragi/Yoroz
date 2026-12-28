package com.yoroz.agent.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yoroz.agent.domain.model.AppSettings
import com.yoroz.agent.domain.model.ThemeMode

/**
 * Brand Seed Color #20266E (Section 3.1) harmonized with Yoroz Pup navy (#142447)
 * and warm amber ear accent (#FF963E).
 */
val YorozSeedIndigo = Color(0xFF20266E)
val YorozPupNavy = Color(0xFF142447)
val YorozPupOrange = Color(0xFFFF963E)

private val YorozLightColorScheme = lightColorScheme(
    primary = Color(0xFF20266E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDFE0FF),
    onPrimaryContainer = Color(0xFF0A1052),
    secondary = Color(0xFF4F5A7B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E2FF),
    onSecondaryContainer = Color(0xFF142447),
    tertiary = Color(0xFFB55600),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC2),
    onTertiaryContainer = Color(0xFF3A1800),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF9F5),
    onBackground = Color(0xFF161923),
    surface = Color(0xFFFBF9F5),
    onSurface = Color(0xFF161923),
    surfaceVariant = Color(0xFFE3E4F0),
    onSurfaceVariant = Color(0xFF454859),
    outline = Color(0xFF75788B),
    outlineVariant = Color(0xFFC6C7D8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F3EE),
    surfaceContainer = Color(0xFFEFEDE8),
    surfaceContainerHigh = Color(0xFFE9E7E2),
    surfaceContainerHighest = Color(0xFFE3E1DC)
)

private val YorozDarkColorScheme = darkColorScheme(
    primary = Color(0xFFBDC2FF),
    onPrimary = Color(0xFF192068),
    primaryContainer = Color(0xFF2F3782),
    onPrimaryContainer = Color(0xFFDFE0FF),
    secondary = Color(0xFFB8C4EC),
    onSecondary = Color(0xFF222D4E),
    secondaryContainer = Color(0xFF384466),
    onSecondaryContainer = Color(0xFFD9E2FF),
    tertiary = Color(0xFFFFB77F),
    onTertiary = Color(0xFF5A2700),
    tertiaryContainer = Color(0xFF7E3A00),
    onTertiaryContainer = Color(0xFFFFDCC2),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F121C),
    onBackground = Color(0xFFE5E6F0),
    surface = Color(0xFF0F121C),
    onSurface = Color(0xFFE5E6F0),
    surfaceVariant = Color(0xFF282C3C),
    onSurfaceVariant = Color(0xFFC5C7D8),
    outline = Color(0xFF8F91A3),
    outlineVariant = Color(0xFF3E4254),
    surfaceContainerLowest = Color(0xFF0A0C14),
    surfaceContainerLow = Color(0xFF151926),
    surfaceContainer = Color(0xFF1A1F2E),
    surfaceContainerHigh = Color(0xFF22283A),
    surfaceContainerHighest = Color(0xFF2B3247)
)

private val YorozShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val YorozTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
)

val LocalReducedMotion = staticCompositionLocalOf { false }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YorozTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit
) {
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = when {
        settings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> YorozDarkColorScheme
        else -> YorozLightColorScheme
    }

    val motionScheme = if (settings.reducedMotion) {
        MotionScheme.standard()
    } else {
        MotionScheme.expressive()
    }

    CompositionLocalProvider(LocalReducedMotion provides settings.reducedMotion) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = YorozShapes,
            typography = YorozTypography,
            content = content
        )
    }
}

/**
 * Applies MotionScheme.standard() locally for deliberate, high-stakes interactions
 * such as HITL Approval Sheets and security settings (Section 3.1).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YorozStandardMotionScope(
    content: @Composable () -> Unit
) {
    MaterialExpressiveTheme(
        motionScheme = MotionScheme.standard(),
        content = content
    )
}
