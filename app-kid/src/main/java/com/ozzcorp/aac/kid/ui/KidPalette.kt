package com.ozzcorp.aac.kid.ui

import androidx.compose.ui.graphics.Color

data class KidPalette(
    val bg: Color,
    val surface: Color,
    val text: Color,
    val mutedText: Color,
    val backBtnBg: Color,
    val backBtnText: Color,
    val maskedTile: Color
)

val LightKidPalette = KidPalette(
    bg = Color(0xFFF6F9FF),
    surface = Color(0xFFFFFFFF),
    text = Color(0xFF1A2332),
    mutedText = Color(0xFF5C6B82),
    backBtnBg = Color(0xFFDCE6F7),
    backBtnText = Color(0xFF1A2332),
    maskedTile = Color(0xFFE2EAF6)
)

val DarkKidPalette = KidPalette(
    bg = Color(0xFF121212),
    surface = Color(0xFF1C1C1C),
    text = Color(0xFFFFFFFF),
    mutedText = Color(0xFFB0BEC5),
    backBtnBg = Color(0xFF333333),
    backBtnText = Color(0xFFFFFFFF),
    maskedTile = Color(0xFF1E1E1E)
)
