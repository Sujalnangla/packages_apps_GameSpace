/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-FileCopyrightText: AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.ui.theme

import android.app.GameManager
import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import com.android.axion.compose.theme.AxionTheme

/**
 * Root Material 3 Expressive theme for GameSpace activities, powered by Axion SDK's [AxionTheme]
 * (dynamic light/dark color scheme, variable expressive typography, and [MotionScheme.expressive]).
 */
@Composable
fun GameSpaceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    AxionTheme(darkTheme = darkTheme, applySystemBars = true) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, content = content)
    }
}

/**
 * Semantic Material 3 tonal roles mapped to each [GameManager] performance profile.
 * Uses only theme color roles so every mode harmonizes with light, dark, and dynamic wallpapers.
 */
@Immutable
data class GameModeColors(
    val accent: Color,
    val onAccent: Color,
    val container: Color,
    val onContainer: Color,
)

@Composable
fun gameModeColors(systemMode: Int): GameModeColors {
    val scheme = MaterialTheme.colorScheme
    return when (systemMode) {
        GameManager.GAME_MODE_BATTERY -> GameModeColors(
            accent = scheme.secondary,
            onAccent = scheme.onSecondary,
            container = scheme.secondaryContainer,
            onContainer = scheme.onSecondaryContainer,
        )
        GameManager.GAME_MODE_PERFORMANCE -> GameModeColors(
            accent = scheme.tertiary,
            onAccent = scheme.onTertiary,
            container = scheme.tertiaryContainer,
            onContainer = scheme.onTertiaryContainer,
        )
        else -> GameModeColors(
            accent = scheme.primary,
            onAccent = scheme.onPrimary,
            container = scheme.primaryContainer,
            onContainer = scheme.onPrimaryContainer,
        )
    }
}

fun tabularTextStyle(base: TextStyle): TextStyle = base.copy(fontFeatureSettings = "tnum")

@Composable
fun GameSpaceIcon(
    @DrawableRes id: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(id),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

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
