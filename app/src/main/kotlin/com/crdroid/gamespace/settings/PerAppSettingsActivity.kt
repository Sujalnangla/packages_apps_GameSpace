/*
 * Copyright (C) 2021 Chaldeaprjkt
 * Copyright (C) 2022-2026 crDroid Android Project
 * Copyright (C) 2025-2026 AxionOS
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
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.gamebar.panel.fromSystemGameMode
import com.crdroid.gamespace.gamebar.panel.toSystemGameMode
import com.crdroid.gamespace.ui.preferences.AppIcon
import com.crdroid.gamespace.ui.preferences.ListPreference
import com.crdroid.gamespace.ui.preferences.PreferenceGroup
import com.crdroid.gamespace.ui.preferences.SettingsList
import com.crdroid.gamespace.ui.preferences.SettingsScaffold
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTheme
import com.crdroid.gamespace.ui.theme.gameModeColors
import com.crdroid.gamespace.ui.viewmodel.PerAppSettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint(ComponentActivity::class)
class PerAppSettingsActivity : Hilt_PerAppSettingsActivity() {

    private val viewModel: PerAppSettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (!viewModel.loadGame(intent.getStringExtra(EXTRA_PACKAGE).orEmpty())) {
            finish()
            return
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(viewModel.packageName)

        setContent {
            GameSpaceTheme {
                SettingsScaffold(
                    title = stringResource(R.string.per_app_title),
                    onBack = ::finish,
                ) { padding ->
                    SettingsList(padding) {
                        item {
                            GameHeaderCard(
                                canLaunch = launchIntent != null,
                                onLaunch = {
                                    launchIntent?.apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                        runCatching { startActivity(this) }
                                    }
                                },
                            )
                        }
                        item { ModeSelectorSection() }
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
                        item { RemoveGameRow() }
                    }
                }
            }
        }
    }

    @Composable
    private fun GameHeaderCard(canLaunch: Boolean, onLaunch: () -> Unit) {
        val scheme = MaterialTheme.colorScheme
        val modeColors = gameModeColors(viewModel.preferredMode)
        val ctaHeight = ButtonDefaults.MediumContainerHeight

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLargeIncreased,
            color = scheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AppIcon(viewModel.gameIcon, size = 60.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = viewModel.gameLabel,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = viewModel.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (canLaunch) {
                    Button(
                        onClick = onLaunch,
                        modifier = Modifier.fillMaxWidth().heightIn(ctaHeight),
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
    }

    @Composable
    private fun ModeSelectorSection() {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.per_app_mode_title),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp),
            )
            ConnectedModeButtonGroup(
                selectedMode = fromSystemGameMode(viewModel.preferredMode),
                onModeSelected = { viewModel.updatePreferredMode(it.toSystemGameMode()) },
            )
        }
    }

    @Composable
    private fun RemoveGameRow() {
        val scheme = MaterialTheme.colorScheme
        SegmentedListItem(
            onClick = {
                setResult(RESULT_OK, Intent().putExtra(EXTRA_UNREGISTER, viewModel.packageName))
                finish()
            },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
            colors = ListItemDefaults.segmentedColors(
                containerColor = scheme.errorContainer,
                contentColor = scheme.onErrorContainer,
                leadingContentColor = scheme.onErrorContainer,
            ),
            leadingContent = {
                GameSpaceIcon(
                    R.drawable.ic_delete,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            },
        ) {
            Text(
                text = stringResource(R.string.per_app_unregister, viewModel.gameLabel),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "package_name"
        const val EXTRA_UNREGISTER = "per_app_unregister"
    }
}
