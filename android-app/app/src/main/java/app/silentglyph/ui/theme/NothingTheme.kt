package app.silentglyph.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object NothingColors {
    val Void = Color(0xFF000000)
    val Surface = Color(0xFF0D0D0D)
    val SurfaceRaised = Color(0xFF161616)
    val Border = Color(0xFF262626)
    val BorderStrong = Color(0xFF3A3A3A)
    val White = Color(0xFFF5F5F5)
    val Muted = Color(0xFF8C8C8C)
    val Subtle = Color(0xFF999999)
    val Red = Color(0xFFD71921)
    val Alert = Color(0xFFF04443)
    val RedDim = Color(0x33D71921)
    val LiveGreen = Color(0xFF2ECC71)
}

private val SilentColorScheme = darkColorScheme(
    primary = NothingColors.White,
    onPrimary = NothingColors.Void,
    primaryContainer = NothingColors.SurfaceRaised,
    onPrimaryContainer = NothingColors.White,
    secondary = NothingColors.Red,
    onSecondary = NothingColors.White,
    secondaryContainer = NothingColors.White,
    onSecondaryContainer = NothingColors.Void,
    tertiary = NothingColors.White,
    onTertiary = NothingColors.Void,
    tertiaryContainer = NothingColors.SurfaceRaised,
    onTertiaryContainer = NothingColors.White,
    background = NothingColors.Void,
    onBackground = NothingColors.White,
    surface = NothingColors.Surface,
    onSurface = NothingColors.White,
    surfaceDim = NothingColors.Void,
    surfaceBright = NothingColors.SurfaceRaised,
    surfaceContainerLowest = NothingColors.Void,
    surfaceContainerLow = NothingColors.Surface,
    surfaceContainer = NothingColors.Surface,
    surfaceContainerHigh = NothingColors.SurfaceRaised,
    surfaceContainerHighest = NothingColors.Border,
    surfaceTint = Color.Transparent,
    surfaceVariant = NothingColors.SurfaceRaised,
    onSurfaceVariant = NothingColors.Muted,
    outline = NothingColors.Border,
    error = NothingColors.Alert,
    onError = NothingColors.Void
)

private val SilentTypography = Typography(
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp, lineHeight = 19.sp, color = NothingColors.Muted),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        letterSpacing = (-1).sp,
        color = NothingColors.White
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.sp,
        color = NothingColors.White
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        color = NothingColors.White
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        letterSpacing = 0.sp,
        color = NothingColors.Muted
    )
)

@Composable
fun SilentGlyphTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SilentColorScheme,
        typography = SilentTypography,
        content = content
    )
}
