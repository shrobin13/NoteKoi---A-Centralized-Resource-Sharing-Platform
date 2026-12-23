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
// Brand & Core Palette Tokens (Royal Plum & Gold)
// =============================================================================

object NoteKoiPalette {
    // Shared brand anchors
    val PlumPrimary = Color(0xFF3B1250)
    val AdminHeaderDark = Color(0xFF24102F)
    val PaperBackground = Color(0xFFFAF7FB)
    val TextPrimary = Color(0xFF24102F)
    val TextSecondary = Color(0xFF5B4766)
    val ActiveTabLight = Color(0xFFF0D9AC)
    val ProgressAmber = Color(0xFFA9762A)
    val ProgressTextLight = Color(0xFF7D5312) // 6.34:1 on #FAF7FB (AA for normal text)
    val Gold = Color(0xFFE9C893)
    val Orchid = Color(0xFF7A2E8E)

    // Nocturne Plum dark anchors
    val NocturneBackground = Color(0xFF140B1A)
    val NocturneHeader = Color(0xFF0E0713)
    val NocturneSurfaceLow = Color(0xFF1B1023)
    val NocturneSurface = Color(0xFF22142B)
    val NocturneSurfaceHigh = Color(0xFF2D1C38)
    val NocturneSurfaceHighest = Color(0xFF382445)
    val NocturnePrimary = Color(0xFFDEC0F0)
    val NocturneOrchid = Color(0xFFC97CE0)
    val NocturneProgress = Color(0xFFD9A455)
    val NocturneActiveTab = Color(0xFF50391A)
}

// Light Mode: Royal Plum & Warm Paper
val NoteKoiLightColors = lightColorScheme(
    primary = NoteKoiPalette.PlumPrimary,            // #3B1250
    onPrimary = Color(0xFFFFFFFF),                   // 15.13:1
    primaryContainer = Color(0xFFF1E5F7),
    onPrimaryContainer = NoteKoiPalette.TextPrimary, // 14.53:1
    secondary = NoteKoiPalette.TextSecondary,        // #5B4766
    onSecondary = Color(0xFFFFFFFF),                 // 8.27:1
    secondaryContainer = NoteKoiPalette.ActiveTabLight, // #F0D9AC
    onSecondaryContainer = NoteKoiPalette.TextPrimary,  // 12.79:1
    tertiary = NoteKoiPalette.Orchid,                // #7A2E8E
    onTertiary = Color(0xFFFFFFFF),                  // 8.05:1
    tertiaryContainer = Color(0xFFF3E1FA),
    onTertiaryContainer = Color(0xFF2B0836),         // 14.24:1
    background = NoteKoiPalette.PaperBackground,     // #FAF7FB
    onBackground = NoteKoiPalette.TextPrimary,       // 16.60:1
    surface = NoteKoiPalette.PaperBackground,        // #FAF7FB
    onSurface = NoteKoiPalette.TextPrimary,          // 16.60:1
    surfaceVariant = Color(0xFFF3EDF6),
    onSurfaceVariant = NoteKoiPalette.TextSecondary, // 7.19:1 on surfaceVariant
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2F9),
    surfaceContainer = Color(0xFFF3EDF6),
    surfaceContainerHigh = Color(0xFFEAE1EE),
    surfaceContainerHighest = Color(0xFFDFD2E5),
    outline = Color(0xFF7E6A89),                     // 4.59:1 on #FAF7FB
    outlineVariant = Color(0xFFD5C7DC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),                     // 6.54:1
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),            // 12.77:1
)

// Dark Mode: Nocturne Plum (proposed companion palette)
val NoteKoiDarkColors = darkColorScheme(
    primary = NoteKoiPalette.NocturnePrimary,        // #DEC0F0
    onPrimary = NoteKoiPalette.TextPrimary,          // 10.84:1
    primaryContainer = Color(0xFF4E1D68),
    onPrimaryContainer = Color(0xFFF5E9FB),          // 10.55:1
    secondary = Color(0xFFD5C2DF),
    onSecondary = Color(0xFF261A2E),                 // 9.93:1
    secondaryContainer = NoteKoiPalette.NocturneActiveTab, // #50391A
    onSecondaryContainer = Color(0xFFF7E7C8),        // 8.87:1
    tertiary = Color(0xFFE2B2F0),
    onTertiary = Color(0xFF310E3C),                  // 9.42:1
    tertiaryContainer = Color(0xFF622274),
    onTertiaryContainer = Color(0xFFF7E5FC),         // 8.78:1
    background = NoteKoiPalette.NocturneBackground,  // #140B1A
    onBackground = Color(0xFFF3EDF6),                // 16.71:1
    surface = NoteKoiPalette.NocturneBackground,     // #140B1A
    onSurface = Color(0xFFF3EDF6),                   // 16.71:1
    surfaceVariant = NoteKoiPalette.NocturneSurface, // #22142B
    onSurfaceVariant = Color(0xFFC9B9D1),            // 9.43:1 on #22142B
    surfaceContainerLowest = NoteKoiPalette.NocturneHeader,       // #0E0713
    surfaceContainerLow = NoteKoiPalette.NocturneSurfaceLow,      // #1B1023
    surfaceContainer = NoteKoiPalette.NocturneSurface,            // #22142B
    surfaceContainerHigh = NoteKoiPalette.NocturneSurfaceHigh,    // #2D1C38
    surfaceContainerHighest = NoteKoiPalette.NocturneSurfaceHighest, // #382445
    outline = Color(0xFF8F7D9A),                     // 4.63:1 on #22142B
    outlineVariant = Color(0xFF473353),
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
    adminHeader = NoteKoiPalette.AdminHeaderDark,    // #24102F
    onAdminHeader = NoteKoiPalette.PaperBackground,  // 16.60:1
    onAdminHeaderMuted = Color(0xFFD8C9DF),          // 11.21:1 on #24102F
    activeTab = NoteKoiPalette.ActiveTabLight,       // #F0D9AC
    onActiveTab = NoteKoiPalette.TextPrimary,        // 12.79:1
    progress = NoteKoiPalette.ProgressAmber,         // #A9762A (3.72:1 UI contrast on #FAF7FB)
    progressTrack = Color(0xFFECE0CE),
    progressText = NoteKoiPalette.ProgressTextLight, // #7D5312 (6.34:1 on #FAF7FB)
    onProgress = Color(0xFF1A0A22),                  // dark ink on amber
    gold = NoteKoiPalette.Gold,                      // #E9C893
    onGold = NoteKoiPalette.TextPrimary,             // 11.05:1
    orchid = NoteKoiPalette.Orchid,                  // #7A2E8E (7.57:1 on #FAF7FB)
    onOrchid = Color(0xFFFFFFFF),                    // 8.05:1
    warningContainer = Color(0xFFFBEAC6),
    onWarningContainer = Color(0xFF3F2A04),          // 11.45:1
    successContainer = Color(0xFFDCF3E5),
    onSuccessContainer = Color(0xFF123822),          // 11.15:1
    glassFill = Color(0xCCFFFFFF),                   // 80% white translucent fallback
    glassBorder = Color(0x333B1250),                 // subtle plum hairline
    headerGradientStart = Color(0xFF3B1250),
    headerGradientEnd = Color(0xFF24102F),
)

val NoteKoiDarkExtendedColors = NoteKoiExtendedColors(
    isDark = true,
    adminHeader = NoteKoiPalette.NocturneHeader,     // #0E0713
    onAdminHeader = NoteKoiPalette.PaperBackground,  // 18.67:1
    onAdminHeaderMuted = Color(0xFFCBBBD3),          // 10.95:1 on #0E0713
    activeTab = NoteKoiPalette.NocturneActiveTab,    // #50391A
    onActiveTab = NoteKoiPalette.ActiveTabLight,     // #F0D9AC (7.84:1)
    progress = NoteKoiPalette.NocturneProgress,      // #D9A455 (8.60:1 on #140B1A)
    progressTrack = Color(0xFF3A2944),
    progressText = NoteKoiPalette.Gold,              // #E9C893 (12.03:1 on #140B1A)
    onProgress = Color(0xFF1A0F00),                  // 8.44:1
    gold = NoteKoiPalette.Gold,                      // #E9C893
    onGold = NoteKoiPalette.TextPrimary,             // 11.05:1
    orchid = NoteKoiPalette.NocturneOrchid,          // #C97CE0 (6.81:1 on #140B1A)
    onOrchid = Color(0xFF24092E),
    warningContainer = Color(0xFF4B330B),
    onWarningContainer = Color(0xFFFDE7BA),          // 9.74:1
    successContainer = Color(0xFF183B27),
    onSuccessContainer = Color(0xFFCBEED8),          // 9.90:1
    glassFill = Color(0xB822142B),                   // 72% nocturne plum fallback
    glassBorder = Color(0x33E9C893),                 // subtle gold hairline
    headerGradientStart = Color(0xFF2B103D),
    headerGradientEnd = Color(0xFF0E0713),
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
    // Hardcoded false so Android Material You never overrides Royal Plum & Gold.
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
// Dedicated Dark Document Viewer Tokens (Plum Accents, AA+ Contrast)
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
    background = NoteKoiPalette.NocturneHeader,        // #0E0713
    surface = NoteKoiPalette.NocturneSurfaceLow,       // #1B1023
    surfaceBorder = Color(0xFF473353),                 // Nocturne outlineVariant
    controlBorder = Color(0xFF8F7D9A),                 // Nocturne outline
    onSurface = Color(0xFFF3EDF6),                     // 16.4:1 on #1B1023
    onSurfaceMuted = Color(0xFFC9B9D1),                // 9.3:1 on #1B1023
    accent = NoteKoiPalette.NocturnePrimary,           // #DEC0F0 (11.1:1 on #1B1023)
    protectedBadgeBg = Color(0xFF622274),              // Dark tertiaryContainer
    protectedBadgeFg = Color(0xFFF7E5FC),              // 8.8:1 on #622274
    protectedBannerBg = Color(0xFFF3E1FA),             // Light tertiaryContainer
    protectedBannerFg = Color(0xFF2B0836),             // 14.2:1 on #F3E1FA
    pagePaper = NoteKoiPalette.PaperBackground,        // #FAF7FB
    pageInk = NoteKoiPalette.TextPrimary,              // 16.6:1 on #FAF7FB
)

val LocalNoteKoiViewerColors = staticCompositionLocalOf { NoteKoiDarkViewerColors }

object NoteKoiViewerTokens {
    val colors: NoteKoiViewerColors
        @Composable get() = LocalNoteKoiViewerColors.current
}

/**
 * Wraps the in-app document viewer with dedicated dark Nocturne Plum viewer tokens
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
