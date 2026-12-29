/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-FileCopyrightText: AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.gamebar

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import com.android.axion.blur.AxBlurSurfaceDefaults
import com.android.axion.blur.axBlurBackground
import com.android.axion.blur.rememberAxBlurEnabled
import com.android.axion.compose.theme.rememberAxionTypography
import com.crdroid.gamespace.data.AppSettings

enum class OverlayStyle { DEFAULT, GLASS, TINTED }

@Immutable
data class OverlaySurfaceTokens(
    val style: OverlayStyle,
    val useBlur: Boolean,
    val panelContainer: Color,
    val panelBlurTint: Color,
    val cardContainer: Color,
    val controlContainer: Color,
    val borderColor: Color,
)

val LocalOverlayTokens = staticCompositionLocalOf {
    OverlaySurfaceTokens(
        style = OverlayStyle.DEFAULT,
        useBlur = false,
        panelContainer = Color.Unspecified,
        panelBlurTint = Color.Unspecified,
        cardContainer = Color.Unspecified,
        controlContainer = Color.Unspecified,
        borderColor = Color.Unspecified,
    )
}

private fun readOverlayStyle(context: Context): OverlayStyle {
    val raw = PreferenceManager.getDefaultSharedPreferences(context)
        .getString(AppSettings.KEY_OVERLAY_STYLE, "0")
        ?.toIntOrNull() ?: 0
    return OverlayStyle.entries.getOrElse(raw) { OverlayStyle.DEFAULT }
}

/**
 * Material 3 Expressive theme for WindowManager overlays.
 * Uses Axion SDK typography, dynamic light/dark color scheme, expressive motion scheme,
 * and optional [com.android.axion.blur] backdrop blur without wrapping in an opaque root Surface.
 */
@Composable
fun OverlayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }
    val typography = rememberAxionTypography()
    val systemBlurEnabled = rememberAxBlurEnabled()

    var style by remember(context) { mutableStateOf(readOverlayStyle(context)) }
    DisposableEffect(context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AppSettings.KEY_OVERLAY_STYLE) {
                style = readOverlayStyle(context)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = typography,
        motionScheme = MotionScheme.expressive(),
    ) {
        val scheme = MaterialTheme.colorScheme
        val tokens = when (style) {
            OverlayStyle.DEFAULT -> OverlaySurfaceTokens(
                style = style,
                useBlur = false,
                panelContainer = scheme.surfaceContainer.copy(alpha = 0.94f),
                panelBlurTint = scheme.surfaceContainer.copy(alpha = 0.80f),
                cardContainer = scheme.surfaceContainerHigh,
                controlContainer = scheme.surfaceContainerHighest,
                borderColor = scheme.outlineVariant.copy(alpha = 0.55f),
            )
            OverlayStyle.GLASS -> OverlaySurfaceTokens(
                style = style,
                useBlur = systemBlurEnabled,
                panelContainer = AxBlurSurfaceDefaults.surfaceColor(alpha = 0.82f),
                panelBlurTint = AxBlurSurfaceDefaults.tintColor(),
                cardContainer = scheme.surfaceContainerHigh.copy(alpha = 0.68f),
                controlContainer = scheme.surfaceContainerHighest.copy(alpha = 0.72f),
                borderColor = scheme.outlineVariant.copy(alpha = 0.65f),
            )
            OverlayStyle.TINTED -> OverlaySurfaceTokens(
                style = style,
                useBlur = systemBlurEnabled,
                panelContainer = scheme.surfaceContainerHigh.copy(alpha = 0.88f),
                panelBlurTint = AxBlurSurfaceDefaults.tintColor(scheme.primaryContainer),
                cardContainer = scheme.surfaceContainerLowest.copy(alpha = 0.55f),
                controlContainer = scheme.secondaryContainer.copy(alpha = 0.55f),
                borderColor = scheme.primary.copy(alpha = 0.36f),
            )
        }

        CompositionLocalProvider(
            LocalContentColor provides scheme.onSurface,
            LocalOverlayTokens provides tokens,
            content = content,
        )
    }
}

/**
 * Overlay container that applies real Axion backdrop blur (`ax_blur`) for Glass/Tinted styles
 * and cleanly falls back to a Material 3 Expressive tonal [Surface] otherwise.
 */
@Composable
fun OverlaySurface(
    shape: Shape,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalOverlayTokens.current
    if (tokens.useBlur) {
        Box(
            modifier = modifier
                .clip(shape)
                .axBlurBackground(
                    enabled = true,
                    fallbackColor = tokens.panelContainer,
                    tintColor = tokens.panelBlurTint,
                    cornerRadius = cornerRadius,
                )
                .border(BorderStroke(1.dp, tokens.borderColor), shape),
            contentAlignment = contentAlignment,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = tokens.panelContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, tokens.borderColor),
        ) {
            Box(contentAlignment = contentAlignment, content = content)
        }
    }
}
