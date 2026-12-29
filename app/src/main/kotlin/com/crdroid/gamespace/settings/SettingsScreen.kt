/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-FileCopyrightText: AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.settings

import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.android.axion.compose.scaffold.ExpressiveBackButton
import com.android.axion.compose.sheet.BottomSheetDialog
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.crdroid.gamespace.data.rememberMemoryInfo
import com.crdroid.gamespace.gamebar.panel.GameMode
import com.crdroid.gamespace.gamebar.panel.fromSystemGameMode
import com.crdroid.gamespace.gamebar.panel.rememberBatteryInfo
import com.crdroid.gamespace.gamebar.panel.toSystemGameMode
import com.crdroid.gamespace.ui.preferences.AppIcon
import com.crdroid.gamespace.ui.preferences.ClickablePreference
import com.crdroid.gamespace.ui.preferences.ListPreference
import com.crdroid.gamespace.ui.preferences.PreferenceGroup
import com.crdroid.gamespace.ui.preferences.SliderPreference
import com.crdroid.gamespace.ui.preferences.SwitchPreference
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTextButton
import com.crdroid.gamespace.ui.theme.gameModeColors
import com.crdroid.gamespace.ui.theme.tabularTextStyle
import com.crdroid.gamespace.ui.viewmodel.AppEntry
import com.crdroid.gamespace.ui.viewmodel.RegisteredGame
import com.crdroid.gamespace.ui.viewmodel.SettingsViewModel
import com.crdroid.gamespace.utils.GameModeUtils.Companion.describeGameMode
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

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
) {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val config = LocalConfiguration.current
    val isWideLandscape = config.screenWidthDp >= 600 && config.screenWidthDp > config.screenHeightDp
    val games by viewModel.games.collectAsState()
    var activeTab by rememberSaveable { mutableStateOf(LauncherTab.Library) }
    var focusedPackage by rememberSaveable { mutableStateOf<String?>(null) }

    val focusedGame = remember(games, focusedPackage) {
        val list = games ?: return@remember null
        list.firstOrNull { it.packageName == focusedPackage } ?: list.firstOrNull()
    }

    val battery = rememberBatteryInfo()
    val memory = rememberMemoryInfo(2500L)
    val telemetrySummary = remember(battery, memory) {
        buildList {
            if (battery.level >= 0) add("${battery.level}%")
            if (battery.temperatureC > 0f) add("${battery.temperatureC.roundToInt()}°C")
            add(memory.formatGb())
        }.joinToString(" · ")
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val railState = rememberWideNavigationRailState(WideNavigationRailValue.Collapsed)
    val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded
    val scope = rememberCoroutineScope()

    val tabContent: @Composable (Modifier) -> Unit = { contentModifier ->
        AnimatedContent(
            targetState = activeTab,
            modifier = contentModifier,
            transitionSpec = {
                fadeIn(motion.defaultEffectsSpec()).togetherWith(fadeOut(motion.fastEffectsSpec()))
            },
            label = "launcher_tab",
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
                    onModeChange = { pkg, mode -> viewModel.setPreferredMode(pkg, mode) },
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

    if (isWideLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.surfaceContainer),
        ) {
            WideNavigationRail(
                state = railState,
                header = {
                    FilledTonalIconButton(
                        onClick = {
                            scope.launch {
                                if (railExpanded) railState.collapse() else railState.expand()
                            }
                        },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.padding(start = 12.dp),
                    ) {
                        GameSpaceIcon(
                            id = if (railExpanded) R.drawable.ic_arrow_left else R.drawable.ic_arrow_right,
                            contentDescription = stringResource(R.string.cd_toggle_nav_rail),
                        )
                    }
                },
            ) {
                LauncherTab.entries.forEach { tab ->
                    WideNavigationRailItem(
                        selected = tab == activeTab,
                        onClick = { activeTab = tab },
                        icon = { GameSpaceIcon(tab.iconRes, contentDescription = null) },
                        label = { Text(stringResource(tab.labelRes)) },
                        railExpanded = railExpanded,
                    )
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = scheme.surfaceContainer,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        navigationIcon = {
                            ExpressiveBackButton(
                                onClick = onBack,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        },
                        actions = {
                            TelemetryPillRow(
                                batteryLevel = battery.level,
                                temperatureC = battery.temperatureC,
                                memoryText = memory.formatGb(),
                                modifier = Modifier.padding(end = 12.dp),
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = scheme.surfaceContainer,
                            scrolledContainerColor = scheme.surfaceContainer,
                        ),
                    )
                },
                contentWindowInsets = WindowInsets.safeDrawing,
            ) { innerPadding ->
                tabContent(Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    } else {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = scheme.surfaceContainer,
            topBar = {
                MediumFlexibleTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    subtitle = {
                        Text(
                            text = telemetrySummary,
                            style = tabularTextStyle(MaterialTheme.typography.labelMedium),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    },
                    navigationIcon = {
                        ExpressiveBackButton(
                            onClick = onBack,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = scheme.surfaceContainer,
                        scrolledContainerColor = scheme.surfaceContainer,
                    ),
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = {
                ShortNavigationBar(containerColor = scheme.surfaceContainerLow) {
                    LauncherTab.entries.forEach { tab ->
                        ShortNavigationBarItem(
                            selected = tab == activeTab,
                            onClick = { activeTab = tab },
                            icon = { GameSpaceIcon(tab.iconRes, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            },
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
            tabContent(Modifier.fillMaxSize().padding(innerPadding))
        }
    }
}

@Composable
private fun TelemetryPillRow(
    batteryLevel: Int,
    temperatureC: Float,
    memoryText: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (batteryLevel >= 0) TelemetryChip("$batteryLevel%")
        if (temperatureC > 0f) TelemetryChip("${temperatureC.roundToInt()}°C")
        TelemetryChip(memoryText)
    }
}

@Composable
private fun TelemetryChip(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = text,
            style = tabularTextStyle(MaterialTheme.typography.labelMedium),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    if (games != null && games.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(MaterialShapes.Clover4Leaf.toShape())
                        .background(scheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    GameSpaceIcon(
                        R.drawable.ic_sports_esports,
                        contentDescription = null,
                        tint = scheme.onTertiaryContainer,
                        modifier = Modifier.size(40.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.empty_library_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.empty_library_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                val ctaHeight = ButtonDefaults.MediumContainerHeight
                Button(
                    onClick = onAddGame,
                    modifier = Modifier.heightIn(ctaHeight),
                    shapes = ButtonDefaults.shapesFor(ctaHeight),
                    contentPadding = ButtonDefaults.contentPaddingFor(ctaHeight, hasStartIcon = true),
                ) {
                    GameSpaceIcon(
                        R.drawable.ic_add,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.iconSizeFor(ctaHeight)),
                    )
                    Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(ctaHeight)))
                    Text(
                        text = stringResource(R.string.add_game),
                        style = ButtonDefaults.textStyleFor(ctaHeight),
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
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
            FocusedGameSpotlightCard(
                game = focusedGame,
                isWideLandscape = isWideLandscape,
                onConfigure = { onConfigureGame(focusedGame.packageName) },
                onLaunch = { onLaunchGame(focusedGame.packageName) },
                onModeChange = { mode -> onModeChange(focusedGame.packageName, mode) },
            )
        }

        if (!isWideLandscape && games != null && games.size > 2) {
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                Text(
                    text = stringResource(R.string.game_list_title),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
                )
                games.forEachIndexed { index, game ->
                    val selected = game.packageName == focusedGame?.packageName
                    val modeColors = gameModeColors(game.mode)
                    SegmentedListItem(
                        selected = selected,
                        onClick = { onFocusGame(game) },
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = games.size),
                        leadingContent = {
                            Image(
                                bitmap = game.icon,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(40.dp).clip(MaterialTheme.shapes.medium),
                            )
                        },
                        supportingContent = {
                            Text(
                                text = context.describeGameMode(game.mode),
                                color = if (selected) modeColors.onContainer else modeColors.accent,
                            )
                        },
                        trailingContent = {
                            FilledTonalIconButton(
                                onClick = { onConfigureGame(game.packageName) },
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                GameSpaceIcon(
                                    R.drawable.ic_settings,
                                    contentDescription = stringResource(R.string.configure_game),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                    ) {
                        Text(
                            text = game.label,
                            style = if (selected) {
                                MaterialTheme.typography.titleMediumEmphasized
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusedGameSpotlightCard(
    game: RegisteredGame,
    isWideLandscape: Boolean,
    onConfigure: () -> Unit,
    onLaunch: () -> Unit,
    onModeChange: (Int) -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val modeColors = gameModeColors(game.mode)
    val selectedMode = fromSystemGameMode(game.mode)
    val ctaHeight = ButtonDefaults.MediumContainerHeight

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = scheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = game.label,
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = context.describeGameMode(game.mode),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = modeColors.accent,
                    )
                }
                if (isWideLandscape) {
                    FilledTonalButton(
                        onClick = onConfigure,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        GameSpaceIcon(R.drawable.ic_settings, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.configure_game))
                    }
                    if (game.launchable) {
                        Button(
                            onClick = onLaunch,
                            modifier = Modifier.heightIn(ctaHeight),
                            shapes = ButtonDefaults.shapesFor(ctaHeight),
                            contentPadding = ButtonDefaults.contentPaddingFor(ctaHeight, hasStartIcon = true),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = modeColors.accent,
                                contentColor = modeColors.onAccent,
                            ),
                        ) {
                            GameSpaceIcon(
                                R.drawable.ic_play_arrow,
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.iconSizeFor(ctaHeight)),
                            )
                            Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(ctaHeight)))
                            Text(
                                text = stringResource(R.string.play_game),
                                style = ButtonDefaults.textStyleFor(ctaHeight),
                            )
                        }
                    }
                }
            }

            // Connected ToggleButton group: selection changes both shape and tonal color
            ConnectedModeButtonGroup(
                selectedMode = selectedMode,
                onModeSelected = { onModeChange(it.toSystemGameMode()) },
            )

            if (!isWideLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = onConfigure,
                        modifier = Modifier.heightIn(ctaHeight).weight(1f),
                        shapes = ButtonDefaults.shapesFor(ctaHeight),
                        contentPadding = ButtonDefaults.contentPaddingFor(ctaHeight, hasStartIcon = true),
                    ) {
                        GameSpaceIcon(
                            R.drawable.ic_settings,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.iconSizeFor(ctaHeight)),
                        )
                        Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(ctaHeight)))
                        Text(
                            text = stringResource(R.string.configure_game),
                            style = ButtonDefaults.textStyleFor(ctaHeight),
                            maxLines = 1,
                        )
                    }
                    if (game.launchable) {
                        Button(
                            onClick = onLaunch,
                            modifier = Modifier.heightIn(ctaHeight).weight(1.25f),
                            shapes = ButtonDefaults.shapesFor(ctaHeight),
                            contentPadding = ButtonDefaults.contentPaddingFor(ctaHeight, hasStartIcon = true),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = modeColors.accent,
                                contentColor = modeColors.onAccent,
                            ),
                        ) {
                            GameSpaceIcon(
                                R.drawable.ic_play_arrow,
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.iconSizeFor(ctaHeight)),
                            )
                            Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(ctaHeight)))
                            Text(
                                text = stringResource(R.string.play_game),
                                style = ButtonDefaults.textStyleFor(ctaHeight),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectedModeButtonGroup(
    selectedMode: GameMode,
    onModeSelected: (GameMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = GameMode.entries
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        entries.forEachIndexed { index, mode ->
            val checked = mode == selectedMode
            val colors = gameModeColors(mode.toSystemGameMode())
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onModeSelected(mode) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.tonalToggleButtonColors(
                    checkedContainerColor = colors.accent,
                    checkedContentColor = colors.onAccent,
                ),
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
            ) {
                GameSpaceIcon(
                    id = mode.icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(mode.label),
                    style = if (checked) {
                        MaterialTheme.typography.labelLargeEmphasized
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
            horizontalArrangement = Arrangement.spacedBy(16.dp),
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
            Spacer(Modifier.height(12.dp))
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
        QuickStartSheet(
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
        title = {
            Text(
                text = stringResource(R.string.fast_charge_enabled_warning_title),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = { Text(stringResource(R.string.fast_charge_enabled_warning_message)) },
        confirmButton = {
            Button(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.fast_charge_enabled_warning_confirm))
            }
        },
        dismissButton = {
            GameSpaceTextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun QuickStartSheet(
    apps: List<AppEntry>?,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var checked by remember(selected) { mutableStateOf(selected) }

    BottomSheetDialog(
        onDismiss = onDismiss,
        heightFraction = 0.78f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GameSpaceIcon(
                    R.drawable.ic_apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.quick_start_apps_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    modifier = Modifier.weight(1f),
                )
            }

            if (apps == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
                        val isChecked = app.packageName in checked
                        SegmentedListItem(
                            checked = isChecked,
                            onCheckedChange = { nowChecked ->
                                checked = if (nowChecked) checked + app.packageName else checked - app.packageName
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = index, count = apps.size),
                            leadingContent = { AppIcon(app.icon, size = 36.dp) },
                            trailingContent = { Checkbox(checked = isChecked, onCheckedChange = null) },
                        ) {
                            Text(
                                text = app.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameSpaceTextButton(onClick = onDismiss) {
                    Text(stringResource(android.R.string.cancel))
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(checked) },
                    enabled = apps != null,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        }
    }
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
