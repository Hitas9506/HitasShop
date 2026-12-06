package com.example.hitasshop.ui.theme

import androidx.compose.ui.graphics.Color

object HitasColors {
    // Base
    val Background = Color(0xFFF5F5F7)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF2F2F2)
    val SurfaceSubtle = Color(0xFFE8E8E8)
    val Ink = Color(0xFF171717)
    val InkMuted = Color(0xFF6B6B6B)
    val IconInactive = Color(0xFF9E9E9E)
    val Border = Color(0xFFDCDCDC)
    val Glass = Color(0xFFFFFFFF).copy(alpha = 0.72f)
    val GlassStrong = Color(0xFFFFFFFF).copy(alpha = 0.88f)
    val GlassBorder = Color(0xFFFFFFFF).copy(alpha = 0.90f)
    val Shadow = Color(0x282050).copy(alpha = 0.14f)
    val ShadowStrong = Color(0x282050).copy(alpha = 0.30f)

    // Accent (Red brand)
    val Accent = Color(0xFFC0272D)
    val OnAccent = Color(0xFFFFFFFF)
    val AccentTint = Color(0xFFF4DADA)
    val OnAccentTint = Color(0xFF8E1A1F)

    // Positive (Green - in stock)
    val Positive = Color(0xFF3B7A4A)
    val PositiveTint = Color(0xFFE6F2E9)
    val OnPositiveTint = Color(0xFF23522F)

    // Warning (Amber - low stock)
    val Warning = Color(0xFFB45309)
    val WarningTint = Color(0xFFFEF3C7)
    val OnWarningTint = Color(0xFF92400E)

    // Info (Blue)
    val Info = Color(0xFF1D4ED8)
    val InfoTint = Color(0xFFDBEAFE)
    val OnInfoTint = Color(0xFF1E40AF)
}

