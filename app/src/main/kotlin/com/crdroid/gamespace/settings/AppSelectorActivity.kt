/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-FileCopyrightText: AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crdroid.gamespace.R
import com.crdroid.gamespace.ui.preferences.AppIcon
import com.crdroid.gamespace.ui.preferences.SettingsList
import com.crdroid.gamespace.ui.preferences.SettingsScaffold
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTheme
import com.crdroid.gamespace.ui.viewmodel.AppSelectorViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint(ComponentActivity::class)
class AppSelectorActivity : Hilt_AppSelectorActivity() {

    private val viewModel: AppSelectorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            GameSpaceTheme {
                val apps by viewModel.apps.collectAsState()
                val searchBarState = rememberSearchBarState()
                val textFieldState = rememberTextFieldState()
                val focusManager = LocalFocusManager.current

                LaunchedEffect(textFieldState) {
                    snapshotFlow { textFieldState.text.toString() }
                        .collect(viewModel::setQuery)
                }

                SettingsScaffold(
                    title = stringResource(R.string.app_selector_label),
                    onBack = ::finish,
                ) { padding ->
                    SettingsList(padding, spacing = ListItemDefaults.SegmentedGap) {
                        item(key = "search_bar") {
                            SearchBar(
                                state = searchBarState,
                                inputField = {
                                    SearchBarDefaults.InputField(
                                        textFieldState = textFieldState,
                                        searchBarState = searchBarState,
                                        onSearch = { focusManager.clearFocus() },
                                        placeholder = { Text(stringResource(R.string.generic_search)) },
                                        leadingIcon = {
                                            GameSpaceIcon(
                                                R.drawable.ic_search,
                                                contentDescription = null,
                                            )
                                        },
                                        trailingIcon = if (textFieldState.text.isNotEmpty()) {
                                            {
                                                IconButton(
                                                    onClick = { textFieldState.setTextAndPlaceCursorAtEnd("") },
                                                    shapes = IconButtonDefaults.shapes(),
                                                ) {
                                                    GameSpaceIcon(
                                                        R.drawable.ic_close,
                                                        contentDescription = stringResource(R.string.cd_dismiss),
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                            )
                        }

                        val list = apps
                        if (list == null) {
                            item(key = "loading") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(40.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LoadingIndicator()
                                }
                            }
                        } else {
                            itemsIndexed(list, key = { _, app -> app.packageName }) { index, app ->
                                SegmentedListItem(
                                    onClick = {
                                        setResult(
                                            RESULT_OK,
                                            Intent().putExtra(EXTRA_APP, app.packageName),
                                        )
                                        finish()
                                    },
                                    shapes = ListItemDefaults.segmentedShapes(
                                        index = index,
                                        count = list.size,
                                    ),
                                    leadingContent = { AppIcon(app.icon, size = 40.dp) },
                                    supportingContent = {
                                        Text(
                                            text = app.packageName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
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
                }
            }
        }
    }

    companion object {
        const val EXTRA_APP = "selected_app"
    }
}
