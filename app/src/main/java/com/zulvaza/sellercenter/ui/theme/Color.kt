package com.zulvaza.sellercenter.ui.theme

import androidx.compose.ui.graphics.Color

// ZULVAZA Brand Defaults (Prefer MaterialTheme.colorScheme in UI composables!)
val ZulvazaOrange = Color(0xFFFF5500)
val ZulvazaOrangeDark = Color(0xFFD94400)
val ZulvazaOrangeSoft = Color(0xFFFFF0E8)
val ZulvazaNavy = Color(0xFF0B1220)
val ZulvazaNavyLight = Color(0xFF1A253A)
val ZulvazaNavySoft = Color(0xFFEEF2F8)

// Clean Porcelain Light Surfaces
val LightBackground = Color(0xFFF6F7FA)
val CardWhite = Color(0xFFFFFFFF)
val SurfaceWarm = Color(0xFFEEF1F6)
val SlateBorder = Color(0xFFE2E6EF)
val SlateMuted = Color(0xFF5F6B7E)
val CharcoalText = Color(0xFF0F172A)

// Refined Obsidian Neutral Dark Surfaces (clean neutral dark, zero muddy cast)
val DarkBackground = Color(0xFF0A0C10)
val DarkSurface = Color(0xFF12161E)
val DarkCard = Color(0xFF181D27)
val DarkBorder = Color(0xFF262E3D)
val DarkTextPrimary = Color(0xFFF3F5F9)
val DarkTextSecondary = Color(0xFF9AA5B6)

// Semantic Status Colors
val SuccessGreen = Color(0xFF059669)
val SuccessGreenLight = Color(0xFF34D399)
val SuccessGreenSoft = Color(0xFFECFDF5)
val ErrorRed = Color(0xFFE11D48)
val ErrorRedLight = Color(0xFFFB7185)
val ErrorRedSoft = Color(0xFFFFF1F2)
val WarningAmber = Color(0xFFD97706)
val WarningAmberLight = Color(0xFFFBBF24)
val WarningAmberSoft = Color(0xFFFFFBEB)
val AccentTeal = Color(0xFF0D9488)
val AccentTealSoft = Color(0xFFF0FDFA)

// Social Brand Colors
val SocialFacebook = Color(0xFF1877F2)
val SocialInstagram = Color(0xFFE4405F)
val SocialWhatsApp = Color(0xFF25D366)
val SocialTikTok = Color(0xFF111827)
val SocialYouTube = Color(0xFFFF0000)
val SocialX = Color(0xFF0F1419)
val SocialLinkedIn = Color(0xFF0A66C2)
val SocialTelegram = Color(0xFF229ED9)

// Unified Single-Family Appearance Theme Presets
// Every preset keeps primary, secondary, tertiary, containers, and ribbon inside ONE color family.
enum class ThemePreset(
    val displayName: String,
    val subtitle: String,
    val primary: Color,
    val primaryDark: Color,
    val primaryOnDark: Color,
    val secondaryLight: Color,
    val secondaryDark: Color,
    val tertiaryLight: Color,
    val tertiaryDark: Color,
    val softLight: Color,
    val softDark: Color,
    val onSoftDark: Color,
    val ribbonTop: Color,
    val ribbonMid: Color,
    val ribbonBottom: Color,
    val ribbonAccentA: Color,
    val ribbonAccentB: Color,
    val ribbonShadow: Color
) {
    SUNSET(
        displayName = "Sunset Orange",
        subtitle = "Signature ZULVAZA",
        primary = Color(0xFFFF5500),
        primaryDark = Color(0xFFD94400),
        primaryOnDark = Color(0xFFFF7A33),
        secondaryLight = Color(0xFFC2410C),
        secondaryDark = Color(0xFFFB923C),
        tertiaryLight = Color(0xFFEA580C),
        tertiaryDark = Color(0xFFFDBA74),
        softLight = Color(0xFFFFF1E8),
        softDark = Color(0xFF3A1A0D),
        onSoftDark = Color(0xFFFFD8C4),
        ribbonTop = Color(0xFFFF7A26),
        ribbonMid = Color(0xFFFF5500),
        ribbonBottom = Color(0xFFE03E00),
        ribbonAccentA = Color(0xFFFFA04D),
        ribbonAccentB = Color(0xFFFF8833),
        ribbonShadow = Color(0xFFB82D00)
    ),
    OCEAN(
        displayName = "Ocean Blue",
        subtitle = "Crisp commerce blue",
        primary = Color(0xFF2563EB),
        primaryDark = Color(0xFF1D4ED8),
        primaryOnDark = Color(0xFF60A5FA),
        secondaryLight = Color(0xFF1E40AF),
        secondaryDark = Color(0xFF93C5FD),
        tertiaryLight = Color(0xFF0284C7),
        tertiaryDark = Color(0xFF7DD3FC),
        softLight = Color(0xFFEFF6FF),
        softDark = Color(0xFF112142),
        onSoftDark = Color(0xFFDBEAFE),
        ribbonTop = Color(0xFF3B82F6),
        ribbonMid = Color(0xFF2563EB),
        ribbonBottom = Color(0xFF1D4ED8),
        ribbonAccentA = Color(0xFF60A5FA),
        ribbonAccentB = Color(0xFF93C5FD),
        ribbonShadow = Color(0xFF1E3A8A)
    ),
    EMERALD(
        displayName = "Emerald Green",
        subtitle = "Fresh studio green",
        primary = Color(0xFF059669),
        primaryDark = Color(0xFF047857),
        primaryOnDark = Color(0xFF34D399),
        secondaryLight = Color(0xFF065F46),
        secondaryDark = Color(0xFF6EE7B7),
        tertiaryLight = Color(0xFF0D9488),
        tertiaryDark = Color(0xFF5EEAD4),
        softLight = Color(0xFFECFDF5),
        softDark = Color(0xFF0A2E24),
        onSoftDark = Color(0xFFD1FAE5),
        ribbonTop = Color(0xFF10B981),
        ribbonMid = Color(0xFF059669),
        ribbonBottom = Color(0xFF047857),
        ribbonAccentA = Color(0xFF34D399),
        ribbonAccentB = Color(0xFF6EE7B7),
        ribbonShadow = Color(0xFF064E3B)
    ),
    VIOLET(
        displayName = "Royal Violet",
        subtitle = "Modern studio purple",
        primary = Color(0xFF7C3AED),
        primaryDark = Color(0xFF6D28D9),
        primaryOnDark = Color(0xFFA78BFA),
        secondaryLight = Color(0xFF5B21B6),
        secondaryDark = Color(0xFFC4B5FD),
        tertiaryLight = Color(0xFF9333EA),
        tertiaryDark = Color(0xFFD8B4FE),
        softLight = Color(0xFFF5F3FF),
        softDark = Color(0xFF231347),
        onSoftDark = Color(0xFFEDE9FE),
        ribbonTop = Color(0xFF8B5CF6),
        ribbonMid = Color(0xFF7C3AED),
        ribbonBottom = Color(0xFF6D28D9),
        ribbonAccentA = Color(0xFFA78BFA),
        ribbonAccentB = Color(0xFFC4B5FD),
        ribbonShadow = Color(0xFF4C1D95)
    )
}
