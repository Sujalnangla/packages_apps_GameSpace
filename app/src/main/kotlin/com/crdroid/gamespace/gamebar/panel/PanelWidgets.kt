/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-FileCopyrightText: AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.gamebar.panel

import android.app.ActivityOptions
import android.app.GameManager
import android.app.WindowConfiguration
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.UserHandle
import android.text.format.DateFormat
import android.text.format.Formatter
import android.util.Log
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.android.axion.compose.preferences.ExpressiveSwitch
import com.android.settingslib.display.BrightnessUtils.GAMMA_SPACE_MAX
import com.android.settingslib.display.BrightnessUtils.GAMMA_SPACE_MIN
import com.android.settingslib.display.BrightnessUtils.convertLinearToGammaFloat
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.MemorySnapshot
import com.crdroid.gamespace.gamebar.LocalOverlayTokens
import com.crdroid.gamespace.gamebar.MusicController
import com.crdroid.gamespace.gamebar.brightness.BrightnessInteractor
import com.crdroid.gamespace.gamebar.fps.FpsInteractor
import com.crdroid.gamespace.gamebar.fps.FpsStability
import com.crdroid.gamespace.gamebar.tiles.TileAction
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.gameModeColors
import com.crdroid.gamespace.ui.theme.tabularTextStyle
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

private const val TAG = "GamePanel"
private const val HAPTIC_SEGMENTS = 40

enum class GameMode(@StringRes val label: Int, @DrawableRes val icon: Int) {
    PowerSave(R.string.game_mode_battery, R.drawable.ic_energy_savings_leaf),
    Balanced(R.string.game_mode_balanced, R.drawable.ic_sports_esports),
    Performance(R.string.game_mode_performance, R.drawable.ic_electric_bolt),
}

fun GameMode.toSystemGameMode(): Int = when (this) {
    GameMode.Balanced -> GameManager.GAME_MODE_STANDARD
    GameMode.PowerSave -> GameManager.GAME_MODE_BATTERY
    GameMode.Performance -> GameManager.GAME_MODE_PERFORMANCE
}

fun fromSystemGameMode(value: Int): GameMode = when (value) {
    GameManager.GAME_MODE_PERFORMANCE -> GameMode.Performance
    GameManager.GAME_MODE_BATTERY -> GameMode.PowerSave
    else -> GameMode.Balanced
}

data class AppInfo(
    val name: String,
    val icon: Drawable,
    val packageName: String,
)

data class BatteryInfo(
    val level: Int = -1,
    val temperatureC: Float = 0f,
    val charging: Boolean = false,
)

@Composable
fun OverlayCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val tokens = LocalOverlayTokens.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.largeIncreased,
        color = tokens.cardContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(0.5.dp, tokens.borderColor),
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            content()
        }
    }
}

/**
 * Connected M3 Expressive mode selector for the in-game cockpit.
 * Unselected segments are tonal rounded squares; the selected mode morphs into a pill
 * using its semantic M3 tonal role (`secondary`, `primary`, or `tertiary`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactModeRow(
    selectedMode: GameMode,
    onModeSelected: (GameMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val tokens = LocalOverlayTokens.current
    val entries = GameMode.entries
    val buttonHeight = ButtonDefaults.ExtraSmallContainerHeight

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        entries.forEachIndexed { index, mode ->
            val checked = mode == selectedMode
            val modeColors = gameModeColors(mode.toSystemGameMode())
            ToggleButton(
                checked = checked,
                onCheckedChange = { nowChecked ->
                    if (nowChecked && !checked) {
                        view.performHapticFeedback(HapticFeedbackConstants.TOGGLE_ON)
                        onModeSelected(mode)
                    }
                },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.tonalToggleButtonColors(
                    containerColor = tokens.controlContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = modeColors.accent,
                    checkedContentColor = modeColors.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = buttonHeight)
                    .semantics { role = Role.RadioButton },
            ) {
                Icon(
                    painter = painterResource(mode.icon),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(mode.label),
                    style = if (checked) {
                        MaterialTheme.typography.labelSmallEmphasized
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Morphing quick-toggle pill for in-game tiles.
 * Selection changes both shape (rounded square -> full pill via fastSpatialSpec)
 * and tonal color (surface -> primary via defaultEffectsSpec).
 */
@Composable
fun CompactTilePill(tile: TileAction, modifier: Modifier = Modifier) {
    val isEnabled by tile.observeEnabled()
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val tokens = LocalOverlayTokens.current
    val motion = MaterialTheme.motionScheme

    val container by animateColorAsState(
        targetValue = if (isEnabled) scheme.primary else tokens.controlContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "tile_bg",
    )
    val content by animateColorAsState(
        targetValue = if (isEnabled) scheme.onPrimary else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec(),
        label = "tile_fg",
    )
    val corner by animateDpAsState(
        targetValue = if (isEnabled) 20.dp else 10.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "tile_corner",
    )
    val shape = RoundedCornerShape(corner)

    Surface(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(shape)
            .toggleable(
                value = isEnabled,
                role = Role.Checkbox,
                onValueChange = {
                    view.performHapticFeedback(
                        if (isEnabled) HapticFeedbackConstants.TOGGLE_OFF
                        else HapticFeedbackConstants.TOGGLE_ON
                    )
                    tile.toggle()
                },
            ),
        shape = shape,
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                painter = painterResource(if (isEnabled) tile.icon else tile.iconOff),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = tile.label,
                style = if (isEnabled) {
                    MaterialTheme.typography.labelSmallEmphasized
                } else {
                    MaterialTheme.typography.labelSmall
                },
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
        }
    }
}

/**
 * Compact Music Player card with M3E shape contrast:
 * filled primary Play/Pause button framed between tonal skip buttons,
 * and a decorative Cookie7Sided placeholder badge when no album art is present.
 */
@Composable
fun CompactMusicCard(controller: MusicController, modifier: Modifier = Modifier) {
    val hasMedia by controller.hasActiveMedia
    val title by controller.title
    val artist by controller.artist
    val albumArt by controller.albumArt
    val appIcon by controller.appIcon
    val isPlaying by controller.isPlaying
    val scheme = MaterialTheme.colorScheme
    val art = remember(albumArt) { albumArt?.asImageBitmap() }
    val badge = remember(appIcon) { appIcon?.toBitmap(36, 36)?.asImageBitmap() }

    OverlayCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(40.dp)) {
                val artShape = if (art != null) {
                    MaterialTheme.shapes.small
                } else {
                    MaterialShapes.Cookie7Sided.toShape()
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(artShape)
                        .background(scheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (art != null) {
                        Image(
                            bitmap = art,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_music_note),
                            contentDescription = null,
                            tint = scheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (hasMedia && badge != null) {
                    Image(
                        bitmap = badge,
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .align(Alignment.BottomEnd)
                            .offset(2.dp, 2.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainer)
                            .padding(1.dp)
                            .clip(CircleShape),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (hasMedia && title.isNotBlank()) title else stringResource(R.string.music_nothing_playing),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = scheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
                Text(
                    text = if (hasMedia && artist.isNotBlank()) artist else stringResource(R.string.music_tap_to_play),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = controller::skipToPrevious,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(32.dp),
            ) {
                GameSpaceIcon(
                    R.drawable.ic_skip_previous,
                    contentDescription = stringResource(R.string.cd_previous_track),
                    modifier = Modifier.size(18.dp),
                )
            }
            FilledIconButton(
                onClick = controller::togglePlayPause,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                    contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = controller::skipToNext,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(32.dp),
            ) {
                GameSpaceIcon(
                    R.drawable.ic_skip_next,
                    contentDescription = stringResource(R.string.cd_next_track),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun HorizontalRamAndBrightnessRow(
    showRam: Boolean,
    memory: MemorySnapshot,
    lastFreedBytes: Long?,
    onBoost: () -> Unit,
    showBrightness: Boolean,
    brightnessInteractor: BrightnessInteractor,
) {
    if (!showRam && !showBrightness) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showRam) {
            CompactRamCard(
                memory = memory,
                lastFreedBytes = lastFreedBytes,
                onBoost = onBoost,
                modifier = Modifier.weight(1f),
            )
        }
        if (showBrightness) {
            CompactBrightnessCard(
                interactor = brightnessInteractor,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CompactRamCard(
    memory: MemorySnapshot,
    lastFreedBytes: Long?,
    onBoost: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val freed = lastFreedBytes != null && lastFreedBytes > 0L

    OverlayCard(modifier = modifier.height(64.dp)) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_memory),
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (freed) {
                        "+${Formatter.formatShortFileSize(context, lastFreedBytes!!)}"
                    } else {
                        memory.formatGb()
                    },
                    style = tabularTextStyle(MaterialTheme.typography.labelSmallEmphasized),
                    color = if (freed) scheme.tertiary else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onBoost,
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.panel_boost),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        maxLines = 1,
                    )
                }
            }
            LinearWavyProgressIndicator(
                progress = { memory.usedFraction },
                modifier = Modifier.fillMaxWidth(),
                color = if (freed) scheme.tertiary else scheme.primary,
                trackColor = scheme.surfaceContainerHighest,
            )
        }
    }
}

@Composable
private fun CompactBrightnessCard(
    interactor: BrightnessInteractor,
    modifier: Modifier = Modifier,
) {
    val brightnessInfo by interactor.brightnessInfo.collectAsState()
    val isAuto by interactor.isAuto.collectAsState()
    var sliderPosition by remember { mutableFloatStateOf(0.5f) }
    var userIsAdjusting by remember { mutableStateOf(false) }

    val targetSliderPosition = remember(brightnessInfo) {
        brightnessInfo?.let { info ->
            val gamma = convertLinearToGammaFloat(
                info.brightness, info.brightnessMinimum, info.brightnessMaximum
            )
            ((gamma - GAMMA_SPACE_MIN) / (GAMMA_SPACE_MAX - GAMMA_SPACE_MIN)).coerceIn(0f, 1f)
        } ?: 0.5f
    }

    LaunchedEffect(targetSliderPosition) {
        if (!userIsAdjusting) sliderPosition = targetSliderPosition
    }

    LaunchedEffect(Unit) {
        snapshotFlow { sliderPosition }.distinctUntilChanged().collectLatest { value ->
            if (userIsAdjusting) {
                interactor.onUserInteracted()
                interactor.setBrightness(value)
                delay(80)
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    val tokens = LocalOverlayTokens.current
    val view = LocalView.current

    OverlayCard(modifier = modifier.height(64.dp)) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painter = painterResource(
                        when {
                            sliderPosition <= 0.2f -> R.drawable.ic_brightness_low
                            sliderPosition >= 0.8f -> R.drawable.ic_brightness_full
                            else -> R.drawable.ic_brightness_medium
                        }
                    ),
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "${(sliderPosition * 100).roundToInt()}%",
                    style = tabularTextStyle(MaterialTheme.typography.labelSmallEmphasized),
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconToggleButton(
                    checked = isAuto == true,
                    onCheckedChange = {
                        if (brightnessInfo != null) {
                            view.performHapticFeedback(
                                if (isAuto == true) HapticFeedbackConstants.TOGGLE_OFF
                                else HapticFeedbackConstants.TOGGLE_ON
                            )
                            interactor.toggleAutoMode()
                        }
                    },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                        containerColor = tokens.controlContainer,
                        contentColor = scheme.onSurfaceVariant,
                        checkedContainerColor = scheme.primary,
                        checkedContentColor = scheme.onPrimary,
                    ),
                    modifier = Modifier
                        .size(24.dp)
                        .semantics { stateDescription = if (isAuto == true) "Auto on" else "Auto off" },
                ) {
                    Icon(
                        painter = painterResource(
                            if (isAuto == true) R.drawable.ic_brightness_auto_on
                            else R.drawable.ic_brightness_auto_off
                        ),
                        contentDescription = stringResource(R.string.cd_auto_brightness),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Slider(
                value = sliderPosition,
                onValueChange = { newValue ->
                    if ((newValue * HAPTIC_SEGMENTS).roundToInt() != (sliderPosition * HAPTIC_SEGMENTS).roundToInt()) {
                        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
                    }
                    userIsAdjusting = true
                    sliderPosition = newValue
                    interactor.onUserInteracted()
                    interactor.setBrightness(newValue)
                },
                onValueChangeFinished = { userIsAdjusting = false },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth().height(20.dp),
            )
        }
    }
}

@Composable
fun CompactFpsGraph(
    interactor: FpsInteractor,
    modifier: Modifier = Modifier,
) {
    val fpsHistory by interactor.fpsHistory.collectAsState()
    val maxFps by interactor.maxFps.collectAsState()
    val scheme = MaterialTheme.colorScheme
    val clampedMaxFps = maxFps.takeIf { it > 0f } ?: 60f
    val minFps = fpsHistory.minOrNull() ?: 0f
    val avgFps = if (fpsHistory.isEmpty()) 0f else fpsHistory.average().toFloat()
    val maxFpsSeen = fpsHistory.maxOrNull() ?: 0f
    val currentFps = fpsHistory.lastOrNull()
    val stability = remember(fpsHistory) { FpsStability.percent(FpsStability.histogram(fpsHistory)) }
    val isIdle = currentFps != null && currentFps <= 0f
    val lineColor = when {
        avgFps <= 0f -> scheme.onSurfaceVariant
        avgFps >= clampedMaxFps * 0.9f -> scheme.primary
        avgFps >= clampedMaxFps * 0.5f -> scheme.tertiary
        else -> scheme.error
    }
    val points = remember(fpsHistory, clampedMaxFps) {
        fpsHistory.map { (it / clampedMaxFps).coerceIn(0f, 1f) }
    }

    OverlayCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isIdle) stringResource(R.string.fps_idle) else currentFps?.roundToInt()?.toString() ?: "—",
                    style = tabularTextStyle(MaterialTheme.typography.headlineSmallEmphasized),
                    color = if (isIdle) scheme.onSurfaceVariant else lineColor,
                )
                if (!isIdle) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.panel_fps),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = buildString {
                        stability?.let { append(it).append("% · ") }
                        append(stringResource(R.string.fps_stats, minFps.toInt(), avgFps.toInt(), maxFpsSeen.toInt()))
                    },
                    style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(32.dp)) {
                if (points.size < 2) return@Canvas
                val stepX = size.width / (points.size - 1)
                fun y(i: Int) = size.height - points[i] * size.height
                val line = Path().apply {
                    moveTo(0f, y(0))
                    for (i in 1 until points.size) {
                        val prevX = (i - 1) * stepX
                        val x = i * stepX
                        quadraticTo(prevX, y(i - 1), (prevX + x) / 2f, (y(i - 1) + y(i)) / 2f)
                    }
                    lineTo(size.width, y(points.size - 1))
                }
                val fill = Path().apply {
                    addPath(line)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.30f), Color.Transparent)))
                drawPath(line, lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
fun QuickStartAppStrip(apps: List<AppInfo>, onLaunched: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        color = LocalOverlayTokens.current.cardContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            apps.forEach { app ->
                key(app.packageName) {
                    val context = LocalContext.current
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                if (launchQuickStartApp(context, app.packageName)) onLaunched()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = rememberDrawablePainter(app.icon),
                            contentDescription = app.name,
                            modifier = Modifier.size(32.dp).clip(CircleShape),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Quick Start launch fallback order:
 * 1. LMOFreeform broadcast when installed
 * 2. Android native WINDOWING_MODE_FREEFORM ActivityOptions
 * 3. Standard startActivity fallback
 */
fun launchQuickStartApp(context: Context, packageName: String): Boolean {
    val pm = context.packageManager
    val launchIntent = pm.getLaunchIntentForPackage(packageName) ?: return false
    val activityName = launchIntent.component?.className

    if (activityName != null) {
        val lmoIntent = Intent("com.libremobileos.freeform.START_FREEFORM").apply {
            setPackage("com.libremobileos.freeform")
            putExtra("packageName", packageName)
            putExtra("activityName", activityName)
            putExtra("userId", UserHandle.myUserId())
        }
        val sentLmo = runCatching {
            if (pm.queryBroadcastReceivers(lmoIntent, 0).isNotEmpty()) {
                context.sendBroadcast(lmoIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (sentLmo) return true
    }

    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val freeformOk = runCatching {
        val opts = ActivityOptions.makeBasic().apply {
            launchWindowingMode = WindowConfiguration.WINDOWING_MODE_FREEFORM
        }
        context.startActivity(launchIntent, opts.toBundle())
        true
    }.getOrDefault(false)
    if (freeformOk) return true

    return runCatching {
        context.startActivity(launchIntent)
        true
    }.onFailure {
        Log.e(TAG, "Failed to launch quick-start app $packageName", it)
    }.getOrDefault(false)
}

@Composable
fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ExpressiveSwitch(
            checked = checked,
            onCheckedChange = null,
            interactionSource = interactionSource,
        )
    }
}

@Composable
fun rememberCurrentTime(): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val timeFormat = remember(configuration) { DateFormat.getTimeFormat(context) }
    var time by remember(timeFormat) { mutableStateOf(timeFormat.format(Date())) }
    LaunchedEffect(timeFormat) {
        while (true) {
            val now = Date()
            time = timeFormat.format(now)
            delay(60_000L - (now.time % 60_000L))
        }
    }
    return time
}

@Composable
fun rememberBatteryInfo(): BatteryInfo {
    val context = LocalContext.current
    var batteryInfo by remember { mutableStateOf(BatteryInfo()) }
    DisposableEffect(context) {
        fun Intent.toBatteryInfo(): BatteryInfo {
            val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            return BatteryInfo(
                level = if (level >= 0 && scale > 0) level * 100 / scale else -1,
                temperatureC = getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
                charging = getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
            )
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                intent?.let { batteryInfo = it.toBatteryInfo() }
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.let { batteryInfo = it.toBatteryInfo() }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return batteryInfo
}
