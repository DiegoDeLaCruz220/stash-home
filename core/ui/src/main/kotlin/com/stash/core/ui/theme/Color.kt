package com.stash.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Brand constants (shared by both themes) ────────────────────────────────
// Dracari ember (the web app's dracari preset: primary 400/500/700, secondary 500/300/700).
val StashEmber = Color(0xFFEF4C00)
// Primary-600 (the web preset's light-mode primary).
val StashEmberOnLight = Color(0xFFDC2C00)
val StashEmberLight = Color(0xFFF67742)
val StashEmberDark = Color(0xFFB71C0E)
val StashAmber = Color(0xFFF9700E)
val StashAmberLight = Color(0xFFFFAA66)
val StashAmberDark = Color(0xFFC73800)
val StashSpotifyGreen = Color(0xFF1DB954)
val StashYouTubeRed = Color(0xFFFF0033)
// Last.fm brand red — the Sync-tab Last.fm source card's brand bar (issue #255).
val StashLastfmRed = Color(0xFFD51007)
val StashError = Color(0xFFFF6467)
val StashWarning = Color(0xFFF59E0B)
val StashSuccess = Color(0xFF10B981)

// ── Dark theme palette ─────────────────────────────────────────────────────
val StashBackground = Color(0xFF0B0908)
val StashSurface = Color(0xFF131110)
val StashElevatedSurface = Color(0xFF1A1816)

// ── AMOLED (pure-black dark) ───────────────────────────────────────────────
// Backgrounds and surfaces go to true #000000 so OLED pixels switch off;
// only the raised-container tier keeps a dim lift for hierarchy.
val StashAmoledSurfaceHigh = Color(0xFF141210)
val StashTextPrimary = Color(0xFFE7E4E2)
val StashTextSecondary = Color(0xFFA49F9C)
val StashTextTertiary = Color(0xFF76716E)
val StashGlassBackground = Color(0x0AFFFFFF)
val StashGlassBackgroundHover = Color(0x14FFFFFF)
val StashGlassBorder = Color(0x0FFFFFFF)
val StashGlassBorderBright = Color(0x24FFFFFF)

// ── Light theme palette (warm neutral, Dracari ember) ─────────
//
// Design goal: calm, sturdy, plain. The Dracari warm neutral scale (base-50..800) with
// the ember as the only accent.
val StashBackgroundLight = Color(0xFFFCF9F8)      // base-50, warm white
val StashSurfaceLight = Color(0xFFFFFFFF)          // pure white cards stand out
val StashElevatedSurfaceLight = Color(0xFFF6F3F2)  // base-100 for raised elements
val StashTextPrimaryLight = Color(0xFF2A2725)      // base-800, high contrast
val StashTextSecondaryLight = Color(0xFF57524F)    // base-600 for secondary text
val StashTextTertiaryLight = Color(0xFF76716E)     // base-500, lightest tier, for metadata
val StashGlassBackgroundLight = Color(0x0FB71C0E)  // 6% ember tint on white
val StashGlassBackgroundHoverLight = Color(0x1AB71C0E)
val StashGlassBorderLight = Color(0x1FB71C0E)      // 12% ember for subtle borders
val StashGlassBorderBrightLight = Color(0x33B71C0E)

@Immutable
data class StashExtendedColors(
    val spotifyGreen: Color = StashSpotifyGreen,
    val youtubeRed: Color = StashYouTubeRed,
    val lastfmRed: Color = StashLastfmRed,
    val amber: Color = StashAmber,
    val amberLight: Color = StashAmberLight,
    val amberDark: Color = StashAmberDark,
    val emberLight: Color = StashEmberLight,
    val emberDark: Color = StashEmberDark,
    val elevatedSurface: Color = StashElevatedSurface,
    val glassBackground: Color = StashGlassBackground,
    val glassBackgroundHover: Color = StashGlassBackgroundHover,
    val glassBorder: Color = StashGlassBorder,
    val glassBorderBright: Color = StashGlassBorderBright,
    val textTertiary: Color = StashTextTertiary,
    val warning: Color = StashWarning,
    val success: Color = StashSuccess,
)

/** Dark-theme instance of extended colors (current default). */
val StashExtendedColorsDark = StashExtendedColors()

/** Light-theme instance of extended colors — warm neutral palette. */
val StashExtendedColorsLight = StashExtendedColors(
    elevatedSurface = StashElevatedSurfaceLight,
    glassBackground = StashGlassBackgroundLight,
    glassBackgroundHover = StashGlassBackgroundHoverLight,
    glassBorder = StashGlassBorderLight,
    glassBorderBright = StashGlassBorderBrightLight,
    textTertiary = StashTextTertiaryLight,
    // Brand colors (spotify/youtube/amber/ember variants) stay identical —
    // they're identity markers, not theme-dependent.
)

val LocalStashColors = staticCompositionLocalOf { StashExtendedColorsDark }
