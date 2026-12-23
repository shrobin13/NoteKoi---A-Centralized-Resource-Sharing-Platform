package com.notekoi.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

// =============================================================================
// Brand & Core Palette Tokens (Monochrome Black, White & Silver)
// =============================================================================

object NoteKoiPalette {
    val Black = Color(0xFF000000)
    val White = Color(0xFFFFFFFF)
    val Silver = Color(0xFFA2AAAD)          // Icons & accents on light; secondary text on dark
    val Slate = Color(0xFF5C6366)           // Secondary text on light

    // Light anchors
    val LightBorder = Color(0xFFD5D8DA)
    val LightToggleTrack = Color(0xFFEEF0F1)

    // Dark anchors
    val DarkCard = Color(0xFF121314)
    val DarkBorder = Color(0xFF2C2F31)
    val DarkToggleTrack = Color(0xFF1D1F20)
}

// Light Mode: Crisp Black & White
val NoteKoiLightColors = lightColorScheme(
    primary = NoteKoiPalette.Black,                  // #000000
    onPrimary = NoteKoiPalette.White,                // 21.00:1
    primaryContainer = NoteKoiPalette.LightToggleTrack, // #EEF0F1
    onPrimaryContainer = NoteKoiPalette.Black,       // 18.39:1
    secondary = NoteKoiPalette.Slate,                // #5C6366 (6.09:1 on #FFFFFF)
    onSecondary = NoteKoiPalette.White,              // 6.09:1
    secondaryContainer = NoteKoiPalette.LightToggleTrack, // #EEF0F1
    onSecondaryContainer = NoteKoiPalette.Black,     // 18.39:1
    tertiary = NoteKoiPalette.Slate,                 // #5C6366 (never silver for text on light)
    onTertiary = NoteKoiPalette.White,               // 6.09:1
    tertiaryContainer = NoteKoiPalette.LightToggleTrack, // #EEF0F1
    onTertiaryContainer = NoteKoiPalette.Black,      // 18.39:1
    background = NoteKoiPalette.White,               // #FFFFFF
    onBackground = NoteKoiPalette.Black,             // 21.00:1
    surface = NoteKoiPalette.White,                  // #FFFFFF
    onSurface = NoteKoiPalette.Black,                // 21.00:1
    surfaceVariant = NoteKoiPalette.LightToggleTrack,// #EEF0F1
    onSurfaceVariant = NoteKoiPalette.Slate,         // #5C6366 (5.33:1 on #EEF0F1)
    surfaceContainerLowest = NoteKoiPalette.White,   // #FFFFFF (card)
    surfaceContainerLow = Color(0xFFF8F9FA),
    surfaceContainer = Color(0xFFF4F5F6),
    surfaceContainerHigh = NoteKoiPalette.LightToggleTrack, // #EEF0F1 (toggle track)
    surfaceContainerHighest = Color(0xFFE5E8EA),
    outline = NoteKoiPalette.Slate,                  // #5C6366 (6.09:1 on #FFFFFF)
    outlineVariant = NoteKoiPalette.LightBorder,     // #D5D8DA
    // Keep error colors unchanged
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),                     // 6.54:1
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),            // 12.77:1
)

// Dark Mode: Pure Black, Charcoal & Silver
val NoteKoiDarkColors = darkColorScheme(
    primary = NoteKoiPalette.White,                  // #FFFFFF
    onPrimary = NoteKoiPalette.Black,                // 21.00:1
    primaryContainer = NoteKoiPalette.DarkToggleTrack, // #1D1F20
    onPrimaryContainer = NoteKoiPalette.White,       // 16.65:1
    secondary = NoteKoiPalette.Silver,               // #A2AAAD (8.94:1 on #000000)
    onSecondary = NoteKoiPalette.Black,              // 8.94:1
    secondaryContainer = NoteKoiPalette.DarkToggleTrack, // #1D1F20
    onSecondaryContainer = NoteKoiPalette.White,     // 16.65:1
    tertiary = NoteKoiPalette.Silver,                // #A2AAAD
    onTertiary = NoteKoiPalette.Black,               // 8.94:1
    tertiaryContainer = NoteKoiPalette.DarkBorder,   // #2C2F31
    onTertiaryContainer = NoteKoiPalette.White,      // 13.45:1
    background = NoteKoiPalette.Black,               // #000000
    onBackground = NoteKoiPalette.White,             // 21.00:1
    surface = NoteKoiPalette.Black,                  // #000000
    onSurface = NoteKoiPalette.White,                // 21.00:1
    surfaceVariant = NoteKoiPalette.DarkCard,        // #121314
    onSurfaceVariant = NoteKoiPalette.Silver,        // #A2AAAD (7.93:1 on #121314)
    surfaceContainerLowest = NoteKoiPalette.Black,   // #000000
    surfaceContainerLow = Color(0xFF0B0C0D),
    surfaceContainer = NoteKoiPalette.DarkCard,      // #121314 (card)
    surfaceContainerHigh = NoteKoiPalette.DarkToggleTrack, // #1D1F20 (toggle track)
    surfaceContainerHighest = Color(0xFF252829),
    outline = NoteKoiPalette.Silver,                 // #A2AAAD (8.94:1 on #000000)
    outlineVariant = NoteKoiPalette.DarkBorder,      // #2C2F31
    // Keep error colors unchanged
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),                     // 7.66:1
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),            // 7.17:1
)

// =============================================================================
// Extended Semantic & Component Tokens
// =============================================================================

@Immutable
data class NoteKoiExtendedColors(
    val isDark: Boolean,
    val adminHeader: Color,
    val onAdminHeader: Color,
    val onAdminHeaderMuted: Color,
    val headerBorder: Color,
    val toggleTrack: Color,
    val activeTab: Color,
    val onActiveTab: Color,
    val progress: Color,
    val progressTrack: Color,
    val progressText: Color,
    val onProgress: Color,
    val gold: Color,
    val onGold: Color,
    val orchid: Color,
    val onOrchid: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val headerGradientStart: Color,
    val headerGradientEnd: Color,
)

val NoteKoiLightExtendedColors = NoteKoiExtendedColors(
    isDark = false,
    adminHeader = NoteKoiPalette.Black,              // #000000 in both modes
    onAdminHeader = NoteKoiPalette.White,            // 21.00:1
    onAdminHeaderMuted = NoteKoiPalette.Silver,      // #A2AAAD (8.94:1 on #000000)
    headerBorder = NoteKoiPalette.DarkBorder,        // #2C2F31 hairline below black header
    toggleTrack = NoteKoiPalette.LightToggleTrack,   // #EEF0F1
    activeTab = NoteKoiPalette.Black,                // primary text color as fill
    onActiveTab = NoteKoiPalette.White,              // background color as label (21.00:1)
    progress = NoteKoiPalette.Black,                 // #000000
    progressTrack = NoteKoiPalette.LightToggleTrack, // #EEF0F1
    progressText = NoteKoiPalette.Black,             // 21.00:1
    onProgress = NoteKoiPalette.White,
    gold = NoteKoiPalette.Silver,                    // remapped monochrome accent/badge fill (never text on light)
    onGold = NoteKoiPalette.Black,                   // 8.94:1 on #A2AAAD
    orchid = NoteKoiPalette.Black,                   // remapped monochrome accent
    onOrchid = NoteKoiPalette.White,                 // 21.00:1
    // Keep warning and success colors unchanged
    warningContainer = Color(0xFFFBEAC6),
    onWarningContainer = Color(0xFF3F2A04),          // 11.45:1
    successContainer = Color(0xFFDCF3E5),
    onSuccessContainer = Color(0xFF123822),          // 11.15:1
    glassFill = Color(0xCCFFFFFF),                   // 80% white frosted glass
    glassBorder = NoteKoiPalette.LightBorder,        // #D5D8DA
    headerGradientStart = NoteKoiPalette.Black,      // #000000
    headerGradientEnd = NoteKoiPalette.Black,        // #000000
)

val NoteKoiDarkExtendedColors = NoteKoiExtendedColors(
    isDark = true,
    adminHeader = NoteKoiPalette.Black,              // #000000 in both modes
    onAdminHeader = NoteKoiPalette.White,            // 21.00:1
    onAdminHeaderMuted = NoteKoiPalette.Silver,      // #A2AAAD (8.94:1 on #000000)
    headerBorder = NoteKoiPalette.DarkBorder,        // #2C2F31 hairline below black header
    toggleTrack = NoteKoiPalette.DarkToggleTrack,    // #1D1F20
    activeTab = NoteKoiPalette.White,                // primary text color as fill
    onActiveTab = NoteKoiPalette.Black,              // background color as label (21.00:1)
    progress = NoteKoiPalette.White,                 // #FFFFFF
    progressTrack = NoteKoiPalette.DarkBorder,       // #2C2F31
    progressText = NoteKoiPalette.Silver,            // #A2AAAD (8.94:1 on #000000)
    onProgress = NoteKoiPalette.Black,
    gold = NoteKoiPalette.White,                     // remapped monochrome accent/badge fill
    onGold = NoteKoiPalette.Black,                   // 21.00:1
    orchid = NoteKoiPalette.White,                   // remapped monochrome accent
    onOrchid = NoteKoiPalette.Black,                 // 21.00:1
    // Keep warning and success colors unchanged
    warningContainer = Color(0xFF4B330B),
    onWarningContainer = Color(0xFFFDE7BA),          // 9.74:1
    successContainer = Color(0xFF183B27),
    onSuccessContainer = Color(0xFFCBEED8),          // 9.90:1
    glassFill = Color(0xC2121314),                   // 76% dark card frosted glass
    glassBorder = NoteKoiPalette.DarkBorder,         // #2C2F31
    headerGradientStart = NoteKoiPalette.Black,      // #000000
    headerGradientEnd = NoteKoiPalette.Black,        // #000000
)

val LocalNoteKoiColors = staticCompositionLocalOf { NoteKoiLightExtendedColors }

// =============================================================================
// Spacing, Radii & Touch Target Tokens (No hardcoded sizes in features)
// =============================================================================

@Immutable
data class NoteKoiSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val section: Dp = 20.dp,
    val screenBottomInset: Dp = 96.dp,
)

@Immutable
data class NoteKoiRadii(
    val xs: Dp = 6.dp,
    val sm: Dp = 10.dp,
    val md: Dp = 14.dp,
    val lg: Dp = 18.dp,
    val xl: Dp = 24.dp,
    val pill: Dp = 999.dp,
)

@Immutable
data class NoteKoiSizes(
    val minTouchTarget: Dp = 48.dp,
    val iconSm: Dp = 18.dp,
    val iconMd: Dp = 22.dp,
    val iconLg: Dp = 26.dp,
    val avatarMd: Dp = 40.dp,
    val bottomBarHeight: Dp = 68.dp,
    val searchBarHeight: Dp = 52.dp,
    val hairline: Dp = 1.dp,
    val glassBlurRadius: Dp = 18.dp,
    val progressBarHeight: Dp = 6.dp,
)

val LocalNoteKoiSpacing = staticCompositionLocalOf { NoteKoiSpacing() }
val LocalNoteKoiRadii = staticCompositionLocalOf { NoteKoiRadii() }
val LocalNoteKoiSizes = staticCompositionLocalOf { NoteKoiSizes() }

object NoteKoiTokens {
    val colors: NoteKoiExtendedColors
        @Composable get() = LocalNoteKoiColors.current
    val spacing: NoteKoiSpacing
        @Composable get() = LocalNoteKoiSpacing.current
    val radii: NoteKoiRadii
        @Composable get() = LocalNoteKoiRadii.current
    val sizes: NoteKoiSizes
        @Composable get() = LocalNoteKoiSizes.current
}

@Composable
fun noteKoiCardContainerColor(): Color =
    if (LocalNoteKoiColors.current.isDark) MaterialTheme.colorScheme.surfaceContainer
    else MaterialTheme.colorScheme.surfaceContainerLowest

val NoteKoiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun NoteKoiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Hardcoded false so Android Material You never overrides monochrome tokens.
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) NoteKoiDarkColors else NoteKoiLightColors
    val extendedColors = if (darkTheme) NoteKoiDarkExtendedColors else NoteKoiLightExtendedColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = colorScheme.surface.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = colorScheme.surfaceContainer.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalNoteKoiColors provides extendedColors,
        LocalNoteKoiSpacing provides NoteKoiSpacing(),
        LocalNoteKoiRadii provides NoteKoiRadii(),
        LocalNoteKoiSizes provides NoteKoiSizes(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NoteKoiTypography,
            shapes = NoteKoiShapes,
            content = content,
        )
    }
}

// =============================================================================
// Dedicated Dark Document Viewer Tokens (Monochrome Black, White & Silver)
// =============================================================================

@Immutable
data class NoteKoiViewerColors(
    val background: Color,
    val surface: Color,
    val surfaceBorder: Color,
    val controlBorder: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val accent: Color,
    val protectedBadgeBg: Color,
    val protectedBadgeFg: Color,
    val protectedBannerBg: Color,
    val protectedBannerFg: Color,
    val pagePaper: Color,
    val pageInk: Color,
)

val NoteKoiDarkViewerColors = NoteKoiViewerColors(
    background = NoteKoiPalette.Black,                 // #000000
    surface = NoteKoiPalette.DarkCard,                 // #121314
    surfaceBorder = NoteKoiPalette.DarkBorder,         // #2C2F31
    controlBorder = NoteKoiPalette.Slate,              // #5C6366
    onSurface = NoteKoiPalette.White,                  // 18.67:1 on #121314
    onSurfaceMuted = NoteKoiPalette.Silver,            // 7.93:1 on #121314
    accent = NoteKoiPalette.White,                     // 18.67:1 on #121314
    protectedBadgeBg = NoteKoiPalette.DarkBorder,      // #2C2F31
    protectedBadgeFg = NoteKoiPalette.White,           // 13.45:1 on #2C2F31
    protectedBannerBg = NoteKoiPalette.DarkToggleTrack,// #1D1F20
    protectedBannerFg = NoteKoiPalette.White,          // 16.65:1 on #1D1F20
    pagePaper = NoteKoiPalette.White,                  // #FFFFFF
    pageInk = NoteKoiPalette.Black,                    // 21.00:1 on #FFFFFF
)

val LocalNoteKoiViewerColors = staticCompositionLocalOf { NoteKoiDarkViewerColors }

object NoteKoiViewerTokens {
    val colors: NoteKoiViewerColors
        @Composable get() = LocalNoteKoiViewerColors.current
}

/**
 * Wraps the in-app document viewer with dedicated dark monochrome viewer tokens
 * regardless of whether the surrounding app is in light or dark system mode.
 */
@Composable
fun NoteKoiViewerTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalNoteKoiViewerColors provides NoteKoiDarkViewerColors,
    ) {
        content()
    }
}
