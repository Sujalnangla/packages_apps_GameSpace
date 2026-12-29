/*
 * Copyright (C) 2021 Chaldeaprjkt
 * Copyright (C) 2022-2026 crDroid Android Project
 * Copyright (C) 2025 AxionOS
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

package com.crdroid.gamespace.settings

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.gamebar.panel.GameMode
import com.crdroid.gamespace.gamebar.panel.fromSystemGameMode
import com.crdroid.gamespace.gamebar.panel.toSystemGameMode
import com.crdroid.gamespace.ui.preferences.AppIcon
import com.crdroid.gamespace.ui.preferences.BasePreference
import com.crdroid.gamespace.ui.preferences.ListPreference
import com.crdroid.gamespace.ui.preferences.PreferenceGroup
import com.crdroid.gamespace.ui.preferences.SettingsList
import com.crdroid.gamespace.ui.preferences.SettingsScaffold
import com.crdroid.gamespace.ui.theme.ConsolePalette
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTheme
import com.crdroid.gamespace.ui.theme.LocalGameAccent
import com.crdroid.gamespace.ui.theme.accentForGameMode
import com.crdroid.gamespace.ui.viewmodel.PerAppSettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint(ComponentActivity::class)
class PerAppSettingsActivity : Hilt_PerAppSettingsActivity() {

    private val viewModel: PerAppSettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        if (!viewModel.loadGame(intent.getStringExtra(EXTRA_PACKAGE).orEmpty())) {
            finish()
            return
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(viewModel.packageName)

        setContent {
            GameSpaceTheme(gameMode = viewModel.preferredMode) {
                SettingsScaffold(title = stringResource(R.string.per_app_title), onBack = ::finish) {
                    SettingsList(it) {
                        item {
                            GameHeader(
                                canLaunch = launchIntent != null,
                                onLaunch = {
                                    launchIntent?.apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                        runCatching { startActivity(this) }
                                    }
                                },
                            )
                        }
                        item { ModeCardsSelector() }
                        if (viewModel.angleFeatureAvailable) {
                            item {
                                PreferenceGroup {
                                    item {
                                        ListPreference(
                                            title = stringResource(R.string.per_app_angle_title),
                                            icon = R.drawable.ic_developer_board,
                                            options = viewModel.angleDriverOptions,
                                            value = viewModel.angleDriverChoice,
                                            onValueChange = viewModel::updateAngleDriverChoice,
                                        )
                                    }
                                }
                            }
                        }
                        item { RemoveGame() }
                    }
                }
            }
        }
    }

    @Composable
    private fun GameHeader(canLaunch: Boolean, onLaunch: () -> Unit) {
        val accent = LocalGameAccent.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.horizontalGradient(
                        0f to accent.container,
                        1f to ConsolePalette.Surface,
                    )
                )
                .border(0.8.dp, accent.edge, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppIcon(viewModel.gameIcon, size = 60.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = viewModel.gameLabel,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = ConsolePalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = viewModel.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = ConsolePalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canLaunch) {
                Button(
                    onClick = onLaunch,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = Color(0xFF061018),
                    ),
                ) {
                    GameSpaceIcon(R.drawable.ic_play_arrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.play_game).uppercase(), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    @Composable
    private fun ModeCardsSelector() {
        val selected = fromSystemGameMode(viewModel.preferredMode)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.per_app_mode_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = LocalGameAccent.current.primary,
                modifier = Modifier.padding(start = 4.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GameMode.entries.forEach { mode ->
                    val active = mode == selected
                    val modeAccent = accentForGameMode(mode.toSystemGameMode())
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (active) modeAccent.container else ConsolePalette.Surface)
                            .border(
                                width = if (active) 1.5.dp else 0.7.dp,
                                color = if (active) modeAccent.primary else ConsolePalette.EdgeSubtle,
                                shape = RoundedCornerShape(20.dp),
                            )
                            .clickable { viewModel.updatePreferredMode(mode.toSystemGameMode()) }
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (active) modeAccent.primary else ConsolePalette.SurfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            GameSpaceIcon(
                                mode.icon,
                                contentDescription = null,
                                tint = if (active) Color(0xFF061018) else ConsolePalette.TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = stringResource(mode.label),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (active) modeAccent.primary else ConsolePalette.TextPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun RemoveGame() {
        PreferenceGroup {
            item {
                BasePreference(
                    title = stringResource(R.string.per_app_unregister, viewModel.gameLabel),
                    titleColor = MaterialTheme.colorScheme.error,
                    leading = {
                        GameSpaceIcon(
                            R.drawable.ic_delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(8.dp),
                        )
                    },
                    modifier = Modifier.clickable {
                        setResult(RESULT_OK, Intent().putExtra(EXTRA_UNREGISTER, viewModel.packageName))
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "package_name"
        const val EXTRA_UNREGISTER = "per_app_unregister"
    }
}
