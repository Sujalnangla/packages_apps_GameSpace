/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.ui.theme

import android.app.GameManager
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

@Immutable
data class GameAccentColors(
    val primary: Color,
    val primaryGlow: Color,
    val container: Color,
    val onContainer: Color,
    val edge: Color,
)

object ConsolePalette {
    val Canvas = Color(0xFF0A0D12)
    val Surface = Color(0xFF131924)
    val SurfaceElevated = Color(0xFF1C2434)
    val Edge = Color(0x28FFFFFF)
    val EdgeSubtle = Color(0x18FFFFFF)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextMuted = Color(0xFF94A3B8)
    val Alert = Color(0xFFFF6B6B)
    val AlertContainer = Color(0x40EF4444)
    val Success = Color(0xFF4ADE80)
}

fun accentForGameMode(
    systemMode: Int,
    m3Primary: Color = Color(0xFF38BDF8),
): GameAccentColors = when (systemMode) {
    GameManager.GAME_MODE_BATTERY -> GameAccentColors(
        primary = Color(0xFF22C55E),
        primaryGlow = Color(0xFF4ADE80),
        container = Color(0x80134E2A),
        onContainer = Color(0xFFDCFCE7),
        edge = Color(0x8022C55E),
    )
    GameManager.GAME_MODE_PERFORMANCE -> GameAccentColors(
        primary = Color(0xFFF97316),
        primaryGlow = Color(0xFFEF4444),
        container = Color(0x80541B0D),
        onContainer = Color(0xFFFFEDD5),
        edge = Color(0x88F97316),
    )
    else -> GameAccentColors(
        primary = m3Primary,
        primaryGlow = Color(0xFF7DD3FC),
        container = m3Primary.copy(alpha = 0.24f),
        onContainer = Color(0xFFE0F2FE),
        edge = m3Primary.copy(alpha = 0.55f),
    )
}

val LocalGameAccent = staticCompositionLocalOf { accentForGameMode(GameManager.GAME_MODE_STANDARD) }

fun tabularTextStyle(base: TextStyle): TextStyle = base.copy(fontFeatureSettings = "tnum")
