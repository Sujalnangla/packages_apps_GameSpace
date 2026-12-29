/*
 * Copyright (C) 2025 AxionOS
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

import android.app.GameManager
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.SystemSettings
import com.crdroid.gamespace.data.rememberMemoryInfo
import com.crdroid.gamespace.gamebar.brightness.BrightnessInteractor
import com.crdroid.gamespace.gamebar.fps.FpsInteractor
import com.crdroid.gamespace.gamebar.panel.CompactFpsGraph
import com.crdroid.gamespace.gamebar.panel.CompactModeRow
import com.crdroid.gamespace.gamebar.panel.CompactMusicCard
import com.crdroid.gamespace.gamebar.panel.CompactTilePill
import com.crdroid.gamespace.gamebar.panel.HorizontalRamAndBrightnessRow
import com.crdroid.gamespace.gamebar.panel.PanelAimDrawer
import com.crdroid.gamespace.gamebar.panel.PanelEditDrawer
import com.crdroid.gamespace.gamebar.panel.PanelSystemDrawer
import com.crdroid.gamespace.gamebar.panel.QuickStartAppStrip
import com.crdroid.gamespace.gamebar.panel.fromSystemGameMode
import com.crdroid.gamespace.gamebar.panel.rememberBatteryInfo
import com.crdroid.gamespace.gamebar.panel.toSystemGameMode
import com.crdroid.gamespace.gamebar.tiles.TileRepository
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.tabularTextStyle
import com.crdroid.gamespace.utils.GameModeUtils
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// Re-export AppInfo into com.crdroid.gamespace.gamebar for existing callers like GameSideBar
typealias AppInfo = com.crdroid.gamespace.gamebar.panel.AppInfo

private const val LATENCY_INTERVAL_MS = 2000L
private const val HIGH_LATENCY_MS = 150

private enum class CockpitDrawer { Aim, System, Edit }

@Composable
fun GamePanelCard(
    interactor: BrightnessInteractor,
    fpsInteractor: FpsInteractor,
    musicController: MusicController,
    appSettings: AppSettings,
    apps: List<AppInfo>,
    gameModeUtils: GameModeUtils,
    systemSettings: SystemSettings,
    tileRepository: TileRepository,
    onDismiss: () -> Unit,
    panelWidth: Dp = 396.dp,
    maxHeight: Dp = Dp.Unspecified,
    isLocked: Boolean = false,
    onToggleLock: () -> Unit = {},
    onOpenSettings: () -> Unit = onDismiss,
) {
    val context = LocalContext.current
    val packageName = gameModeUtils.activeGame?.packageName
    val gameInfo = remember(packageName) {
        packageName?.let { pkg ->
            runCatching {
                val pm = context.packageManager
                val info = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(info).toString() to pm.getApplicationIcon(info)
            }.getOrNull()
        }
    }
    val selectedMode = fromSystemGameMode(gameModeUtils.activeGame?.mode ?: GameManager.GAME_MODE_STANDARD)
    var activeDrawer by remember { mutableStateOf<CockpitDrawer?>(null) }

    val resolvedMaxHeight = if (maxHeight != Dp.Unspecified) {
        maxHeight
    } else {
        (LocalConfiguration.current.screenHeightDp - 40).dp
    }
    val battery = rememberBatteryInfo()
    val memory = rememberMemoryInfo(2000L)
    val latencyMs by produceState<Int?>(null) {
        while (true) {
            value = withContext(Dispatchers.IO) { LatencyProbe.measureMs(context) }
            delay(LATENCY_INTERVAL_MS)
        }
    }
    val motion = MaterialTheme.motionScheme

    OverlaySurface(
        shape = MaterialTheme.shapes.extraLarge,
        cornerRadius = 28.dp,
        modifier = Modifier
            .width(panelWidth)
            .heightIn(max = resolvedMaxHeight),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 1. Header with game identity, tabular telemetry, Settings, and Close
            CockpitHeader(
                title = gameInfo?.first ?: stringResource(R.string.settings_title),
                icon = gameInfo?.second,
                batteryLevel = battery.level,
                temperatureC = battery.temperatureC,
                charging = battery.charging,
                hotTempC = appSettings.heatWarningTemp.takeIf { appSettings.heatWarning },
                latencyMs = latencyMs,
                onOpenSettings = onOpenSettings,
                onDismiss = onDismiss,
            )

            // 2. Connected M3 Expressive performance mode selector (shape + tonal color change)
            if (tileRepository.isProfilesVisible.value) {
                CompactModeRow(
                    selectedMode = selectedMode,
                    onModeSelected = { mode ->
                        gameModeUtils.setActiveGameMode(systemSettings, mode.toSystemGameMode())
                    },
                )
            }

            // 3. Music player card
            if (tileRepository.isMusicControlsVisible.value) {
                CompactMusicCard(musicController)
            }

            // 4. Side-by-side RAM (wavy progress + boost CTA) and Brightness
            HorizontalRamAndBrightnessRow(
                showRam = tileRepository.isBoostMemoryVisible.value,
                memory = memory,
                lastFreedBytes = tileRepository.lastFreedMemoryBytes.value,
                onBoost = tileRepository::boostMemory,
                showBrightness = tileRepository.isBrightnessVisible.value,
                brightnessInteractor = interactor,
            )

            // 5. Expressive floating pill dock for Aim, FPS Graph, System, Edit
            CockpitToolDock(
                crosshairIcon = CrosshairController.styleRes(appSettings.crosshairStyle),
                aimActive = tileRepository.isCrosshairEnabled.value || activeDrawer == CockpitDrawer.Aim,
                fpsActive = tileRepository.isFpsGraphVisible.value,
                systemActive = activeDrawer == CockpitDrawer.System,
                editActive = activeDrawer == CockpitDrawer.Edit,
                onToggleAim = {
                    activeDrawer = if (activeDrawer == CockpitDrawer.Aim) null else CockpitDrawer.Aim
                },
                onToggleFps = {
                    tileRepository.setFpsGraphEnabled(!tileRepository.isFpsGraphVisible.value)
                },
                onToggleSystem = {
                    activeDrawer = if (activeDrawer == CockpitDrawer.System) null else CockpitDrawer.System
                },
                onToggleEdit = {
                    activeDrawer = if (activeDrawer == CockpitDrawer.Edit) null else CockpitDrawer.Edit
                },
            )

            // 6. Optional live FPS graph
            AnimatedVisibility(
                visible = tileRepository.isFpsGraphVisible.value,
                enter = fadeIn(motion.defaultEffectsSpec()) + expandVertically(motion.defaultSpatialSpec()),
                exit = fadeOut(motion.fastEffectsSpec()) + shrinkVertically(motion.fastSpatialSpec()),
            ) {
                CompactFpsGraph(interactor = fpsInteractor)
            }

            // 7. Contextual drawer or quick toggles + quick-start strip
            AnimatedContent(
                targetState = activeDrawer,
                transitionSpec = {
                    fadeIn(motion.defaultEffectsSpec()).togetherWith(fadeOut(motion.fastEffectsSpec()))
                },
                label = "cockpit_drawer",
            ) { drawer ->
                when (drawer) {
                    CockpitDrawer.Aim -> PanelAimDrawer(
                        appSettings = appSettings,
                        tileRepository = tileRepository,
                        isLocked = isLocked,
                        onToggleLock = onToggleLock,
                    )
                    CockpitDrawer.System -> PanelSystemDrawer(
                        tileRepository = tileRepository,
                        appSettings = appSettings,
                        onOpenSettings = onOpenSettings,
                    )
                    CockpitDrawer.Edit -> PanelEditDrawer(
                        tileRepository = tileRepository,
                        onClose = { activeDrawer = null },
                    )
                    null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (tileRepository.tiles.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                tileRepository.tiles.forEach { tile ->
                                    CompactTilePill(tile)
                                }
                            }
                        }
                        if (apps.isNotEmpty()) {
                            QuickStartAppStrip(apps, onDismiss)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CockpitHeader(
    title: String,
    icon: Drawable?,
    batteryLevel: Int,
    temperatureC: Float,
    charging: Boolean,
    hotTempC: Int?,
    latencyMs: Int?,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = LocalOverlayTokens.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Image(
                    painter = rememberDrawablePainter(icon),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_sports_esports),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (batteryLevel >= 0) {
                    Text(
                        text = "$batteryLevel%",
                        style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                        color = if (charging) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "${temperatureC.roundToInt()}°C",
                    style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                    color = if (hotTempC != null && temperatureC >= hotTempC) {
                        scheme.error
                    } else {
                        scheme.onSurfaceVariant
                    },
                )
                latencyMs?.let { ms ->
                    Text(
                        text = stringResource(R.string.latency_ms, ms),
                        style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                        color = if (ms >= HIGH_LATENCY_MS) scheme.error else scheme.onSurfaceVariant,
                    )
                }
            }
        }

        FilledTonalIconButton(
            onClick = onOpenSettings,
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = tokens.controlContainer,
                contentColor = scheme.onSurface,
            ),
            modifier = Modifier.size(34.dp),
        ) {
            GameSpaceIcon(
                R.drawable.ic_settings,
                contentDescription = stringResource(R.string.cd_open_settings),
                modifier = Modifier.size(18.dp),
            )
        }
        FilledTonalIconButton(
            onClick = onDismiss,
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = tokens.controlContainer,
                contentColor = scheme.onSurface,
            ),
            modifier = Modifier.size(34.dp),
        ) {
            GameSpaceIcon(
                R.drawable.ic_close,
                contentDescription = stringResource(R.string.cd_dismiss),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun CockpitToolDock(
    crosshairIcon: Int,
    aimActive: Boolean,
    fpsActive: Boolean,
    systemActive: Boolean,
    editActive: Boolean,
    onToggleAim: () -> Unit,
    onToggleFps: () -> Unit,
    onToggleSystem: () -> Unit,
    onToggleEdit: () -> Unit,
) {
    val tokens = LocalOverlayTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        color = tokens.cardContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockToggleIcon(
                icon = crosshairIcon,
                contentDescription = stringResource(R.string.panel_aim),
                checked = aimActive,
                onCheckedChange = { onToggleAim() },
            )
            DockToggleIcon(
                icon = R.drawable.ic_fps,
                contentDescription = stringResource(R.string.panel_fps),
                checked = fpsActive,
                onCheckedChange = { onToggleFps() },
            )
            DockToggleIcon(
                icon = R.drawable.ic_apps,
                contentDescription = stringResource(R.string.panel_system),
                checked = systemActive,
                onCheckedChange = { onToggleSystem() },
            )
            DockToggleIcon(
                icon = R.drawable.ic_edit,
                contentDescription = stringResource(R.string.cd_edit_tiles),
                checked = editActive,
                onCheckedChange = { onToggleEdit() },
            )
        }
    }
}

@Composable
private fun DockToggleIcon(
    icon: Int,
    contentDescription: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = LocalOverlayTokens.current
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
            .size(38.dp)
            .semantics { stateDescription = if (checked) "Selected" else "Not selected" },
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp),
        )
    }
}
