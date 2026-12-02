package com.itetsu.ma.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class MaColors(
    val background: Color,
    val surface: Color,
    val alt: Color,
    val text: Color,
    val secondary: Color,
    val border: Color,
    val accent: Color,
    val onAccent: Color,
    val micro: Color,
    val microSoft: Color,
)

internal val Paper = MaColors(
    Color(0xFFF7F3EB), Color(0xFFFFFCF6), Color(0xFFEFE8DA), Color(0xFF1B1916),
    Color(0xFF6D6558), Color(0xFFE2D8C7), Color(0xFFC2452A), Color(0xFFFFF8F2),
    Color(0xFF3F7D63), Color(0xFFDCEBE2),
)
internal val Sumi = MaColors(
    Color(0xFF0E0D0B), Color(0xFF181613), Color(0xFF232019), Color(0xFFF3EEE2),
    Color(0xFFA69C8B), Color(0xFF332E25), Color(0xFFF0764F), Color(0xFF1A0F0A),
    Color(0xFF7FBFA1), Color(0xFF1C2B23),
)
val LocalMaColors = staticCompositionLocalOf { Paper }
