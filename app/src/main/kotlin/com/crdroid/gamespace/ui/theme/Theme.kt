/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.ui.theme

import android.app.GameManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GameSpaceTheme(
    gameMode: Int = GameManager.GAME_MODE_STANDARD,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base = dynamicDarkColorScheme(context)
    val target = accentForGameMode(gameMode, m3Primary = base.primary)
    val primary by animateColorAsState(target.primary, tween(240), label = "accent_primary")
    val glow by animateColorAsState(target.primaryGlow, tween(240), label = "accent_glow")
    val container by animateColorAsState(target.container, tween(240), label = "accent_container")
    val onContainer by animateColorAsState(target.onContainer, tween(240), label = "accent_on_container")
    val edge by animateColorAsState(target.edge, tween(240), label = "accent_edge")

    val accent = GameAccentColors(primary, glow, container, onContainer, edge)
    val colorScheme = base.copy(
        primary = primary,
        onPrimary = Color(0xFF061018),
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = glow,
        onSecondary = Color(0xFF0B0E14),
        background = ConsolePalette.Canvas,
        onBackground = ConsolePalette.TextPrimary,
        surface = ConsolePalette.Surface,
        onSurface = ConsolePalette.TextPrimary,
        surfaceVariant = ConsolePalette.SurfaceElevated,
        onSurfaceVariant = ConsolePalette.TextSecondary,
        surfaceContainer = ConsolePalette.Surface,
        surfaceContainerHigh = ConsolePalette.SurfaceElevated,
        surfaceContainerHighest = Color(0xFF242E42),
        surfaceBright = ConsolePalette.SurfaceElevated,
        outline = ConsolePalette.Edge,
        outlineVariant = ConsolePalette.EdgeSubtle,
        error = ConsolePalette.Alert,
        errorContainer = ConsolePalette.AlertContainer,
    )

    CompositionLocalProvider(LocalGameAccent provides accent) {
        MaterialExpressiveTheme(colorScheme = colorScheme, motionScheme = MotionScheme.expressive()) {
            Surface(color = ConsolePalette.Canvas, content = content)
        }
    }
}

@Composable
fun GameSpaceIcon(
    @DrawableRes id: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(painterResource(id), contentDescription = contentDescription, modifier = modifier, tint = tint)
}

// Roomy corners outside a stacked group, tight corners between its rows
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun Shapes.segmented(first: Boolean, last: Boolean): CornerBasedShape {
    val top = if (first) largeIncreased.topStart else extraSmall.topStart
    val bottom = if (last) largeIncreased.bottomStart else extraSmall.bottomStart
    return RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GameSpaceTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        enabled = enabled,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GameSpaceTonalIconButton(
    @DrawableRes icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier,
    ) {
        GameSpaceIcon(icon, contentDescription = contentDescription)
    }
}
