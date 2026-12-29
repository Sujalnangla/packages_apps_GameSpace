/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.data

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import kotlin.math.max
import kotlinx.coroutines.delay

data class MemorySnapshot(
    val usedBytes: Long = 0L,
    val totalBytes: Long = 1L,
    val availableBytes: Long = 0L,
) {
    val usedFraction: Float
        get() = if (totalBytes <= 0L) 0f else (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    fun formatGb(): String {
        val gb = 1024f * 1024f * 1024f
        return String.format(Locale.US, "%.1f / %.1f GB", usedBytes / gb, totalBytes / gb)
    }
}

fun readMemorySnapshot(context: Context): MemorySnapshot {
    val am = context.getSystemService(ActivityManager::class.java) ?: return MemorySnapshot()
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    val used = (info.totalMem - info.availMem).coerceAtLeast(0L)
    return MemorySnapshot(
        usedBytes = used,
        totalBytes = max(1L, info.totalMem),
        availableBytes = info.availMem,
    )
}

@Composable
fun rememberMemoryInfo(intervalMs: Long = 2000L): MemorySnapshot {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(readMemorySnapshot(context)) }
    LaunchedEffect(context, intervalMs) {
        while (true) {
            snapshot = readMemorySnapshot(context)
            delay(intervalMs)
        }
    }
    return snapshot
}
