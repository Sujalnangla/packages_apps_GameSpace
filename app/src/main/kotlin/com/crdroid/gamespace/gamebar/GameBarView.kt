/*
 * Copyright (C) 2025-2026 AxionOS
 *               2026 Lunaris AOSP
 *               2026 crDroid Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.crdroid.gamespace.gamebar

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.android.compose.animation.scene.SceneTransitionLayout
import com.android.compose.animation.scene.SwipeDetector
import com.android.compose.animation.scene.rememberMutableSceneTransitionLayoutState
import com.crdroid.gamespace.R
import com.crdroid.gamespace.ui.theme.tabularTextStyle
import kotlin.math.abs

private const val PILL_WIDTH_DP = 56
private const val PILL_BUTTON_SIZE_DP = 44
private const val NOTCH_WIDTH_DP = 18
private const val NOTCH_HEIGHT_DP = 56
private const val NOTCH_CHEVRON_SIZE_DP = 12
private const val NOTCH_TOUCH_WIDTH_DP = 32
private const val DRAG_THRESHOLD_DP = 12
private const val FPS_CIRCLE_SIZE_DP = 36

@Composable
fun GameBarView(
    showFps: Boolean,
    fpsText: String,
    isLocked: Boolean,
    isIdle: Boolean,
    idleAlpha: Float,
    dockedOnLeft: Boolean,
    mapperEnabled: Boolean,
    directPanelOpen: Boolean,
    onShowPanel: () -> Unit,
    onToggleLock: () -> Unit,
    onMapControls: () -> Unit,
    pillExpanded: Boolean,
    barTopPx: Int,
    onToggleFps: () -> Unit,
    onExpanded: () -> Unit,
    onCollapsed: () -> Unit,
    collapseRequestKey: Int,
    onDragStart: () -> Pair<Int, Int>,
    onDragUpdate: (Int, Int) -> Unit,
    onDragEnd: (Int, Int) -> Unit,
) {
    val state = rememberMutableSceneTransitionLayoutState(
        initialScene = GameBarScenes.Pill,
        transitions = GameBarTransitions,
    )
    val scope = rememberCoroutineScope()
    val noSwipe = remember {
        object : SwipeDetector {
            override fun detectSwipe(change: PointerInputChange) = false
        }
    }

    val animatedPillAlpha by animateFloatAsState(
        targetValue = if (isIdle) idleAlpha else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "pillAlpha",
    )

    LaunchedEffect(collapseRequestKey) {
        if (collapseRequestKey > 0) {
            state.setTargetScene(GameBarScenes.Pill, scope)
            onCollapsed()
        }
    }

    var startWindowX by remember { mutableIntStateOf(0) }
    var startWindowY by remember { mutableIntStateOf(0) }
    var accDragX by remember { mutableFloatStateOf(0f) }
    var accDragY by remember { mutableFloatStateOf(0f) }
    var repositioning by remember { mutableStateOf(false) }

    val pointerModifier = Modifier
        .pointerInput(dockedOnLeft) {
            val dragThresholdPx = DRAG_THRESHOLD_DP.dp.toPx()
            detectDragGestures(
                onDragStart = { _ ->
                    val pos = onDragStart()
                    startWindowX = pos.first
                    startWindowY = pos.second
                    accDragX = 0f
                    accDragY = 0f
                    repositioning = false
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    accDragX += dragAmount.x
                    accDragY += dragAmount.y
                    if (!repositioning &&
                        (abs(accDragY) > dragThresholdPx || abs(accDragX) > dragThresholdPx)
                    ) {
                        repositioning = true
                    }
                    if (repositioning) {
                        onDragUpdate(
                            startWindowX + accDragX.toInt(),
                            startWindowY + accDragY.toInt(),
                        )
                    }
                },
                onDragEnd = {
                    if (repositioning) {
                        onDragEnd(
                            startWindowX + accDragX.toInt(),
                            startWindowY + accDragY.toInt(),
                        )
                    } else {
                        onDragEnd(startWindowX, startWindowY)
                    }
                },
                onDragCancel = {
                    onDragEnd(startWindowX, startWindowY)
                },
            )
        }

    val density = LocalDensity.current
    val barTopDp = with(density) { barTopPx.toDp() }

    val sceneContent = @Composable {
        SceneTransitionLayout(
            state = state,
            swipeDetector = noSwipe,
        ) {
            scene(GameBarScenes.Pill) {
                PillTab(
                    dockedOnLeft = dockedOnLeft,
                    showFps = showFps,
                    fpsText = fpsText,
                    idleAlpha = animatedPillAlpha,
                    pointerModifier = pointerModifier,
                    onTap = {
                        if (directPanelOpen) {
                            onShowPanel()
                        } else {
                            state.setTargetScene(GameBarScenes.VerticalPill, scope)
                            onExpanded()
                        }
                    },
                    modifier = Modifier.element(GameBarElements.PillContent),
                )
            }
            scene(GameBarScenes.VerticalPill) {
                VerticalPill(
                    isLocked = isLocked,
                    mapperEnabled = mapperEnabled,
                    dockedOnLeft = dockedOnLeft,
                    showFps = showFps,
                    onToggleFps = onToggleFps,
                    onShowPanel = onShowPanel,
                    onToggleLock = onToggleLock,
                    onMapControls = onMapControls,
                    modifier = Modifier.element(GameBarElements.VerticalPillContent),
                )
            }
        }
    }

    if (pillExpanded) {
        val dismissAlignment = if (dockedOnLeft) AbsoluteAlignment.TopLeft else AbsoluteAlignment.TopRight
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        state.setTargetScene(GameBarScenes.Pill, scope)
                        onCollapsed()
                    },
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = barTopDp),
                contentAlignment = dismissAlignment,
            ) {
                sceneContent()
            }
        }
    } else {
        sceneContent()
    }
}

@Composable
private fun PillTab(
    dockedOnLeft: Boolean,
    showFps: Boolean,
    fpsText: String,
    idleAlpha: Float,
    pointerModifier: Modifier,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    if (showFps) {
        OverlaySurface(
            shape = CircleShape,
            cornerRadius = (FPS_CIRCLE_SIZE_DP / 2).dp,
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(FPS_CIRCLE_SIZE_DP.dp)
                .alpha(idleAlpha)
                .then(pointerModifier)
                .pointerInput(onTap) { detectTapGestures(onTap = { onTap() }) },
        ) {
            Text(
                text = fpsText,
                color = colors.primary,
                style = tabularTextStyle(MaterialTheme.typography.labelMediumEmphasized),
                maxLines = 1,
            )
        }
    } else {
        val notchShape = if (dockedOnLeft) {
            AbsoluteRoundedCornerShape(topRightPercent = 100, bottomRightPercent = 100)
        } else {
            AbsoluteRoundedCornerShape(topLeftPercent = 100, bottomLeftPercent = 100)
        }
        Box(
            modifier = modifier
                .width(NOTCH_TOUCH_WIDTH_DP.dp)
                .height(NOTCH_HEIGHT_DP.dp)
                .then(pointerModifier)
                .pointerInput(onTap) { detectTapGestures(onTap = { onTap() }) },
            contentAlignment = if (dockedOnLeft) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight,
        ) {
            OverlaySurface(
                shape = notchShape,
                cornerRadius = (NOTCH_WIDTH_DP / 2).dp,
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(NOTCH_WIDTH_DP.dp)
                    .height(NOTCH_HEIGHT_DP.dp)
                    .alpha(idleAlpha),
            ) {
                Icon(
                    painter = painterResource(
                        if (dockedOnLeft) R.drawable.ic_arrow_right
                        else R.drawable.ic_arrow_left
                    ),
                    contentDescription = stringResource(R.string.settings_title),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(NOTCH_CHEVRON_SIZE_DP.dp),
                )
            }
        }
    }
}

@Composable
private fun VerticalPill(
    isLocked: Boolean,
    mapperEnabled: Boolean,
    dockedOnLeft: Boolean,
    showFps: Boolean,
    onToggleFps: () -> Unit,
    onShowPanel: () -> Unit,
    onToggleLock: () -> Unit,
    onMapControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlaySurface(
        shape = CircleShape,
        cornerRadius = (PILL_WIDTH_DP / 2).dp,
        modifier = modifier
            .absolutePadding(
                left = if (dockedOnLeft) 12.dp else 0.dp,
                right = if (dockedOnLeft) 0.dp else 12.dp,
            )
            .width(PILL_WIDTH_DP.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PillToggleButton(
                icon = R.drawable.ic_fps,
                contentDescription = stringResource(R.string.tile_fps_info),
                checked = showFps,
                onCheckedChange = { onToggleFps() },
            )
            PillActionButton(
                icon = R.drawable.ic_dashboard,
                contentDescription = stringResource(R.string.settings_title),
                onClick = onShowPanel,
            )
            PillToggleButton(
                icon = if (isLocked) R.drawable.ic_lock else R.drawable.ic_lock_open,
                contentDescription = stringResource(R.string.lock_gesture_title),
                checked = isLocked,
                onCheckedChange = { onToggleLock() },
            )
            if (mapperEnabled) {
                PillActionButton(
                    icon = R.drawable.ic_sports_esports,
                    contentDescription = stringResource(R.string.mapper_map_controls),
                    onClick = onMapControls,
                )
            }
        }
    }
}

@Composable
private fun PillToggleButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalOverlayTokens.current
    val scheme = MaterialTheme.colorScheme
    FilledTonalIconToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = IconButtonDefaults.toggleableShapes(),
        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
            containerColor = tokens.controlContainer,
            contentColor = scheme.onSurfaceVariant,
            checkedContainerColor = scheme.primary,
            checkedContentColor = scheme.onPrimary,
        ),
        modifier = Modifier
            .size(PILL_BUTTON_SIZE_DP.dp)
            .semantics { stateDescription = if (checked) "On" else "Off" },
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun PillActionButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val tokens = LocalOverlayTokens.current
    val scheme = MaterialTheme.colorScheme
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = tokens.controlContainer,
            contentColor = scheme.onSurface,
        ),
        modifier = Modifier.size(PILL_BUTTON_SIZE_DP.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
        )
    }
}
