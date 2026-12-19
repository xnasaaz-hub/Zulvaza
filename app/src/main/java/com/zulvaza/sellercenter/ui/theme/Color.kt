package com.zulvaza.sellercenter.ui.theme

import androidx.compose.ui.graphics.Color

// ZULVAZA Seller Center — Crisp Modern Commerce Studio Palette
val ZulvazaOrange = Color(0xFFFF5500)
val ZulvazaOrangeDark = Color(0xFFD94400)
val ZulvazaOrangeSoft = Color(0xFFFFF0E8)
val ZulvazaNavy = Color(0xFF0B1220)
val ZulvazaNavyLight = Color(0xFF1A253A)
val ZulvazaNavySoft = Color(0xFFEEF2F8)

// Clean Porcelain Light Surfaces (Modern High-Contrast Commerce Look)
val LightBackground = Color(0xFFF5F7FB)
val CardWhite = Color(0xFFFFFFFF)
val SurfaceWarm = Color(0xFFEEF1F7)
val SlateBorder = Color(0xFFE3E8F2)
val SlateMuted = Color(0xFF64748B)
val CharcoalText = Color(0xFF0F172A)

// Midnight Dark Surfaces
val DarkBackground = Color(0xFF090D16)
val DarkSurface = Color(0xFF111827)
val DarkCard = Color(0xFF172033)
val DarkBorder = Color(0xFF26334D)
val DarkTextPrimary = Color(0xFFF8FAFC)
val DarkTextSecondary = Color(0xFF94A3B8)

// Semantic Status Colors
val SuccessGreen = Color(0xFF059669)
val SuccessGreenSoft = Color(0xFFECFDF5)
val ErrorRed = Color(0xFFE11D48)
val ErrorRedSoft = Color(0xFFFFF1F2)
val WarningAmber = Color(0xFFD97706)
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

// Appearance Theme Presets
enum class ThemePreset(
    val displayName: String,
    val subtitle: String,
    val primary: Color,
    val primaryDark: Color,
    val softLight: Color,
    val softDark: Color,
    val onSoftDark: Color
) {
    SUNSET(
        displayName = "Sunset Orange",
        subtitle = "Signature ZULVAZA",
        primary = Color(0xFFFF5500),
        primaryDark = Color(0xFFD94400),
        softLight = Color(0xFFFFF0E8),
        softDark = Color(0xFF431607),
        onSoftDark = Color(0xFFFFD8C8)
    ),
    OCEAN(
        displayName = "Ocean Blue",
        subtitle = "Crisp commerce blue",
        primary = Color(0xFF2563EB),
        primaryDark = Color(0xFF1D4ED8),
        softLight = Color(0xFFEFF6FF),
        softDark = Color(0xFF172554),
        onSoftDark = Color(0xFFDBEAFE)
    ),
    EMERALD(
        displayName = "Emerald Green",
        subtitle = "Fresh studio green",
        primary = Color(0xFF059669),
        primaryDark = Color(0xFF047857),
        softLight = Color(0xFFECFDF5),
        softDark = Color(0xFF064E3B),
        onSoftDark = Color(0xFFD1FAE5)
    ),
    VIOLET(
        displayName = "Royal Violet",
        subtitle = "Elevated modern purple",
        primary = Color(0xFF7C3AED),
        primaryDark = Color(0xFF6D28D9),
        softLight = Color(0xFFF5F3FF),
        softDark = Color(0xFF2E1065),
        onSoftDark = Color(0xFFEDE9FE)
    )
}

