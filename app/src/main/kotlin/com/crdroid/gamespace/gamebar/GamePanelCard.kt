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
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.gamebar

import android.app.GameManager
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.SystemSettings
import com.crdroid.gamespace.data.rememberMemoryInfo
import com.crdroid.gamespace.gamebar.brightness.BrightnessInteractor
import com.crdroid.gamespace.gamebar.fps.FpsInteractor
import com.crdroid.gamespace.gamebar.panel.AppInfo
import com.crdroid.gamespace.gamebar.panel.CircularModeRow
import com.crdroid.gamespace.gamebar.panel.CircularToolBtn
import com.crdroid.gamespace.gamebar.panel.CompactFpsGraph
import com.crdroid.gamespace.gamebar.panel.CompactMusicCard
import com.crdroid.gamespace.gamebar.panel.CompactTilePill
import com.crdroid.gamespace.gamebar.panel.GameMode
import com.crdroid.gamespace.gamebar.panel.HeaderCircleButton
import com.crdroid.gamespace.gamebar.panel.HorizontalRamAndBrightnessRow
import com.crdroid.gamespace.gamebar.panel.PanelAimDrawer
import com.crdroid.gamespace.gamebar.panel.PanelEditDrawer
import com.crdroid.gamespace.gamebar.panel.PanelSystemDrawer
import com.crdroid.gamespace.gamebar.panel.QuickStartAppStrip
import com.crdroid.gamespace.gamebar.panel.fromSystemGameMode
import com.crdroid.gamespace.gamebar.panel.rememberBatteryInfo
import com.crdroid.gamespace.gamebar.panel.rememberDrawablePainter
import com.crdroid.gamespace.gamebar.panel.toSystemGameMode
import com.crdroid.gamespace.gamebar.tiles.TileRepository
import com.crdroid.gamespace.ui.theme.ConsolePalette
import com.crdroid.gamespace.ui.theme.LocalGameAccent
import com.crdroid.gamespace.ui.theme.tabularTextStyle
import com.crdroid.gamespace.utils.GameModeUtils
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// Re-export AppInfo into com.crdroid.gamespace.gamebar for existing callers like GameSideBar
typealias AppInfo = com.crdroid.gamespace.gamebar.panel.AppInfo

private const val LATENCY_INTERVAL_MS = 2000L
private const val HIGH_LATENCY_MS = 150
private val PanelShape = RoundedCornerShape(28.dp)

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

    val resolvedMaxHeight = if (maxHeight != Dp.Unspecified) maxHeight else {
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

    Surface(
        modifier = Modifier
            .width(panelWidth)
            .heightIn(max = resolvedMaxHeight),
        shape = PanelShape,
        color = LocalOverlayColors.current.panel,
        border = BorderStroke(0.8.dp, LocalOverlayColors.current.edge),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // 1. Compact Header + telemetry + circular game mode icons + Settings/Close
            CockpitHeader(
                title = gameInfo?.first ?: stringResource(R.string.settings_title),
                icon = gameInfo?.second,
                batteryLevel = battery.level,
                temperatureC = battery.temperatureC,
                charging = battery.charging,
                hotTempC = appSettings.heatWarningTemp.takeIf { appSettings.heatWarning },
                latencyMs = latencyMs,
                showModes = tileRepository.isProfilesVisible.value,
                selectedMode = selectedMode,
                onModeChange = { mode ->
                    gameModeUtils.setActiveGameMode(systemSettings, mode.toSystemGameMode())
                },
                onOpenSettings = onOpenSettings,
                onDismiss = onDismiss,
            )

            // 2. Real Music Player on the UPPER side (album art + song title + artist)
            if (tileRepository.isMusicControlsVisible.value) {
                CompactMusicCard(musicController)
            }

            // 3. Side-by-side horizontal row: [RAM + Boost] | [Brightness + Auto]
            HorizontalRamAndBrightnessRow(
                showRam = tileRepository.isBoostMemoryVisible.value,
                memory = memory,
                lastFreedBytes = tileRepository.lastFreedMemoryBytes.value,
                onBoost = tileRepository::boostMemory,
                showBrightness = tileRepository.isBrightnessVisible.value,
                brightnessInteractor = interactor,
            )

            // 4. Compact circular toggles row (Aim, FPS Graph, System, Edit)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(LocalOverlayColors.current.surfaceEffect1)
                    .border(0.6.dp, ConsolePalette.EdgeSubtle, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularToolBtn(
                    icon = CrosshairController.styleRes(appSettings.crosshairStyle),
                    contentDescription = stringResource(R.string.panel_aim),
                    active = tileRepository.isCrosshairEnabled.value || activeDrawer == CockpitDrawer.Aim,
                    onClick = {
                        activeDrawer = if (activeDrawer == CockpitDrawer.Aim) null else CockpitDrawer.Aim
                    },
                )
                CircularToolBtn(
                    icon = R.drawable.ic_fps,
                    contentDescription = stringResource(R.string.panel_fps),
                    active = tileRepository.isFpsGraphVisible.value,
                    onClick = {
                        tileRepository.setFpsGraphEnabled(!tileRepository.isFpsGraphVisible.value)
                    },
                )
                CircularToolBtn(
                    icon = R.drawable.ic_apps,
                    contentDescription = stringResource(R.string.panel_system),
                    active = activeDrawer == CockpitDrawer.System,
                    onClick = {
                        activeDrawer = if (activeDrawer == CockpitDrawer.System) null else CockpitDrawer.System
                    },
                )
                CircularToolBtn(
                    icon = R.drawable.ic_edit,
                    contentDescription = stringResource(R.string.cd_edit_tiles),
                    active = activeDrawer == CockpitDrawer.Edit,
                    onClick = {
                        activeDrawer = if (activeDrawer == CockpitDrawer.Edit) null else CockpitDrawer.Edit
                    },
                )
            }

            // 5. FPS Graph (HIDDEN by default — shown only when toggled ON)
            AnimatedVisibility(visible = tileRepository.isFpsGraphVisible.value) {
                CompactFpsGraph(interactor = fpsInteractor)
            }

            // 6. Optional inline drawer or default compact 1-row quick toggles
            AnimatedContent(
                targetState = activeDrawer,
                transitionSpec = { fadeIn(tween(140)).togetherWith(fadeOut(tween(100))) },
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
                    null -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (tileRepository.tiles.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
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
    showModes: Boolean,
    selectedMode: GameMode,
    onModeChange: (GameMode) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = LocalGameAccent.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(accent.container)
                .border(0.8.dp, accent.edge, CircleShape),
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
                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_sports_esports),
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ConsolePalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (batteryLevel >= 0) {
                    Text(
                        text = "$batteryLevel%",
                        style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                        color = if (charging) ConsolePalette.Success else ConsolePalette.TextSecondary,
                    )
                }
                Text(
                    text = "${temperatureC.roundToInt()}°C",
                    style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                    color = if (hotTempC != null && temperatureC >= hotTempC) ConsolePalette.Alert else ConsolePalette.TextSecondary,
                )
                latencyMs?.let {
                    Text(
                        text = stringResource(R.string.latency_ms, it),
                        style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                        color = if (it >= HIGH_LATENCY_MS) ConsolePalette.Alert else ConsolePalette.TextSecondary,
                    )
                }
            }
        }

        if (showModes) {
            CircularModeRow(selectedMode, onModeChange)
        }

        HeaderCircleButton(
            icon = R.drawable.ic_settings,
            contentDescription = stringResource(R.string.cd_open_settings),
            onClick = onOpenSettings,
        )
        HeaderCircleButton(
            icon = R.drawable.ic_close,
            contentDescription = stringResource(R.string.cd_dismiss),
            onClick = onDismiss,
        )
    }
}
