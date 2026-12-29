/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.gamebar

import android.app.GameManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceManager
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.ui.theme.ConsolePalette
import com.crdroid.gamespace.ui.theme.GameAccentColors
import com.crdroid.gamespace.ui.theme.LocalGameAccent
import com.crdroid.gamespace.ui.theme.accentForGameMode

@Immutable
data class OverlayColors(
    val panel: Color,
    val surfaceEffect1: Color,
    val surfaceEffect2: Color,
    val edge: Color,
)

val LocalOverlayColors = staticCompositionLocalOf {
    OverlayColors(
        panel = Color(0x660B101A),
        surfaceEffect1 = Color(0x4D192233),
        surfaceEffect2 = Color(0x28FFFFFF),
        edge = Color(0x42FFFFFF),
    )
}

private enum class OverlayStyle { DEFAULT, GLASS, TINTED }

fun overlayColors(context: Context, accent: GameAccentColors): OverlayColors {
    val style = OverlayStyle.entries.getOrElse(
        PreferenceManager.getDefaultSharedPreferences(context)
            .getString(AppSettings.KEY_OVERLAY_STYLE, "1")?.toIntOrNull() ?: 1
    ) { OverlayStyle.GLASS }

    return when (style) {
        // Default: translucent dark glass (~40% panel, ~30% cards)
        OverlayStyle.DEFAULT -> OverlayColors(
            panel = Color(0x660B101A),
            surfaceEffect1 = Color(0x4D192233),
            surfaceEffect2 = Color(0x28FFFFFF),
            edge = Color(0x42FFFFFF),
        )
        // Glass: ultra-clear HUD (~24% panel) so the live game shines through
        OverlayStyle.GLASS -> OverlayColors(
            panel = Color(0x3D080D16),
            surfaceEffect1 = Color(0x38151E2E),
            surfaceEffect2 = Color(0x24FFFFFF),
            edge = accent.primary.copy(alpha = 0.45f),
        )
        // Tinted: mode-reactive translucent glass (~56% panel)
        OverlayStyle.TINTED -> OverlayColors(
            panel = Color(
                red = 0.05f + accent.primary.red * 0.14f,
                green = 0.07f + accent.primary.green * 0.14f,
                blue = 0.12f + accent.primary.blue * 0.14f,
                alpha = 0.56f,
            ),
            surfaceEffect1 = Color(
                red = 0.09f + accent.primary.red * 0.16f,
                green = 0.12f + accent.primary.green * 0.16f,
                blue = 0.18f + accent.primary.blue * 0.16f,
                alpha = 0.42f,
            ),
            surfaceEffect2 = accent.primary.copy(alpha = 0.18f),
            edge = accent.primary.copy(alpha = 0.58f),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OverlayTheme(
    gameMode: Int = GameManager.GAME_MODE_STANDARD,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val target = accentForGameMode(gameMode)
    val primary by animateColorAsState(target.primary, tween(220), label = "overlay_accent")
    val glow by animateColorAsState(target.primaryGlow, tween(220), label = "overlay_glow")
    val container by animateColorAsState(target.container, tween(220), label = "overlay_container")
    val onContainer by animateColorAsState(target.onContainer, tween(220), label = "overlay_on_container")
    val edge by animateColorAsState(target.edge, tween(220), label = "overlay_edge")
    val accent = GameAccentColors(primary, glow, container, onContainer, edge)
    val overlayColors = remember(context, accent) { overlayColors(context, accent) }

    val colorScheme = darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF061018),
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = glow,
        onSecondary = Color(0xFF0B0E14),
        secondaryContainer = ConsolePalette.SurfaceElevated,
        onSecondaryContainer = ConsolePalette.TextPrimary,
        background = Color.Transparent,
        onBackground = ConsolePalette.TextPrimary,
        surface = ConsolePalette.Surface,
        onSurface = ConsolePalette.TextPrimary,
        surfaceVariant = ConsolePalette.SurfaceElevated,
        onSurfaceVariant = ConsolePalette.TextSecondary,
        outline = ConsolePalette.Edge,
        outlineVariant = ConsolePalette.EdgeSubtle,
        error = ConsolePalette.Alert,
        errorContainer = ConsolePalette.AlertContainer,
    )

    // Intentionally does NOT wrap content in an opaque Surface so WindowManager overlays stay transparent
    MaterialExpressiveTheme(colorScheme = colorScheme, motionScheme = MotionScheme.expressive()) {
        CompositionLocalProvider(
            LocalGameAccent provides accent,
            LocalOverlayColors provides overlayColors,
            content = content,
        )
    }
}
