/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.gamebar.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.gamebar.CrosshairController
import com.crdroid.gamespace.gamebar.LocalOverlayColors
import com.crdroid.gamespace.gamebar.tiles.DragTileData
import com.crdroid.gamespace.gamebar.tiles.DragType
import com.crdroid.gamespace.gamebar.tiles.TileDragDropState
import com.crdroid.gamespace.gamebar.tiles.TileRepository
import com.crdroid.gamespace.gamebar.tiles.dragAndDropActiveGrid
import com.crdroid.gamespace.gamebar.tiles.dragAndDropAvailableTileSource
import com.crdroid.gamespace.gamebar.tiles.dragAndDropAvailableZone
import com.crdroid.gamespace.gamebar.tiles.dragAndDropTileSource
import com.crdroid.gamespace.ui.theme.ConsolePalette
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.LocalGameAccent
import com.crdroid.gamespace.ui.theme.tabularTextStyle
import com.crdroid.gamespace.utils.PlatformCompat
import kotlin.math.roundToInt

private val CrosshairColors = listOf(
    0xFF00FF00, 0xFFFF1744, 0xFF00E5FF, 0xFFFFEA00, 0xFFFFFFFF, 0xFFFF4081,
).map { it.toInt() }

@Composable
fun PanelAimDrawer(
    appSettings: AppSettings,
    tileRepository: TileRepository,
    isLocked: Boolean,
    onToggleLock: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val context = LocalContext.current
    var enabled by tileRepository.isCrosshairEnabled
    var style by remember { mutableIntStateOf(appSettings.crosshairStyle) }
    var color by remember { mutableIntStateOf(appSettings.crosshairColor) }
    var size by remember { mutableIntStateOf(appSettings.crosshairSize) }
    var opacity by remember { mutableFloatStateOf(appSettings.crosshairOpacity) }
    var offsetX by remember { mutableIntStateOf(appSettings.crosshairOffsetX) }
    var offsetY by remember { mutableIntStateOf(appSettings.crosshairOffsetY) }
    var highTouch by remember { mutableStateOf(appSettings.highTouchPollingRate) }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x55060A12))
                        .border(0.8.dp, accent.edge, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(CrosshairController.styleRes(style)),
                        contentDescription = null,
                        tint = Color(color).copy(alpha = opacity),
                        modifier = Modifier.size((size * 0.55f).coerceIn(14f, 34f).dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.crosshair),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ConsolePalette.TextPrimary,
                    )
                    Text(
                        stringResource(R.string.crosshair_value_dp, size),
                        style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                        color = ConsolePalette.TextSecondary,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        appSettings.crosshairEnabled = it
                    },
                )
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CrosshairController.STYLES.withIndex().chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        row.forEach { (idx, res) ->
                            val selected = idx == style
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent.container else LocalOverlayColors.current.surfaceEffect2.copy(alpha = 0.25f))
                                    .border(0.8.dp, if (selected) accent.primary else ConsolePalette.EdgeSubtle, RoundedCornerShape(10.dp))
                                    .clickable {
                                        style = idx
                                        appSettings.crosshairStyle = idx
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(res),
                                    contentDescription = null,
                                    tint = if (selected) accent.primary else ConsolePalette.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CrosshairColors.forEach { value ->
                        val selected = value == color
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color.White else Color.Transparent)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(Color(value))
                                .clickable {
                                    color = value
                                    appSettings.crosshairColor = value
                                },
                        )
                    }
                }
                CompactAimSlider(
                    stringResource(R.string.crosshair_size),
                    stringResource(R.string.crosshair_value_dp, size),
                    size.toFloat(),
                    16f..96f,
                ) {
                    size = it.roundToInt()
                    appSettings.crosshairSize = size
                }
                CompactAimSlider(
                    stringResource(R.string.crosshair_opacity),
                    stringResource(R.string.crosshair_value_percent, (opacity * 100).roundToInt()),
                    opacity,
                    0.2f..1f,
                ) {
                    opacity = it
                    appSettings.crosshairOpacity = it
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        CompactAimSlider(stringResource(R.string.crosshair_offset_x), "$offsetX", offsetX.toFloat(), -150f..150f) {
                            offsetX = it.roundToInt()
                            appSettings.crosshairOffsetX = offsetX
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        CompactAimSlider(stringResource(R.string.crosshair_offset_y), "$offsetY", offsetY.toFloat(), -150f..150f) {
                            offsetY = it.roundToInt()
                            appSettings.crosshairOffsetY = offsetY
                        }
                    }
                }
                if (offsetX != 0 || offsetY != 0) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(CircleShape)
                            .background(accent.container)
                            .clickable {
                                offsetX = 0
                                offsetY = 0
                                appSettings.crosshairOffsetX = 0
                                appSettings.crosshairOffsetY = 0
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        GameSpaceIcon(R.drawable.ic_restart_alt, null, tint = accent.primary, modifier = Modifier.size(13.dp))
                        Text(stringResource(R.string.crosshair_reset_position), style = MaterialTheme.typography.labelSmall, color = accent.primary)
                    }
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.focus_controls),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent.primary,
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
}

@Composable
private fun CompactAimSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val accent = LocalGameAccent.current
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = ConsolePalette.TextSecondary, modifier = Modifier.weight(1f))
            Text(valueText, style = tabularTextStyle(MaterialTheme.typography.labelSmall), color = accent.primary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.height(20.dp),
            colors = SliderDefaults.colors(
                thumbColor = accent.primary,
                activeTrackColor = accent.primary,
                inactiveTrackColor = Color(0x40FFFFFF),
            ),
        )
    }
}

@Composable
fun PanelSystemDrawer(
    tileRepository: TileRepository,
    appSettings: AppSettings,
    onOpenSettings: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val tiles = tileRepository.tiles
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        if (tiles.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.quick_controls),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent.primary,
                    )
                    tiles.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            row.forEach { tile ->
                                CompactTilePill(tile, Modifier.weight(1f))
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.heat_status_label, appSettings.heatWarningTemp),
                    style = tabularTextStyle(MaterialTheme.typography.labelSmall),
                    color = ConsolePalette.TextSecondary,
                )
                FilledTonalButton(
                    onClick = onOpenSettings,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accent.container,
                        contentColor = accent.primary,
                    ),
                ) {
                    GameSpaceIcon(R.drawable.ic_settings, null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.open_gamespace_settings), style = MaterialTheme.typography.labelSmall)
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
    val dragDropState = remember { TileDragDropState(tileRepository.tiles, columns = 2) }
    val availableList = remember {
        val activeIds = tileRepository.tiles.map { it.id }.toSet()
        allTiles.filter { it.id !in activeIds }
            .map { DragTileData(it.id, it.label, it.icon) }
            .toMutableStateList()
    }
    var activeGridOffset by remember { mutableStateOf(Offset.Zero) }
    val accent = LocalGameAccent.current

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        // Preserves all 5 existing TileEditPanel visibility toggles
        GlassCard(Modifier.fillMaxWidth()) {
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

        GlassCard(Modifier.fillMaxWidth()) {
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
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    stringResource(R.string.selected_tiles),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent.primary,
                )
                dragDropState.tiles.chunked(3).forEachIndexed { rowIdx, rowTiles ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        rowTiles.forEachIndexed { colIdx, tile ->
                            val index = rowIdx * 3 + colIdx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .onGloballyPositioned { coords ->
                                        val rel = coords.positionInRoot() - activeGridOffset
                                        dragDropState.updateItemPosition(
                                            tile.id,
                                            index,
                                            IntOffset(rel.x.toInt(), rel.y.toInt()),
                                            coords.size,
                                        )
                                    }
                                    .dragAndDropTileSource(tile, dragDropState, DragType.Move)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.container)
                                    .clickable {
                                        val removed = dragDropState.removeTile(tile.id)
                                        if (removed != null) {
                                            availableList.add(removed)
                                            tileRepository.updateTileSelection(dragDropState.tileIds())
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    tile.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent.primary,
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(3 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        if (availableList.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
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
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        stringResource(R.string.available_tiles),
                        style = MaterialTheme.typography.labelSmall,
                        color = ConsolePalette.TextSecondary,
                    )
                    availableList.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            row.forEach { tile ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .dragAndDropAvailableTileSource(tile, dragDropState)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x28FFFFFF))
                                        .clickable {
                                            availableList.removeAll { it.id == tile.id }
                                            dragDropState.addTile(tile)
                                            tileRepository.updateTileSelection(dragDropState.tileIds())
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(tile.label, style = MaterialTheme.typography.labelSmall, color = ConsolePalette.TextPrimary, maxLines = 1)
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        FilledTonalButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().height(34.dp),
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = accent.primary,
                contentColor = Color(0xFF061018),
            ),
        ) {
            Text(stringResource(android.R.string.ok), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}
