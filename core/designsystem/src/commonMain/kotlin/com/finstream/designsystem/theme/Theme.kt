package com.finstream.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

object FinStreamColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF1F1F1F)
    val SurfaceElevated = Color(0xFF2F2F2F)
    val SurfaceChip = Color(0xFF333333)
    val Accent = Color(0xFFE50914)
    val AccentHover = Color(0xFFF40612)
    val Success = Color(0xFF46D369)
    val Error = Color(0xFFE50914)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB3B3B3)
    val TextMuted = Color(0xFF808080)
    val ProgressBackground = Color(0xFF4D4D4D)
    val OverlayDark = Color(0xCC000000)
    val OverlayGradientStart = Color(0x00000000)
    val OverlayGradientEnd = Color(0xFF000000)
    val NavBackground = Color(0xE6000000)
    val ButtonSecondary = Color(0xB36D6D6E)
    val ButtonPrimaryText = Color.Black
    val NavIconInactive = Color(0xFF808080)
    val NavIconActive = Color.White
    val NavTabSelectedBackground = Color(0xFF525252)
    val NavTabFocusBackground = NavTabSelectedBackground.copy(alpha = 0.45f)
    val HeroVignetteStart = Color(0xCC000000)
    val FocusBadgeBackground = Color(0x99000000)
}

val LocalFinStreamFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.SansSerif }

private val DarkColorScheme = darkColorScheme(
    primary = FinStreamColors.Accent,
    onPrimary = FinStreamColors.TextPrimary,
    secondary = FinStreamColors.SurfaceElevated,
    onSecondary = FinStreamColors.TextPrimary,
    background = FinStreamColors.Background,
    onBackground = FinStreamColors.TextPrimary,
    surface = FinStreamColors.Surface,
    onSurface = FinStreamColors.TextPrimary,
    surfaceVariant = FinStreamColors.SurfaceElevated,
    onSurfaceVariant = FinStreamColors.TextSecondary,
)

@Composable
fun FinStreamTheme(content: @Composable () -> Unit) {
    val fontFamily = finStreamFontFamily()
    CompositionLocalProvider(LocalFinStreamFontFamily provides fontFamily) {
        MaterialTheme(
            colorScheme = DarkColorScheme,
            typography = finStreamTypography(fontFamily),
            content = content,
        )
    }
}

@Composable
fun HeroTitleTv(): TextStyle = heroTitleTv(LocalFinStreamFontFamily.current)

@Composable
fun HeroTitleMobile(): TextStyle = heroTitleMobile(LocalFinStreamFontFamily.current)

@Composable
fun HeroSynopsis(): TextStyle = heroSynopsis(LocalFinStreamFontFamily.current)

@Composable
fun DetailHeroTitle(): TextStyle = detailHeroTitle(LocalFinStreamFontFamily.current)

@Composable
fun DetailHeroSynopsis(): TextStyle = detailHeroSynopsis(LocalFinStreamFontFamily.current)

@Composable
fun DetailHeroCast(): TextStyle = detailHeroCast(LocalFinStreamFontFamily.current)

@Composable
fun MetadataLineStyle(large: Boolean = false): TextStyle =
    metadataLineStyle(LocalFinStreamFontFamily.current, large)

@Composable
fun RowTitleStyle(): TextStyle = rowTitleStyle(LocalFinStreamFontFamily.current)

@Composable
fun BrowseTileSynopsisStyle(large: Boolean = false): TextStyle =
    browseTileSynopsisStyle(LocalFinStreamFontFamily.current, large)
