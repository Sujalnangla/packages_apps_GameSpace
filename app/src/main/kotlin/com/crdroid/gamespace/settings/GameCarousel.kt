/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-FileCopyrightText: AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.gameModeColors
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
    val carouselHeight = if (isLandscape) 168.dp else 212.dp
    if (games == null) {
        Box(
            modifier = modifier.fillMaxWidth().height(carouselHeight),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator()
        }
        return
    }

    val context = LocalContext.current
    val itemCount = games.size + 1
    val carouselState = rememberCarouselState { itemCount }
    val preferredWidth = if (isLandscape) 248.dp else 236.dp

    HorizontalMultiBrowseCarousel(
        state = carouselState,
        preferredItemWidth = preferredWidth,
        itemSpacing = 12.dp,
        contentPadding = PaddingValues(horizontal = 4.dp),
        modifier = modifier.fillMaxWidth().height(carouselHeight),
    ) { index ->
        if (index < games.size) {
            val game = games[index]
            val isFocused = game.packageName == focusedPackage
            val modeColors = gameModeColors(game.mode)
            val scheme = MaterialTheme.colorScheme
            val motion = MaterialTheme.motionScheme
            val cardShape = MaterialTheme.shapes.extraLargeIncreased
            val paletteTint = game.color?.let(::Color) ?: modeColors.container

            val borderColor by animateColorAsState(
                targetValue = if (isFocused) modeColors.accent else scheme.outlineVariant.copy(alpha = 0.5f),
                animationSpec = motion.defaultEffectsSpec(),
                label = "carousel_border",
            )
            val surfaceBase by animateColorAsState(
                targetValue = if (isFocused) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh,
                animationSpec = motion.defaultEffectsSpec(),
                label = "carousel_surface",
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .maskClip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            0f to paletteTint.copy(alpha = if (isFocused) 0.34f else 0.18f),
                            0.65f to surfaceBase,
                            1f to surfaceBase,
                        )
                    )
                    .border(
                        BorderStroke(if (isFocused) 2.dp else 1.dp, borderColor),
                        cardShape,
                    )
                    .clickable(onClickLabel = game.label, role = Role.Button) {
                        if (isFocused) onConfigureGame(game.packageName) else onFocusGame(game)
                    }
                    .padding(16.dp),
            ) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd),
                    shape = CircleShape,
                    color = modeColors.container,
                    contentColor = modeColors.onContainer,
                ) {
                    Text(
                        text = context.describeGameMode(game.mode),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                // Abstract MaterialShape strictly on the focused game's artwork badge (never on text containers)
                val iconShape = if (isFocused) {
                    MaterialShapes.Cookie9Sided.toShape()
                } else {
                    MaterialTheme.shapes.large
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(if (isLandscape) 58.dp else 72.dp)
                        .clip(iconShape)
                        .background(scheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = game.icon,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = game.label,
                        style = if (isFocused) {
                            MaterialTheme.typography.titleMediumEmphasized
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isFocused && game.launchable) {
                        FilledIconButton(
                            onClick = { onLaunchGame(game.packageName) },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = modeColors.accent,
                                contentColor = modeColors.onAccent,
                            ),
                            modifier = Modifier.size(40.dp),
                        ) {
                            GameSpaceIcon(
                                R.drawable.ic_play_arrow,
                                contentDescription = stringResource(R.string.launch_game),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        } else {
            val scheme = MaterialTheme.colorScheme
            val cardShape = MaterialTheme.shapes.extraLargeIncreased
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .maskClip(cardShape)
                    .background(scheme.surfaceContainerHigh)
                    .border(BorderStroke(1.dp, scheme.outlineVariant), cardShape)
                    .clickable(role = Role.Button, onClick = onAddGame)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(MaterialShapes.Clover4Leaf.toShape())
                            .background(scheme.tertiaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        GameSpaceIcon(
                            R.drawable.ic_add,
                            contentDescription = null,
                            tint = scheme.onTertiaryContainer,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.add_game),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
