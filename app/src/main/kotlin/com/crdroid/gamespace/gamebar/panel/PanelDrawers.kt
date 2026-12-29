/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-FileCopyrightText: AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.gamebar.panel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.android.axion.compose.color.ColorPickerDialog
import com.android.axion.compose.color.ColorPickerPreset
import com.android.axion.compose.preferences.ExpressiveSwitch
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.gamebar.CrosshairController
import com.crdroid.gamespace.gamebar.LocalOverlayTokens
import com.crdroid.gamespace.gamebar.tiles.DragTileData
import com.crdroid.gamespace.gamebar.tiles.DragType
import com.crdroid.gamespace.gamebar.tiles.TileDragDropState
import com.crdroid.gamespace.gamebar.tiles.TileRepository
import com.crdroid.gamespace.gamebar.tiles.dragAndDropActiveGrid
import com.crdroid.gamespace.gamebar.tiles.dragAndDropAvailableTileSource
import com.crdroid.gamespace.gamebar.tiles.dragAndDropAvailableZone
import com.crdroid.gamespace.gamebar.tiles.dragAndDropTileSource
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.tabularTextStyle
import com.crdroid.gamespace.utils.PlatformCompat
import kotlin.math.roundToInt

// Reticle ink color presets for the crosshair overlay (not UI chrome colors)
private val CrosshairPresets = listOf(
    "Green" to Color(0xFF00FF00),
    "Red" to Color(0xFFFF1744),
    "Cyan" to Color(0xFF00E5FF),
    "Yellow" to Color(0xFFFFEA00),
    "White" to Color(0xFFFFFFFF),
    "Pink" to Color(0xFFFF4081),
)

@Composable
fun PanelAimDrawer(
    appSettings: AppSettings,
    tileRepository: TileRepository,
    isLocked: Boolean,
    onToggleLock: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = LocalOverlayTokens.current
    val motion = MaterialTheme.motionScheme
    val context = LocalContext.current

    var enabled by tileRepository.isCrosshairEnabled
    var style by remember { mutableIntStateOf(appSettings.crosshairStyle) }
    var color by remember { mutableIntStateOf(appSettings.crosshairColor) }
    var size by remember { mutableIntStateOf(appSettings.crosshairSize) }
    var opacity by remember { mutableFloatStateOf(appSettings.crosshairOpacity) }
    var offsetX by remember { mutableIntStateOf(appSettings.crosshairOffsetX) }
    var offsetY by remember { mutableIntStateOf(appSettings.crosshairOffsetY) }
    var highTouch by remember { mutableStateOf(appSettings.highTouchPollingRate) }
    var showColorPicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OverlayCard(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = scheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, tokens.borderColor),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(CrosshairController.styleRes(style)),
                            contentDescription = null,
                            tint = Color(color).copy(alpha = opacity),
                            modifier = Modifier.size((size * 0.55f).coerceIn(14f, 34f).dp),
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.crosshair),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.crosshair_value_dp, size),
                        style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                        color = scheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        appSettings.crosshairEnabled = it
                    },
                )
            }
        }

        OverlayCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CrosshairController.STYLES.withIndex().chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (idx, res) ->
                            val selected = idx == style
                            val corner by animateDpAsState(
                                targetValue = if (selected) 18.dp else 10.dp,
                                animationSpec = motion.fastSpatialSpec(),
                                label = "style_corner",
                            )
                            val bg by animateColorAsState(
                                targetValue = if (selected) scheme.primaryContainer else tokens.controlContainer,
                                animationSpec = motion.defaultEffectsSpec(),
                                label = "style_bg",
                            )
                            Surface(
                                onClick = {
                                    style = idx
                                    appSettings.crosshairStyle = idx
                                },
                                shape = RoundedCornerShape(corner),
                                color = bg,
                                contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                border = if (selected) BorderStroke(1.5.dp, scheme.primary) else null,
                                modifier = Modifier.weight(1f).height(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(res),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CrosshairPresets.forEach { (_, presetColor) ->
                        val argb = presetColor.toArgb()
                        val selected = argb == color
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) scheme.primary else tokens.borderColor,
                                    shape = CircleShape,
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(presetColor)
                                .clickable(role = Role.RadioButton) {
                                    color = argb
                                    appSettings.crosshairColor = argb
                                },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    FilledTonalIconButton(
                        onClick = { showColorPicker = true },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(32.dp),
                    ) {
                        GameSpaceIcon(
                            R.drawable.ic_palette,
                            contentDescription = stringResource(R.string.crosshair_custom_color),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                CompactAimSlider(
                    label = stringResource(R.string.crosshair_size),
                    valueText = stringResource(R.string.crosshair_value_dp, size),
                    value = size.toFloat(),
                    range = 16f..96f,
                ) {
                    size = it.roundToInt()
                    appSettings.crosshairSize = size
                }
                CompactAimSlider(
                    label = stringResource(R.string.crosshair_opacity),
                    valueText = stringResource(R.string.crosshair_value_percent, (opacity * 100).roundToInt()),
                    value = opacity,
                    range = 0.2f..1f,
                ) {
                    opacity = it
                    appSettings.crosshairOpacity = it
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        CompactAimSlider(
                            label = stringResource(R.string.crosshair_offset_x),
                            valueText = "$offsetX",
                            value = offsetX.toFloat(),
                            range = -150f..150f,
                        ) {
                            offsetX = it.roundToInt()
                            appSettings.crosshairOffsetX = offsetX
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        CompactAimSlider(
                            label = stringResource(R.string.crosshair_offset_y),
                            valueText = "$offsetY",
                            value = offsetY.toFloat(),
                            range = -150f..150f,
                        ) {
                            offsetY = it.roundToInt()
                            appSettings.crosshairOffsetY = offsetY
                        }
                    }
                }
                if (offsetX != 0 || offsetY != 0) {
                    FilledTonalButton(
                        onClick = {
                            offsetX = 0
                            offsetY = 0
                            appSettings.crosshairOffsetX = 0
                            appSettings.crosshairOffsetY = 0
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        GameSpaceIcon(R.drawable.ic_restart_alt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.crosshair_reset_position))
                    }
                }
            }
        }

        OverlayCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.focus_controls),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = scheme.primary,
                )
                if (PlatformCompat.isHighTouchPollingSupported(context)) {
                    SettingToggleRow(
                        title = stringResource(R.string.high_touch_polling_rate_title),
                        checked = highTouch,
                        onCheckedChange = {
                            highTouch = it
                            appSettings.highTouchPollingRate = it
                        },
                    )
                }
                SettingToggleRow(
                    title = stringResource(R.string.lock_gesture_title),
                    checked = isLocked,
                    onCheckedChange = { onToggleLock() },
                )
            }
        }
    }

    if (showColorPicker) {
        ColorPickerDialog(
            initialColor = Color(color),
            title = stringResource(R.string.crosshair_color),
            presets = CrosshairPresets.map { (name, c) -> ColorPickerPreset(name, c) },
            onDismiss = { showColorPicker = false },
            onColorSelected = { chosen ->
                val argb = chosen.toArgb()
                color = argb
                appSettings.crosshairColor = argb
                showColorPicker = false
            },
        )
    }
}

@Composable
private fun CompactAimSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = tabularTextStyle(MaterialTheme.typography.labelSmallEmphasized),
                color = scheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.height(24.dp),
        )
    }
}

@Composable
fun PanelSystemDrawer(
    tileRepository: TileRepository,
    appSettings: AppSettings,
    onOpenSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tiles = tileRepository.tiles

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tiles.isNotEmpty()) {
            OverlayCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.quick_controls),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = scheme.primary,
                    )
                    tiles.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { tile ->
                                CompactTilePill(tile, Modifier.weight(1f))
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        OverlayCard(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.heat_status_label, appSettings.heatWarningTemp),
                    style = tabularTextStyle(MaterialTheme.typography.labelMedium),
                    color = scheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    onClick = onOpenSettings,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    GameSpaceIcon(R.drawable.ic_settings, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.open_gamespace_settings))
                }
            }
        }
    }
}

@Composable
fun PanelEditDrawer(
    tileRepository: TileRepository,
    onClose: () -> Unit,
) {
    val allTiles = remember { tileRepository.allAvailableTiles }
    val dragDropState = remember { TileDragDropState(tileRepository.tiles, columns = 3) }
    val availableList = remember {
        val activeIds = tileRepository.tiles.map { it.id }.toSet()
        allTiles.filter { it.id !in activeIds }
            .map { DragTileData(it.id, it.label, it.icon) }
            .toMutableStateList()
    }
    var activeGridOffset by remember { mutableStateOf(Offset.Zero) }
    val scheme = MaterialTheme.colorScheme
    val tokens = LocalOverlayTokens.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OverlayCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingToggleRow(
                    title = stringResource(R.string.tile_boost_memory),
                    checked = tileRepository.isBoostMemoryVisible.value,
                    onCheckedChange = { tileRepository.setBoostMemoryEnabled(it) },
                )
                SettingToggleRow(
                    title = stringResource(R.string.fps_graph),
                    checked = tileRepository.isFpsGraphVisible.value,
                    onCheckedChange = { tileRepository.setFpsGraphEnabled(it) },
                )
                SettingToggleRow(
                    title = stringResource(R.string.game_profiles),
                    checked = tileRepository.isProfilesVisible.value,
                    onCheckedChange = { tileRepository.setProfilesEnabled(it) },
                )
                SettingToggleRow(
                    title = stringResource(R.string.brightness_slider),
                    checked = tileRepository.isBrightnessVisible.value,
                    onCheckedChange = { tileRepository.setBrightnessEnabled(it) },
                )
                SettingToggleRow(
                    title = stringResource(R.string.music_controls),
                    checked = tileRepository.isMusicControlsVisible.value,
                    onCheckedChange = { tileRepository.setMusicControlsEnabled(it) },
                )
            }
        }

        OverlayCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { activeGridOffset = it.positionInRoot() }
                    .dragAndDropActiveGrid(
                        contentOffset = { activeGridOffset },
                        dragDropState = dragDropState,
                    ) { ids ->
                        dragDropState.draggedTile?.let { dragged ->
                            if (dragDropState.dragType == DragType.Add) {
                                availableList.removeAll { it.id == dragged.id }
                            }
                        }
                        tileRepository.updateTileSelection(ids)
                    },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.selected_tiles),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = scheme.primary,
                )
                dragDropState.tiles.chunked(3).forEachIndexed { rowIdx, rowTiles ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowTiles.forEachIndexed { colIdx, tile ->
                            val index = rowIdx * 3 + colIdx
                            Surface(
                                onClick = {
                                    val removed = dragDropState.removeTile(tile.id)
                                    if (removed != null) {
                                        availableList.add(removed)
                                        tileRepository.updateTileSelection(dragDropState.tileIds())
                                    }
                                },
                                shape = MaterialTheme.shapes.medium,
                                color = scheme.primaryContainer,
                                contentColor = scheme.onPrimaryContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .onGloballyPositioned { coords ->
                                        val rel = coords.positionInRoot() - activeGridOffset
                                        dragDropState.updateItemPosition(
                                            tile.id,
                                            index,
                                            IntOffset(rel.x.toInt(), rel.y.toInt()),
                                            coords.size,
                                        )
                                    }
                                    .dragAndDropTileSource(tile, dragDropState, DragType.Move),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text(
                                        text = tile.label,
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        repeat(3 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        if (availableList.isNotEmpty()) {
            OverlayCard(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .dragAndDropAvailableZone(dragDropState) { removedId ->
                            val removed = dragDropState.removeTile(removedId)
                            if (removed != null && availableList.none { it.id == removed.id }) {
                                availableList.add(removed)
                                tileRepository.updateTileSelection(dragDropState.tileIds())
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.available_tiles),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = scheme.onSurfaceVariant,
                    )
                    availableList.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { tile ->
                                Surface(
                                    onClick = {
                                        availableList.removeAll { it.id == tile.id }
                                        dragDropState.addTile(tile)
                                        tileRepository.updateTileSelection(dragDropState.tileIds())
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    color = tokens.controlContainer,
                                    contentColor = scheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .dragAndDropAvailableTileSource(tile, dragDropState),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                        Text(
                                            text = tile.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onClose,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(android.R.string.ok))
        }
    }
}
