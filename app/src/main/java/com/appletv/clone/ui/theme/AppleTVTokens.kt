package com.appletv.clone.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.R

enum class AppearanceMode(val label: String) {
    SYSTEM("System Theme"),
    LIGHT("Light"),
    DARK("Dark")
}

object AppleTVRadii {
    val Badge = RoundedCornerShape(4.dp)
    val MiniPoster = RoundedCornerShape(6.dp)
    val Small = RoundedCornerShape(10.dp)
    val SearchBar = RoundedCornerShape(12.dp)
    val PrimaryCard = RoundedCornerShape(14.dp)
    val GroupedCard = RoundedCornerShape(16.dp)
    val Popover = RoundedCornerShape(18.dp)
    val SheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Pill = RoundedCornerShape(50)
}

object AppleTVDimensions {
    val ScreenHorizontalPadding = 20.dp
    val CardGap = 12.dp
    val BottomBarHeight = 80.dp
    val TopBarHeight = 48.dp
    val HeroHeight = 640.dp
    val Shelf16x9Width = 254.dp
    val EpisodeCardHeight = 205.dp
    val TrailerCardHeight = 179.dp
    val PosterCarouselWidth = 106.dp
    val PosterCarouselHeight = 159.dp
    val BlurRadius = 50.dp
}

@Immutable
data class AppleTVColors(
    val isDark: Boolean,
    val background: Color,
    val surfaceElevated: Color,
    val searchBarBg: Color,
    val groupedCardBg: Color,
    val bottomBarBg: Color,
    val bottomBarActivePill: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val accentBlue: Color,
    val accentBluePillBg: Color,
    val divider: Color,
    val switchOffTrack: Color,
    val scrimControlBg: Color,
    val popoverBg: Color
)

private val LightAppleColors = AppleTVColors(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF2F2F7),
    searchBarBg = Color(0xFFEEEEF3),
    groupedCardBg = Color(0xFFF2F2F7),
    bottomBarBg = Color(0xFFFFFFFF),
    bottomBarActivePill = Color(0xFFE8E8ED),
    primaryText = Color(0xFF000000),
    secondaryText = Color(0xFF636366),
    tertiaryText = Color(0xFF8E8E93),
    accentBlue = Color(0xFF007AFF),
    accentBluePillBg = Color(0x1F007AFF),
    divider = Color(0x1F000000),
    switchOffTrack = Color(0xFFE5E5EA),
    scrimControlBg = Color(0xB339393B),
    popoverBg = Color(0xFFF3F2F8)
)

private val DarkAppleColors = AppleTVColors(
    isDark = true,
    background = Color(0xFF000000),
    surfaceElevated = Color(0xFF1C1C1E),
    searchBarBg = Color(0xFF1C1C1E),
    groupedCardBg = Color(0xFF1C1C1E),
    bottomBarBg = Color(0xFF000000),
    bottomBarActivePill = Color(0xFF2C2C2E),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFFAEAEB2),
    tertiaryText = Color(0xFF8E8E93),
    accentBlue = Color(0xFF0A84FF),
    accentBluePillBg = Color(0x2E0A84FF),
    divider = Color(0x24FFFFFF),
    switchOffTrack = Color(0xFF39393D),
    scrimControlBg = Color(0xB339393B),
    popoverBg = Color(0xFF2C2C2E)
)

val LocalAppleTVColors = staticCompositionLocalOf { DarkAppleColors }

@OptIn(ExperimentalTextApi::class)
val SFProFamily = FontFamily(
    Font(R.font.sf_pro_android_ui, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.sf_pro_android_ui, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(510))),
    Font(R.font.sf_pro_android_ui, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.sf_pro_android_ui, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.sf_pro_android_ui, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
    Font(R.font.sf_pro_android_ui, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(860)))
)

@OptIn(ExperimentalTextApi::class)
val SFProRoundedFamily = FontFamily(
    Font(R.font.sf_pro_rounded_android_ui, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(510))),
    Font(R.font.sf_pro_rounded_android_ui, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.sf_pro_rounded_android_ui, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.sf_pro_rounded_android_ui, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(860)))
)

val AppleTVTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = SFProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun AppleTVTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (appearanceMode) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }
    val appleColors = if (useDark) DarkAppleColors else LightAppleColors
    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = appleColors.accentBlue,
            background = appleColors.background,
            surface = appleColors.surfaceElevated,
            onBackground = appleColors.primaryText,
            onSurface = appleColors.primaryText
        )
    } else {
        lightColorScheme(
            primary = appleColors.accentBlue,
            background = appleColors.background,
            surface = appleColors.surfaceElevated,
            onBackground = appleColors.primaryText,
            onSurface = appleColors.primaryText
        )
    }

    CompositionLocalProvider(LocalAppleTVColors provides appleColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = AppleTVTypography,
            content = content
        )
    }
}
