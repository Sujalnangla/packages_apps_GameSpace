/*
 * SPDX-FileCopyrightText: crDroid Android Project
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
import androidx.collection.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.android.settingslib.display.BrightnessUtils.GAMMA_SPACE_MAX
import com.android.settingslib.display.BrightnessUtils.GAMMA_SPACE_MIN
import com.android.settingslib.display.BrightnessUtils.convertLinearToGammaFloat
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.MemorySnapshot
import com.crdroid.gamespace.gamebar.LocalOverlayColors
import com.crdroid.gamespace.gamebar.MusicController
import com.crdroid.gamespace.gamebar.brightness.BrightnessInteractor
import com.crdroid.gamespace.gamebar.fps.FpsInteractor
import com.crdroid.gamespace.gamebar.fps.FpsStability
import com.crdroid.gamespace.gamebar.tiles.TileAction
import com.crdroid.gamespace.ui.theme.ConsolePalette
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.LocalGameAccent
import com.crdroid.gamespace.ui.theme.accentForGameMode
import com.crdroid.gamespace.ui.theme.tabularTextStyle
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
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val overlay = LocalOverlayColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(overlay.surfaceEffect1)
            .border(0.7.dp, ConsolePalette.EdgeSubtle, RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        content()
    }
}

@Composable
fun HeaderCircleButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val accent = LocalGameAccent.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (highlighted) accent.primary else LocalOverlayColors.current.surfaceEffect1)
            .border(0.6.dp, ConsolePalette.EdgeSubtle, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = contentDescription,
            tint = if (highlighted) Color(0xFF061018) else ConsolePalette.TextPrimary,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
fun CircularModeRow(
    selectedMode: GameMode,
    onModeSelected: (GameMode) -> Unit,
) {
    val view = LocalView.current
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        GameMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val modeAccent = accentForGameMode(mode.toSystemGameMode())
            val bg by animateColorAsState(
                if (selected) modeAccent.primary else LocalOverlayColors.current.surfaceEffect1,
                tween(160),
                label = "mode_circle_bg",
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .border(
                        0.7.dp,
                        if (selected) modeAccent.primary else ConsolePalette.EdgeSubtle,
                        CircleShape,
                    )
                    .clickable {
                        if (!selected) {
                            view.performHapticFeedback(HapticFeedbackConstants.TOGGLE_ON)
                            onModeSelected(mode)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(mode.icon),
                    contentDescription = stringResource(mode.label),
                    tint = if (selected) Color(0xFF061018) else ConsolePalette.TextSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
fun CircularToolBtn(
    @DrawableRes icon: Int,
    contentDescription: String,
    active: Boolean,
    tintOverride: Color? = null,
    onClick: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val bg by animateColorAsState(
        if (active) accent.primary else Color(0x28FFFFFF),
        tween(150),
        label = "tool_circle_bg",
    )
    val tint = tintOverride ?: if (active) Color(0xFF061018) else ConsolePalette.TextPrimary
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg)
            .border(0.6.dp, if (active) accent.primary else ConsolePalette.EdgeSubtle, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
fun CompactTilePill(tile: TileAction, modifier: Modifier = Modifier) {
    val isEnabled by tile.observeEnabled()
    val accent = LocalGameAccent.current
    val view = LocalView.current
    val bg by animateColorAsState(
        if (isEnabled) accent.primary else LocalOverlayColors.current.surfaceEffect1,
        tween(160),
        label = "tile_pill_bg",
    )
    val fg = if (isEnabled) Color(0xFF061018) else ConsolePalette.TextPrimary
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(0.7.dp, if (isEnabled) accent.primary else ConsolePalette.EdgeSubtle, CircleShape)
            .clickable {
                view.performHapticFeedback(
                    if (isEnabled) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.TOGGLE_ON
                )
                tile.toggle()
            }
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painterResource(if (isEnabled) tile.icon else tile.iconOff),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = tile.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isEnabled) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = fg,
            maxLines = 1,
            modifier = Modifier.basicMarquee(),
        )
    }
}

/**
 * Compact Music Player positioned on the upper side of the cockpit, wired to the real
 * [MusicController] so album art, track title, artist, and source app icon update live.
 */
@Composable
fun CompactMusicCard(controller: MusicController, modifier: Modifier = Modifier) {
    val hasMedia by controller.hasActiveMedia
    val title by controller.title
    val artist by controller.artist
    val albumArt by controller.albumArt
    val appIcon by controller.appIcon
    val isPlaying by controller.isPlaying
    val accent = LocalGameAccent.current
    val art = remember(albumArt) { albumArt?.asImageBitmap() }
    val badge = remember(appIcon) { appIcon?.toBitmap(36, 36)?.asImageBitmap() }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(Modifier.size(34.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.container),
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
                            painterResource(R.drawable.ic_music_note),
                            contentDescription = null,
                            tint = accent.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                if (hasMedia && badge != null) {
                    Image(
                        bitmap = badge,
                        contentDescription = null,
                        modifier = Modifier
                            .size(14.dp)
                            .align(Alignment.BottomEnd)
                            .offset(2.dp, 2.dp)
                            .clip(CircleShape)
                            .background(ConsolePalette.Canvas)
                            .padding(1.dp)
                            .clip(CircleShape),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (hasMedia && title.isNotBlank()) title else stringResource(R.string.music_nothing_playing),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ConsolePalette.TextPrimary,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
                Text(
                    text = if (hasMedia && artist.isNotBlank()) artist else stringResource(R.string.music_tap_to_play),
                    style = MaterialTheme.typography.labelSmall,
                    color = ConsolePalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = controller::skipToPrevious, modifier = Modifier.size(26.dp)) {
                GameSpaceIcon(
                    R.drawable.ic_skip_previous,
                    contentDescription = stringResource(R.string.cd_previous_track),
                    tint = ConsolePalette.TextPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.primary)
                    .clickable(onClick = controller::togglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                    contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                    tint = Color(0xFF061018),
                    modifier = Modifier.size(16.dp),
                )
            }
            IconButton(onClick = controller::skipToNext, modifier = Modifier.size(26.dp)) {
                GameSpaceIcon(
                    R.drawable.ic_skip_next,
                    contentDescription = stringResource(R.string.cd_next_track),
                    tint = ConsolePalette.TextPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Side-by-side horizontal compact row combining [RAM + Boost] and [Brightness + Auto].
 * Collapses cleanly to full width if either toggle is hidden in Edit mode.
 */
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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
    val accent = LocalGameAccent.current
    val context = LocalContext.current
    GlassCard(modifier = modifier.height(52.dp)) {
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
                    painterResource(R.drawable.ic_memory),
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = lastFreedBytes?.takeIf { it > 0L }?.let {
                        "+${Formatter.formatShortFileSize(context, it)}"
                    } ?: memory.formatGb(),
                    style = tabularTextStyle(MaterialTheme.typography.labelSmall).copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                    ),
                    color = if (lastFreedBytes != null && lastFreedBytes > 0L) ConsolePalette.Success else ConsolePalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = onBoost,
                    modifier = Modifier.height(20.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accent.primary,
                        contentColor = Color(0xFF061018),
                    ),
                ) {
                    Text(
                        stringResource(R.string.panel_boost),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color(0x38FFFFFF)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(memory.usedFraction)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(accent.primary, accent.primaryGlow))),
                )
            }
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

    val accent = LocalGameAccent.current
    val view = LocalView.current
    GlassCard(modifier = modifier.height(52.dp)) {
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
                    painterResource(
                        when {
                            sliderPosition <= 0.2f -> R.drawable.ic_brightness_low
                            sliderPosition >= 0.8f -> R.drawable.ic_brightness_full
                            else -> R.drawable.ic_brightness_medium
                        }
                    ),
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "${(sliderPosition * 100).roundToInt()}%",
                    style = tabularTextStyle(MaterialTheme.typography.labelSmall).copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                    ),
                    color = ConsolePalette.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (isAuto == true) accent.primary else Color(0x28FFFFFF))
                        .clickable {
                            if (brightnessInfo != null) {
                                view.performHapticFeedback(
                                    if (isAuto == true) HapticFeedbackConstants.TOGGLE_OFF
                                    else HapticFeedbackConstants.TOGGLE_ON
                                )
                                interactor.toggleAutoMode()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(
                            if (isAuto == true) R.drawable.ic_brightness_auto_on
                            else R.drawable.ic_brightness_auto_off
                        ),
                        contentDescription = null,
                        tint = if (isAuto == true) Color(0xFF061018) else ConsolePalette.TextSecondary,
                        modifier = Modifier.size(12.dp),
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
                modifier = Modifier.fillMaxWidth().height(16.dp),
                colors = SliderDefaults.colors(
                    thumbColor = accent.primary,
                    activeTrackColor = accent.primary,
                    inactiveTrackColor = Color(0x40FFFFFF),
                ),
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
    val accent = LocalGameAccent.current
    val clampedMaxFps = maxFps.takeIf { it > 0f } ?: 60f
    val minFps = fpsHistory.minOrNull() ?: 0f
    val avgFps = if (fpsHistory.isEmpty()) 0f else fpsHistory.average().toFloat()
    val maxFpsSeen = fpsHistory.maxOrNull() ?: 0f
    val currentFps = fpsHistory.lastOrNull()
    val stability = remember(fpsHistory) { FpsStability.percent(FpsStability.histogram(fpsHistory)) }
    val isIdle = currentFps != null && currentFps <= 0f
    val lineColor = when {
        avgFps <= 0f -> ConsolePalette.TextMuted
        avgFps >= clampedMaxFps * 0.9f -> accent.primary
        avgFps >= clampedMaxFps * 0.5f -> Color(0xFFFBBF24)
        else -> ConsolePalette.Alert
    }
    val points = remember(fpsHistory, clampedMaxFps) {
        fpsHistory.map { (it / clampedMaxFps).coerceIn(0f, 1f) }
    }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isIdle) stringResource(R.string.fps_idle) else currentFps?.roundToInt()?.toString() ?: "—",
                    style = tabularTextStyle(MaterialTheme.typography.titleMedium).copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                    color = if (isIdle) ConsolePalette.TextSecondary else lineColor,
                )
                if (!isIdle) {
                    Spacer(Modifier.width(3.dp))
                    Text("FPS", style = MaterialTheme.typography.labelSmall, color = ConsolePalette.TextSecondary, modifier = Modifier.padding(bottom = 2.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = buildString {
                        stability?.let { append(it).append("% · ") }
                        append(stringResource(R.string.fps_stats, minFps.toInt(), avgFps.toInt(), maxFpsSeen.toInt()))
                    },
                    style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                    color = ConsolePalette.TextSecondary,
                    maxLines = 1,
                )
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(28.dp)) {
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
                drawPath(fill, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.35f), Color.Transparent)))
                drawPath(line, lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
fun QuickStartAppStrip(apps: List<AppInfo>, onLaunched: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(LocalOverlayColors.current.surfaceEffect1)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        apps.forEach { app ->
            key(app.packageName) {
                val context = LocalContext.current
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (launchQuickStartApp(context, app.packageName)) onLaunched()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = rememberDrawablePainter(app.icon),
                        contentDescription = app.name,
                        modifier = Modifier.size(30.dp).clip(CircleShape),
                    )
                }
            }
        }
    }
}

/**
 * Quick Start fallback order (user decision 2A):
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = ConsolePalette.TextPrimary,
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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

private val drawablePainterCache = LruCache<Int, Painter>(100)

@Composable
fun rememberDrawablePainter(drawable: Drawable?): Painter {
    return remember(drawable?.hashCode()) {
        drawable?.let {
            val key = it.hashCode()
            drawablePainterCache.get(key) ?: run {
                val painter = BitmapPainter(it.toBitmap().asImageBitmap())
                drawablePainterCache.put(key, painter)
                painter
            }
        } ?: ColorPainter(Color.Gray)
    }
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
