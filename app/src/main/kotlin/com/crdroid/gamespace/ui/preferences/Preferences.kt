/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-FileCopyrightText: AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.ui.preferences

import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.axion.compose.preferences.BasePreference as AxBasePreference
import com.android.axion.compose.preferences.ClickablePreference as AxClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup as AxPreferenceGroup
import com.android.axion.compose.preferences.PreferenceGroupScope
import com.android.axion.compose.preferences.SliderPreference as AxSliderPreference
import com.android.axion.compose.preferences.SwitchPreference as AxSwitchPreference
import com.android.axion.compose.scaffold.AxionScaffold
import com.crdroid.gamespace.ui.theme.GameSpaceIcon
import com.crdroid.gamespace.ui.theme.GameSpaceTextButton
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlin.math.roundToInt

/**
 * Thin M3 Expressive adapters bridging GameSpace's `@DrawableRes` icons to Axion SDK's
 * `ax_compose` scaffold and preference components.
 */
@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    collapsedByDefault: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    AxionScaffold(
        title = title,
        onBackClick = onBack,
        collapsedByDefault = collapsedByDefault,
        actions = actions,
        content = content,
    )
}

@Composable
fun SettingsList(
    padding: PaddingValues,
    spacing: Dp = 16.dp,
    content: LazyListScope.() -> Unit,
) {
    val direction = LocalLayoutDirection.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + 16.dp,
            end = padding.calculateEndPadding(direction) + 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

@Composable
fun PreferenceGroup(
    title: String? = null,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = true,
    modifier: Modifier = Modifier,
    content: PreferenceGroupScope.() -> Unit,
) {
    AxPreferenceGroup(
        modifier = modifier,
        title = title,
        collapsible = collapsible,
        initiallyExpanded = initiallyExpanded,
        spacing = 2.dp,
        content = content,
    )
}

@Composable
fun PreferenceIconBadge(@DrawableRes icon: Int) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        GameSpaceIcon(
            id = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun AppIcon(drawable: Drawable?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    if (drawable != null) {
        Image(
            painter = rememberDrawablePainter(drawable),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(MaterialTheme.shapes.small),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
        )
    }
}

@Composable
fun ClickablePreference(
    title: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    AxClickablePreference(
        title = title,
        summary = summary,
        customIcon = { PreferenceIconBadge(icon) },
        onClick = onClick,
        enabled = enabled,
    )
}

@Composable
fun SwitchPreference(
    title: String,
    @DrawableRes icon: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    AxSwitchPreference(
        title = title,
        summary = summary,
        checked = checked,
        onCheckedChange = onCheckedChange,
        customIcon = { PreferenceIconBadge(icon) },
        enabled = enabled,
    )
}

@Composable
fun <T> ListPreference(
    title: String,
    @DrawableRes icon: Int,
    options: List<Pair<T, String>>,
    value: T,
    onValueChange: (T) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val selectedSummary = summary ?: options.firstOrNull { it.first == value }?.second

    AxBasePreference(
        title = title,
        summary = selectedSummary,
        customIcon = { PreferenceIconBadge(icon) },
        enabled = enabled,
        modifier = Modifier.clickable(enabled = enabled) { showDialog = true },
    )

    if (!showDialog) return
    AlertDialog(
        onDismissRequest = { showDialog = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { GameSpaceIcon(icon, contentDescription = null) },
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                options.forEach { (key, label) ->
                    val isSelected = key == value
                    DialogOptionRow(
                        label = label,
                        modifier = Modifier.selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = {
                                showDialog = false
                                if (!isSelected) onValueChange(key)
                            },
                        ),
                    ) {
                        RadioButton(selected = isSelected, onClick = null)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            GameSpaceTextButton(onClick = { showDialog = false }) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
fun SliderPreference(
    title: String,
    @DrawableRes icon: Int,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    step: Int = 1,
    format: (Int) -> String = { it.toString() },
    summary: String = "",
    enabled: Boolean = true,
) {
    var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val view = LocalView.current

    AxSliderPreference(
        title = title,
        summary = summary,
        value = current,
        onValueChange = { next ->
            if (next.roundToInt() != current.roundToInt()) {
                view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
            }
            current = next
        },
        onValueChangeFinished = {
            val rounded = current.roundToInt()
            if (rounded != value) onValueChange(rounded)
        },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
        displayValue = format(current.roundToInt()),
        customIcon = { PreferenceIconBadge(icon) },
        enabled = enabled,
    )
}

@Composable
fun DialogOptionRow(
    label: String,
    modifier: Modifier,
    leading: (@Composable () -> Unit)? = null,
    control: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .then(modifier)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        control()
        Spacer(Modifier.width(16.dp))
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
