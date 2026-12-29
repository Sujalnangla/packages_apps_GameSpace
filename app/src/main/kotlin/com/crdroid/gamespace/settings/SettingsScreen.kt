/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.settings

import android.app.GameManager
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.rememberMemoryInfo
import com.crdroid.gamespace.gamebar.panel.CircularModeRow
import com.crdroid.gamespace.gamebar.panel.fromSystemGameMode
import com.crdroid.gamespace.gamebar.panel.rememberBatteryInfo
import com.crdroid.gamespace.gamebar.panel.toSystemGameMode
import com.crdroid.gamespace.ui.preferences.AppIcon
import com.crdroid.gamespace.ui.preferences.ClickablePreference
import com.crdroid.gamespace.ui.preferences.DialogOptionRow
import com.crdroid.gamespace.ui.preferences.ListPreference
import com.crdroid.gamespace.ui.preferences.PreferenceGroup
import com.crdroid.gamespace.ui.preferences.SliderPreference
import com.crdroid.gamespace.ui.preferences.SwitchPreference
import com.crdroid.gamespace.ui.theme.ConsolePalette
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTextButton
import com.crdroid.gamespace.ui.theme.LocalGameAccent
import com.crdroid.gamespace.ui.theme.accentForGameMode
import com.crdroid.gamespace.ui.theme.tabularTextStyle
import com.crdroid.gamespace.ui.viewmodel.AppEntry
import com.crdroid.gamespace.ui.viewmodel.RegisteredGame
import com.crdroid.gamespace.ui.viewmodel.SettingsViewModel
import com.crdroid.gamespace.utils.GameModeUtils.Companion.describeGameMode
import kotlin.math.roundToInt

private enum class LauncherTab(val labelRes: Int, val iconRes: Int) {
    Library(R.string.nav_library, R.drawable.ic_sports_esports),
    Tuning(R.string.nav_tuning, R.drawable.ic_speed),
    Overlay(R.string.nav_overlay, R.drawable.ic_dashboard),
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onAddGame: () -> Unit,
    onConfigureGame: (String) -> Unit,
    onFocusedModeChange: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val config = LocalConfiguration.current
    val isWideLandscape = config.screenWidthDp >= 560 && config.screenWidthDp > config.screenHeightDp
    val games by viewModel.games.collectAsState()
    var activeTab by rememberSaveable { mutableStateOf(LauncherTab.Library) }
    var focusedPackage by rememberSaveable { mutableStateOf<String?>(null) }

    val focusedGame = remember(games, focusedPackage) {
        val list = games ?: return@remember null
        list.firstOrNull { it.packageName == focusedPackage } ?: list.firstOrNull()
    }
    focusedGame?.let { onFocusedModeChange(it.mode) }

    val accent = LocalGameAccent.current
    val backdropColor by animateColorAsState(
        focusedGame?.color?.let(::Color) ?: accent.primary,
        tween(320),
        label = "launcher_backdrop",
    )
    val battery = rememberBatteryInfo()
    val memory = rememberMemoryInfo(2500L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to backdropColor.copy(alpha = if (activeTab == LauncherTab.Library) 0.24f else 0.10f),
                    0.55f to ConsolePalette.Canvas,
                    1f to ConsolePalette.Canvas,
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(Modifier.fillMaxSize()) {
            // Top HUD bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (isWideLandscape) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.container)
                        .border(0.8.dp, accent.edge, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    GameSpaceIcon(
                        R.drawable.ic_arrow_back,
                        contentDescription = stringResource(R.string.generic_back),
                        tint = accent.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title).uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                    ),
                    color = ConsolePalette.TextPrimary,
                    maxLines = 1,
                )
                if (isWideLandscape) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ConsolePalette.Surface.copy(alpha = 0.72f))
                            .border(0.7.dp, ConsolePalette.EdgeSubtle, CircleShape)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LauncherTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) accent.primary else Color.Transparent)
                                    .clickable { activeTab = tab }
                                    .padding(horizontal = 13.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (selected) Color(0xFF061018) else ConsolePalette.TextSecondary,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (battery.level >= 0) {
                    HudStatChip("${battery.level}%")
                }
                if (battery.temperatureC > 0f) {
                    HudStatChip("${battery.temperatureC.roundToInt()}°C")
                }
                if (isWideLandscape) {
                    HudStatChip(memory.formatGb())
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(120))) },
                    label = "launcher_content",
                ) { tab ->
                    when (tab) {
                        LauncherTab.Library -> LibraryHubTab(
                            games = games,
                            focusedGame = focusedGame,
                            isWideLandscape = isWideLandscape,
                            onFocusGame = { focusedPackage = it.packageName },
                            onAddGame = onAddGame,
                            onConfigureGame = onConfigureGame,
                            onLaunchGame = viewModel::launchGame,
                            onModeChange = { pkg, mode ->
                                viewModel.setPreferredMode(pkg, mode)
                                onFocusedModeChange(mode)
                            },
                        )
                        LauncherTab.Tuning -> TwoColumnSettings(
                            isWide = isWideLandscape,
                            first = { OptimizationSettings(viewModel) },
                            second = {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    InGameSettings(viewModel, prefs)
                                    CallSettings(prefs)
                                }
                            },
                        )
                        LauncherTab.Overlay -> TwoColumnSettings(
                            isWide = isWideLandscape,
                            first = { OverlaySettings(viewModel, prefs) },
                            second = {
                                val autoDetect by viewModel.autoGameDetect.collectAsState()
                                PreferenceGroup(title = stringResource(R.string.game_list_title)) {
                                    item {
                                        SwitchPreference(
                                            title = stringResource(R.string.auto_game_detect_title),
                                            summary = stringResource(R.string.auto_game_detect_summary),
                                            icon = R.drawable.ic_auto_awesome,
                                            checked = autoDetect,
                                            onCheckedChange = viewModel::setAutoGameDetect,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }

            if (!isWideLandscape) {
                NavigationBar(containerColor = ConsolePalette.Surface) {
                    LauncherTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == activeTab,
                            onClick = { activeTab = tab },
                            icon = { GameSpaceIcon(tab.iconRes, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = accent.primary,
                                selectedTextColor = accent.primary,
                                indicatorColor = accent.container,
                                unselectedIconColor = ConsolePalette.TextSecondary,
                                unselectedTextColor = ConsolePalette.TextSecondary,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudStatChip(text: String) {
    Text(
        text = text,
        style = tabularTextStyle(MaterialTheme.typography.labelSmall),
        color = ConsolePalette.TextSecondary,
        modifier = Modifier
            .clip(CircleShape)
            .background(ConsolePalette.Surface.copy(alpha = 0.72f))
            .border(0.6.dp, ConsolePalette.EdgeSubtle, CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        maxLines = 1,
    )
}

@Composable
private fun LibraryHubTab(
    games: List<RegisteredGame>?,
    focusedGame: RegisteredGame?,
    isWideLandscape: Boolean,
    onFocusGame: (RegisteredGame) -> Unit,
    onAddGame: () -> Unit,
    onConfigureGame: (String) -> Unit,
    onLaunchGame: (String) -> Unit,
    onModeChange: (String, Int) -> Unit,
) {
    val accent = LocalGameAccent.current
    val context = LocalContext.current

    if (games != null && games.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ConsolePalette.SurfaceElevated)
                        .border(0.8.dp, ConsolePalette.Edge, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    GameSpaceIcon(R.drawable.ic_sports_esports, null, tint = accent.primary, modifier = Modifier.size(32.dp))
                }
                Text(
                    stringResource(R.string.empty_library_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ConsolePalette.TextPrimary,
                )
                Text(
                    stringResource(R.string.empty_library_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = ConsolePalette.TextSecondary,
                )
                Button(
                    onClick = onAddGame,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color(0xFF061018)),
                ) {
                    GameSpaceIcon(R.drawable.ic_add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.add_game), fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = if (isWideLandscape) 6.dp else 10.dp),
        verticalArrangement = if (isWideLandscape) Arrangement.SpaceBetween else Arrangement.spacedBy(14.dp),
    ) {
        if (isWideLandscape) Spacer(Modifier.height(2.dp))

        GameCarousel(
            games = games,
            focusedPackage = focusedGame?.packageName,
            isLandscape = isWideLandscape,
            onFocusGame = onFocusGame,
            onAddGame = onAddGame,
            onConfigureGame = onConfigureGame,
            onLaunchGame = onLaunchGame,
        )

        if (focusedGame != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isWideLandscape) 8.dp else 0.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(ConsolePalette.Surface.copy(alpha = 0.85f))
                    .border(0.8.dp, ConsolePalette.Edge, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (isWideLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                focusedGame.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ConsolePalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                context.describeGameMode(focusedGame.mode),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent.primary,
                            )
                        }
                        CircularModeRow(fromSystemGameMode(focusedGame.mode)) { mode ->
                            onModeChange(focusedGame.packageName, mode.toSystemGameMode())
                        }
                        FilledTonalButton(
                            onClick = { onConfigureGame(focusedGame.packageName) },
                            shape = CircleShape,
                        ) {
                            GameSpaceIcon(R.drawable.ic_settings, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(stringResource(R.string.configure_game))
                        }
                        if (focusedGame.launchable) {
                            Button(
                                onClick = { onLaunchGame(focusedGame.packageName) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color(0xFF061018)),
                            ) {
                                GameSpaceIcon(R.drawable.ic_play_arrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.play_game).uppercase(), fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    focusedGame.label,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = ConsolePalette.TextPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    context.describeGameMode(focusedGame.mode),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent.primary,
                                )
                            }
                            CircularModeRow(fromSystemGameMode(focusedGame.mode)) { mode ->
                                onModeChange(focusedGame.packageName, mode.toSystemGameMode())
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { onConfigureGame(focusedGame.packageName) },
                                modifier = Modifier.weight(1f),
                                shape = CircleShape,
                            ) {
                                GameSpaceIcon(R.drawable.ic_settings, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.configure_game))
                            }
                            if (focusedGame.launchable) {
                                Button(
                                    onClick = { onLaunchGame(focusedGame.packageName) },
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color(0xFF061018)),
                                ) {
                                    GameSpaceIcon(R.drawable.ic_play_arrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.play_game).uppercase(), fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isWideLandscape && games != null && games.size > 2) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                games.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { game ->
                            val ma = accentForGameMode(game.mode)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ConsolePalette.Surface)
                                    .border(0.7.dp, if (game.packageName == focusedGame?.packageName) ma.edge else ConsolePalette.EdgeSubtle, RoundedCornerShape(16.dp))
                                    .clickable { onFocusGame(game) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Image(game.icon, contentDescription = null, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)))
                                Column(Modifier.weight(1f)) {
                                    Text(game.label, style = MaterialTheme.typography.labelMedium, color = ConsolePalette.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(context.describeGameMode(game.mode), style = MaterialTheme.typography.labelSmall, color = ma.primary)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TwoColumnSettings(
    isWide: Boolean,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.weight(1f)) { first() }
            Box(Modifier.weight(1f)) { second() }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            first()
            second()
        }
    }
}

@Composable
private fun OptimizationSettings(viewModel: SettingsViewModel) {
    val memory by viewModel.memoryManagement.collectAsState()
    val cache by viewModel.cacheManagement.collectAsState()

    PreferenceGroup(title = stringResource(R.string.game_optimization_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.game_memory_management_title),
                summary = stringResource(R.string.game_memory_management_summary),
                icon = R.drawable.ic_memory,
                checked = memory,
                onCheckedChange = viewModel::setMemoryManagement,
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.game_cache_management_title),
                summary = stringResource(R.string.game_cache_management_summary_low_storage),
                icon = R.drawable.ic_cleaning_services,
                checked = cache,
                onCheckedChange = viewModel::setCacheManagement,
            )
        }
    }
}

@Composable
private fun InGameSettings(viewModel: SettingsViewModel, prefs: SharedPreferences) {
    val noAutoBrightness by prefs.booleanState(AppSettings.KEY_AUTO_BRIGHTNESS_DISABLE, true)
    val stayAwake by prefs.booleanState(AppSettings.KEY_STAY_AWAKE, false)
    val refreshRate by prefs.stringState(AppSettings.KEY_REFRESH_RATE_LOCK, "0")
    val noPulseHaptics by prefs.booleanState(AppSettings.KEY_PULSE_BASS_DISABLE, true)
    val noDoubleTapSleep by prefs.booleanState(AppSettings.KEY_DOUBLE_TAP_SLEEP_DISABLE, true)
    val sessionSummary by prefs.booleanState(AppSettings.KEY_SESSION_SUMMARY, true)
    val highTouchPolling by prefs.booleanState(AppSettings.KEY_HIGH_TOUCH_POLLING_RATE, false)
    val fastCharge by prefs.booleanState(AppSettings.KEY_FAST_CHARGE_ENABLED, false)
    val noAutoOutdoor by prefs.booleanState(AppSettings.KEY_AUTO_OUTDOOR_MODE_DISABLE, true)
    var showFastChargeWarning by rememberSaveable { mutableStateOf(false) }
    val heatWarning by prefs.booleanState(AppSettings.KEY_HEAT_WARNING, true)
    val heatTemp by prefs.observe(AppSettings.KEY_HEAT_WARNING_TEMP) {
        getInt(AppSettings.KEY_HEAT_WARNING_TEMP, AppSettings.DEFAULT_HEAT_WARNING_TEMP)
    }
    val heatBatteryMode by prefs.booleanState(AppSettings.KEY_HEAT_BATTERY_MODE, false)
    val context = LocalContext.current
    val bypassCharge by viewModel.bypassCharge.collectAsState()
    val noLock = stringResource(R.string.refresh_rate_lock_none)
    val rateOptions = listOf("0" to noLock) + viewModel.refreshRates.map {
        it.toString() to stringResource(R.string.refresh_rate_lock_entry, it)
    }

    PreferenceGroup(title = stringResource(R.string.in_game_preferences_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.auto_brightness_disabled_title),
                summary = stringResource(R.string.auto_brightness_disabled_summary),
                icon = R.drawable.ic_brightness_auto,
                checked = noAutoBrightness,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_AUTO_BRIGHTNESS_DISABLE, it) } },
            )
        }
        if (viewModel.outdoorModeSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.auto_outdoor_mode_disabled_title),
                    summary = stringResource(R.string.auto_outdoor_mode_disabled_summary),
                    icon = R.drawable.ic_wb_sunny,
                    checked = noAutoOutdoor,
                    onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_AUTO_OUTDOOR_MODE_DISABLE, it) } },
                )
            }
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.stay_awake_title),
                summary = stringResource(R.string.stay_awake_summary),
                icon = R.drawable.ic_coffee,
                checked = stayAwake,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_STAY_AWAKE, it) } },
            )
        }
        if (viewModel.refreshRates.size > 1) {
            item {
                ListPreference(
                    title = stringResource(R.string.refresh_rate_lock_title),
                    icon = R.drawable.ic_60fps_select,
                    options = rateOptions,
                    value = refreshRate.takeIf { v -> rateOptions.any { it.first == v } } ?: "0",
                    onValueChange = { prefs.edit { putString(AppSettings.KEY_REFRESH_RATE_LOCK, it) } },
                )
            }
        }
        if (viewModel.bypassChargeSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.bypass_charge_enabled_title),
                    summary = stringResource(R.string.bypass_charge_enabled_summary),
                    icon = R.drawable.ic_battery_charging_full,
                    checked = bypassCharge,
                    onCheckedChange = viewModel::setBypassCharge,
                )
            }
        }
        if (viewModel.fastChargeSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.fast_charge_enabled_title),
                    summary = stringResource(R.string.fast_charge_enabled_summary),
                    icon = R.drawable.ic_bolt,
                    checked = fastCharge,
                    onCheckedChange = {
                        if (it) showFastChargeWarning = true
                        else prefs.edit { putBoolean(AppSettings.KEY_FAST_CHARGE_ENABLED, false) }
                    },
                )
            }
        }
        if (viewModel.pulseBassHapticsSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.pulse_bass_haptics_disabled_title),
                    summary = stringResource(R.string.pulse_bass_haptics_disabled_summary),
                    icon = R.drawable.ic_vibration,
                    checked = noPulseHaptics,
                    onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_PULSE_BASS_DISABLE, it) } },
                )
            }
        }
        if (viewModel.doubleTapSleepSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.double_tap_sleep_disabled_title),
                    summary = stringResource(R.string.double_tap_sleep_disabled_summary),
                    icon = R.drawable.ic_do_not_touch,
                    checked = noDoubleTapSleep,
                    onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_DOUBLE_TAP_SLEEP_DISABLE, it) } },
                )
            }
        }
        if (viewModel.highTouchPollingSupported) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.high_touch_polling_rate_title),
                    summary = stringResource(R.string.high_touch_polling_rate_summary),
                    icon = R.drawable.ic_touch_app,
                    checked = highTouchPolling,
                    onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_HIGH_TOUCH_POLLING_RATE, it) } },
                )
            }
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.session_summary_setting_title),
                summary = stringResource(R.string.session_summary_setting_summary),
                icon = R.drawable.ic_insights,
                checked = sessionSummary,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_SESSION_SUMMARY, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.heat_warning_title),
                summary = stringResource(R.string.heat_warning_summary),
                icon = R.drawable.ic_device_thermostat,
                checked = heatWarning,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_HEAT_WARNING, it) } },
            )
        }
        item {
            SliderPreference(
                title = stringResource(R.string.heat_warning_temp_title),
                icon = R.drawable.ic_thermostat,
                value = heatTemp,
                range = 40..55,
                format = { context.getString(R.string.heat_warning_temp_entry, it) },
                onValueChange = { prefs.edit { putInt(AppSettings.KEY_HEAT_WARNING_TEMP, it) } },
                enabled = heatWarning,
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.heat_battery_mode_title),
                summary = stringResource(R.string.heat_battery_mode_summary),
                icon = R.drawable.ic_energy_savings_leaf,
                checked = heatBatteryMode,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_HEAT_BATTERY_MODE, it) } },
                enabled = heatWarning,
            )
        }
    }
    if (showFastChargeWarning) {
        FastChargeWarningDialog(
            onDismiss = { showFastChargeWarning = false },
            onConfirm = {
                showFastChargeWarning = false
                prefs.edit { putBoolean(AppSettings.KEY_FAST_CHARGE_ENABLED, true) }
            },
        )
    }
}

@Composable
private fun CallSettings(prefs: SharedPreferences) {
    val danmaku by prefs.booleanState(AppSettings.KEY_DANMAKU_NOTIFICATION_MODE, true)
    val autoDnd by prefs.booleanState(AppSettings.KEY_AUTO_DND, false)
    val ringerMode by prefs.stringState(AppSettings.KEY_RINGER_MODE, "3")
    val callOverlay by prefs.booleanState(AppSettings.KEY_CALL_OVERLAY_ENABLED, true)
    val callsMode by prefs.stringState(AppSettings.KEY_CALLS_MODE, "0")
    val callsDelay by prefs.observe(AppSettings.KEY_CALLS_DELAY) { getInt(AppSettings.KEY_CALLS_DELAY, 0) }
    val context = LocalContext.current

    PreferenceGroup(title = stringResource(R.string.calls_notifications_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.danmaku_notification_mode_title),
                summary = stringResource(R.string.danmaku_notification_mode_summary),
                icon = R.drawable.ic_chat,
                checked = danmaku,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_DANMAKU_NOTIFICATION_MODE, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.auto_dnd_title),
                summary = stringResource(R.string.auto_dnd_summary),
                icon = R.drawable.ic_do_not_disturb_on,
                checked = autoDnd,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_AUTO_DND, it) } },
            )
        }
        item {
            ListPreference(
                title = stringResource(R.string.ringer_mode_title),
                icon = R.drawable.ic_ring_volume,
                options = options(R.array.ringer_mode_entries, R.array.ringer_mode_values),
                value = ringerMode,
                onValueChange = { prefs.edit { putString(AppSettings.KEY_RINGER_MODE, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.call_overlay_enabled_title),
                summary = stringResource(R.string.call_overlay_enabled_summary),
                icon = R.drawable.ic_call,
                checked = callOverlay,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_CALL_OVERLAY_ENABLED, it) } },
            )
        }
        item {
            ListPreference(
                title = stringResource(R.string.in_game_calls_title),
                icon = R.drawable.ic_phone_callback,
                options = options(R.array.in_game_calls_entries, R.array.in_game_calls_values),
                value = callsMode,
                onValueChange = { prefs.edit { putString(AppSettings.KEY_CALLS_MODE, it) } },
            )
        }
        item {
            SliderPreference(
                title = stringResource(R.string.in_game_calls_delay_title),
                icon = R.drawable.ic_timer,
                value = callsDelay,
                range = 0..10,
                format = {
                    if (it == 0) context.getString(R.string.in_game_calls_delay_immediately)
                    else context.getString(R.string.in_game_calls_delay_entry, it)
                },
                onValueChange = { prefs.edit { putInt(AppSettings.KEY_CALLS_DELAY, it) } },
                enabled = callsMode != "0",
            )
        }
    }
}

@Composable
private fun OverlaySettings(viewModel: SettingsViewModel, prefs: SharedPreferences) {
    val directOpen by prefs.booleanState(AppSettings.KEY_DIRECT_PANEL_OPEN, true)
    val noThreeFinger by prefs.booleanState(AppSettings.KEY_3SCREENSHOT_DISABLE, false)
    val lockGesture by prefs.booleanState(AppSettings.KEY_LOCK_GESTURE, false)
    val idleAlpha by prefs.observe(AppSettings.KEY_ICON_IDLE_ALPHA) {
        getInt(AppSettings.KEY_ICON_IDLE_ALPHA, 25)
    }
    val overlayStyle by prefs.stringState(AppSettings.KEY_OVERLAY_STYLE, "0")
    var showQuickStart by rememberSaveable { mutableStateOf(false) }

    PreferenceGroup(title = stringResource(R.string.gestures_overlay_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.direct_panel_open_title),
                summary = stringResource(R.string.direct_panel_open_summary),
                icon = R.drawable.ic_dashboard,
                checked = directOpen,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_DIRECT_PANEL_OPEN, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.three_screenshot_disabled_title),
                summary = stringResource(R.string.three_screenshot_disabled_summary),
                icon = R.drawable.ic_swipe,
                checked = noThreeFinger,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_3SCREENSHOT_DISABLE, it) } },
            )
        }
        item {
            SwitchPreference(
                title = stringResource(R.string.lock_gesture_title),
                summary = stringResource(R.string.lock_gesture_summary),
                icon = R.drawable.ic_gesture,
                checked = lockGesture,
                onCheckedChange = { prefs.edit { putBoolean(AppSettings.KEY_LOCK_GESTURE, it) } },
            )
        }
        item {
            SliderPreference(
                title = stringResource(R.string.icon_idle_opacity_title),
                icon = R.drawable.ic_opacity,
                value = idleAlpha,
                range = 5..100,
                step = 5,
                format = { "$it%" },
                onValueChange = { prefs.edit { putInt(AppSettings.KEY_ICON_IDLE_ALPHA, it) } },
            )
        }
        item {
            ListPreference(
                title = stringResource(R.string.overlay_style_title),
                icon = R.drawable.ic_palette,
                options = options(R.array.overlay_style_entries, R.array.overlay_style_values),
                value = overlayStyle,
                onValueChange = { prefs.edit { putString(AppSettings.KEY_OVERLAY_STYLE, it) } },
            )
        }
        item {
            ClickablePreference(
                title = stringResource(R.string.quick_start_apps_title),
                summary = stringResource(R.string.quick_start_apps_summary),
                icon = R.drawable.ic_apps,
                onClick = {
                    viewModel.loadLauncherApps()
                    showQuickStart = true
                },
            )
        }
    }

    if (showQuickStart) {
        val apps by viewModel.launcherApps.collectAsState()
        val saved by prefs.stringState(AppSettings.KEY_QUICK_START_APPS, "")
        QuickStartDialog(
            apps = apps,
            selected = saved.split(',').filter { it.isNotBlank() }.toSet(),
            onDismiss = { showQuickStart = false },
            onConfirm = {
                showQuickStart = false
                prefs.edit { putString(AppSettings.KEY_QUICK_START_APPS, it.joinToString(",")) }
            },
        )
    }
}

@Composable
private fun FastChargeWarningDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { GameSpaceIcon(R.drawable.ic_battery_alert, contentDescription = null) },
        title = { Text(stringResource(R.string.fast_charge_enabled_warning_title)) },
        text = { Text(stringResource(R.string.fast_charge_enabled_warning_message)) },
        confirmButton = {
            GameSpaceTextButton(onClick = onConfirm) {
                Text(stringResource(R.string.fast_charge_enabled_warning_confirm))
            }
        },
        dismissButton = {
            GameSpaceTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun QuickStartDialog(
    apps: List<AppEntry>?,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var checked by remember(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { GameSpaceIcon(R.drawable.ic_apps, contentDescription = null) },
        title = { Text(stringResource(R.string.quick_start_apps_title)) },
        text = {
            if (apps == null) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        val isChecked = app.packageName in checked
                        DialogOptionRow(
                            label = app.label,
                            leading = { AppIcon(app.icon, size = 32.dp) },
                            modifier = Modifier.toggleable(value = isChecked, role = Role.Checkbox) {
                                checked = if (it) checked + app.packageName else checked - app.packageName
                            },
                        ) {
                            Checkbox(checked = isChecked, onCheckedChange = null)
                        }
                    }
                }
            }
        },
        confirmButton = {
            GameSpaceTextButton(enabled = apps != null, onClick = { onConfirm(checked) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            GameSpaceTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun options(labels: Int, values: Int): List<Pair<String, String>> =
    stringArrayResource(values).zip(stringArrayResource(labels))

@Composable
private fun <T> SharedPreferences.observe(key: String, read: SharedPreferences.() -> T): State<T> {
    val state = remember(key) { mutableStateOf(read()) }
    DisposableEffect(key) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, changed ->
            if (changed == key) state.value = prefs.read()
        }
        registerOnSharedPreferenceChangeListener(listener)
        onDispose { unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

@Composable
private fun SharedPreferences.booleanState(key: String, default: Boolean) =
    observe(key) { getBoolean(key, default) }

@Composable
private fun SharedPreferences.stringState(key: String, default: String) =
    observe(key) { getString(key, null) ?: default }
