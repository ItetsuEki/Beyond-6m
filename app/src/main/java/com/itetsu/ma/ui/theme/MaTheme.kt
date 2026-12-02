package com.itetsu.ma.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.itetsu.ma.core.model.ThemeMode

@Composable
fun MaTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = mode == ThemeMode.SUMI || mode == ThemeMode.SYSTEM && isSystemInDarkTheme()
    val colors = if (dark) Sumi else Paper
    val base = if (dark) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalMaColors provides colors) {
        MaterialTheme(
            colorScheme = base.copy(
                primary = colors.accent, onPrimary = colors.onAccent,
                background = colors.background, onBackground = colors.text,
                surface = colors.surface, onSurface = colors.text,
                surfaceVariant = colors.alt, onSurfaceVariant = colors.secondary,
                outline = colors.border,
            ),
            typography = MaType,
            content = content,
        )
    }
}
