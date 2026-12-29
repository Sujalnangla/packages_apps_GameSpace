/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.ui.theme.ConsolePalette
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.LocalGameAccent
import com.crdroid.gamespace.ui.theme.accentForGameMode
import com.crdroid.gamespace.ui.viewmodel.RegisteredGame
import com.crdroid.gamespace.utils.GameModeUtils.Companion.describeGameMode

@Composable
fun GameCarousel(
    games: List<RegisteredGame>?,
    focusedPackage: String?,
    isLandscape: Boolean,
    onFocusGame: (RegisteredGame) -> Unit,
    onAddGame: () -> Unit,
    onConfigureGame: (String) -> Unit,
    onLaunchGame: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (games == null) {
        Box(modifier.fillMaxWidth().height(if (isLandscape) 156.dp else 196.dp))
        return
    }
    val context = LocalContext.current
    val accent = LocalGameAccent.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        games.forEach { game ->
            val isFocused = game.packageName == focusedPackage
            val cardScale by animateFloatAsState(
                if (isFocused) 1f else 0.90f,
                tween(220),
                label = "carousel_scale",
            )
            val modeAccent = accentForGameMode(game.mode)
            val cardAccent = game.color?.let(::Color) ?: modeAccent.primary
            val cardWidth = if (isLandscape) (if (isFocused) 224.dp else 166.dp) else (if (isFocused) 210.dp else 156.dp)
            val cardHeight = if (isLandscape) (if (isFocused) 156.dp else 130.dp) else (if (isFocused) 196.dp else 166.dp)

            Box(
                modifier = Modifier
                    .width(cardWidth)
                    .height(cardHeight)
                    .graphicsLayer {
                        scaleX = cardScale
                        scaleY = cardScale
                    }
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            0f to cardAccent.copy(alpha = if (isFocused) 0.52f else 0.26f),
                            0.65f to ConsolePalette.Surface,
                            1f to ConsolePalette.Canvas,
                        )
                    )
                    .border(
                        width = if (isFocused) 1.5.dp else 0.8.dp,
                        color = if (isFocused) modeAccent.primary else ConsolePalette.EdgeSubtle,
                        shape = RoundedCornerShape(24.dp),
                    )
                    .clickable(onClickLabel = game.label, role = Role.Button) {
                        if (isFocused) onConfigureGame(game.packageName) else onFocusGame(game)
                    }
                    .padding(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(modeAccent.container.copy(alpha = 0.9f))
                        .border(0.7.dp, modeAccent.edge, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = context.describeGameMode(game.mode),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = modeAccent.primary,
                        maxLines = 1,
                    )
                }

                Image(
                    bitmap = game.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(if (isLandscape) 52.dp else 64.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )

                Row(
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = game.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ConsolePalette.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isFocused && game.launchable) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(modeAccent.primary)
                                .clickable(role = Role.Button) { onLaunchGame(game.packageName) },
                            contentAlignment = Alignment.Center,
                        ) {
                            GameSpaceIcon(
                                R.drawable.ic_play_arrow,
                                contentDescription = stringResource(R.string.launch_game),
                                tint = Color(0xFF061018),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Add Game Card
        Box(
            modifier = Modifier
                .width(124.dp)
                .height(if (isLandscape) 130.dp else 166.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(ConsolePalette.Surface.copy(alpha = 0.72f))
                .border(0.8.dp, ConsolePalette.Edge, RoundedCornerShape(24.dp))
                .clickable(role = Role.Button, onClick = onAddGame),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.container)
                        .border(0.8.dp, accent.edge, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    GameSpaceIcon(
                        R.drawable.ic_add,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.add_game),
                    style = MaterialTheme.typography.labelMedium,
                    color = ConsolePalette.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}
