/*
 * Copyright (C) 2020 The exTHmUI Open Source Project
 * Copyright (C) 2021 AOSP-Krypton Project
 * Copyright (C) 2022 Nameless-AOSP Project
 * Copyright (C) 2023 the risingOS Android Project
 * Copyright (C) 2025 AxionOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.crdroid.gamespace.gamebar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener 
import android.telephony.TelephonyManager
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.crdroid.gamespace.R
import com.crdroid.gamespace.data.AppSettings
import com.android.axion.compose.lifecycle.repeatWhenAttached
import com.crdroid.gamespace.utils.dp as extDp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlin.math.ceil

@ServiceScoped
class CallListener @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appSettings: AppSettings,
) {
    private val telephonyManager = context.getSystemService(TelephonyManager::class.java)!!
    private val telecomManager = context.getSystemService(TelecomManager::class.java)!!
    private val windowManager = context.getSystemService(WindowManager::class.java)!!

    private val callsMode get() = appSettings.callsMode
    private val callOverlayEnabled get() = appSettings.callOverlayEnabled

    private var isGameActive = false
    private var isListening = false

    private val handler = Handler(Looper.getMainLooper())
    private var autoHandleAction: Runnable? = null

    private var ringerOverlay: ComposeView? = null
    private var isOverlayShowing = false

    @Suppress("DEPRECATION")
    private val phoneStateListener = object : PhoneStateListener() {
        override fun onCallStateChanged(state: Int, incomingNumber: String?) {
            val number = incomingNumber.orEmpty()
            when (state) {
                TelephonyManager.CALL_STATE_RINGING -> if (isGameActive) handleIncomingCall(number)
                TelephonyManager.CALL_STATE_OFFHOOK -> handleOffhookState()
                TelephonyManager.CALL_STATE_IDLE -> handleIdleState()
            }
        }
    }

    fun init() {
        isGameActive = true
        startListening()
    }

    fun destroy() {
        isGameActive = false
        cancelAutoHandle()
        dismissRingerOverlay(immediate = true)
        stopListening()
    }

    private fun startListening() {
        if (isListening) return
        isListening = true
        @Suppress("DEPRECATION")
        telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE)
    }

    private fun stopListening() {
        if (!isListening) return
        isListening = false
        @Suppress("DEPRECATION")
        telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE)
    }

    private fun handleIncomingCall(incomingNumber: String) {
        val displayName = lookupContactName(incomingNumber).ifEmpty { incomingNumber }
        val answer = when (callsMode) {
            1 -> true
            2 -> false
            else -> null
        }
        val delayMs = appSettings.callsDelay * 1000L
        if (answer != null && delayMs <= 0) {
            autoHandle(answer, displayName)
            return
        }

        val auto = answer?.let {
            AutoHandle(it, SystemClock.uptimeMillis() + delayMs, delayMs).also { auto ->
                scheduleAutoHandle(auto, displayName)
            }
        }
        if (callOverlayEnabled) {
            showRingerOverlay(incomingNumber, auto)
        }
    }

    private fun scheduleAutoHandle(auto: AutoHandle, displayName: String) {
        cancelAutoHandle()
        autoHandleAction = Runnable {
            autoHandleAction = null
            if (telecomManager.isRinging) autoHandle(auto.answer, displayName)
        }.also { handler.postAtTime(it, auto.deadline) }
    }

    private fun cancelAutoHandle() {
        autoHandleAction?.let { handler.removeCallbacks(it) }
        autoHandleAction = null
    }

    private fun autoHandle(answer: Boolean, displayName: String) {
        if (answer) {
            markInGameAnswer()
            telecomManager.acceptRingingCall()
        } else {
            telecomManager.endCall()
        }
        Toast.makeText(
            context,
            context.getString(
                if (answer) R.string.in_game_calls_received_number
                else R.string.in_game_calls_rejected_number,
                displayName
            ),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun handleOffhookState() {
        cancelAutoHandle()
        dismissRingerOverlay()
    }

    private fun handleIdleState() {
        cancelAutoHandle()
        pendingAnswerUntil = 0L
        dismissRingerOverlay()
    }

    private fun lookupContactName(phoneNumber: String): String {
        if (phoneNumber.isBlank()) return ""
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
            } ?: ""
        } catch (_: SecurityException) {
            ""
        }
    }

    private fun showRingerOverlay(incomingNumber: String, auto: AutoHandle?) {
        if (isOverlayShowing) return

        val sidebarX = appSettings.x

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = if (sidebarX < 0)
                Gravity.TOP or Gravity.RIGHT
            else
                Gravity.TOP or Gravity.LEFT
            x = 1
            y = appSettings.y - 71.extDp
        }

        val callerPhoto = loadContactPhoto(context, incomingNumber)
        val callerName = lookupContactName(incomingNumber).ifEmpty { incomingNumber }
            .ifEmpty { context.getString(R.string.in_game_call_unknown) }

        ringerOverlay = ComposeView(context).apply {
            repeatWhenAttached {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    setViewCompositionStrategy(
                        ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
                    )
                    setContent {
                        OverlayTheme {
                            CallOverlay(
                                callerName = callerName,
                                onAccept = {
                                    cancelAutoHandle()
                                    markInGameAnswer()
                                    telecomManager.acceptRingingCall()
                                    dismissRingerOverlay()
                                },
                                onReject = {
                                    cancelAutoHandle()
                                    telecomManager.endCall()
                                    dismissRingerOverlay()
                                },
                                onDismiss = {
                                    cancelAutoHandle()
                                    dismissRingerOverlay()
                                },
                                alignRight = sidebarX < 0,
                                onDismissAnimation = {
                                    delay(0)
                                },
                                callerPhoto = callerPhoto,
                                auto = auto,
                            )
                        }
                    }
                }
            }
        }
        windowManager.addView(ringerOverlay, layoutParams)
        isOverlayShowing = true
    }

    private fun dismissRingerOverlay(immediate: Boolean = false) {
        val overlay = ringerOverlay ?: return
        try {
            windowManager.removeView(overlay)
        } catch (_: IllegalArgumentException) {

        }
        ringerOverlay = null
        isOverlayShowing = false
    }

    private fun loadContactPhoto(context: Context, phoneNumber: String): ImageBitmap? {
        if (phoneNumber.isBlank()) return null
        val resolver = context.contentResolver
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        return try {
            resolver.query(uri, arrayOf(ContactsContract.PhoneLookup.PHOTO_URI), null, null, null)
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return null
                    val photoUri = cursor.getString(0) ?: return null
                    resolver.openInputStream(Uri.parse(photoUri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }
        } catch (_: SecurityException) {
            null
        }
    }

    companion object {
        private const val ANSWER_CONNECT_TIMEOUT_MS = 15_000L

        // Outlives the session, as answering may hide the game before the call connects
        private var pendingAnswerUntil = 0L

        private fun markInGameAnswer() {
            pendingAnswerUntil = SystemClock.uptimeMillis() + ANSWER_CONNECT_TIMEOUT_MS
        }

        fun consumeInGameAnswer(): Boolean =
            (SystemClock.uptimeMillis() < pendingAnswerUntil).also { pendingAnswerUntil = 0L }
    }
}

data class AutoHandle(val answer: Boolean, val deadline: Long, val durationMs: Long)

@Composable
fun CallOverlay(
    callerName: String,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit,
    alignRight: Boolean,
    onDismissAnimation: suspend () -> Unit,
    callerPhoto: ImageBitmap? = null,
    auto: AutoHandle? = null,
) {
    var isVisible by remember { mutableStateOf(false) }
    val autoProgress = remember(auto) {
        Animatable(auto?.let { remainingMs(it) / it.durationMs.toFloat() } ?: 0f)
    }
    LaunchedEffect(auto) {
        if (auto != null) {
            autoProgress.animateTo(0f, tween(remainingMs(auto).toInt(), easing = LinearEasing))
        }
    }
    val secondsLeft by remember(auto) {
        derivedStateOf { auto?.let { ceil(autoProgress.value * it.durationMs / 1000f).toInt() } ?: 0 }
    }
    val subtitle = when {
        auto == null || secondsLeft <= 0 -> stringResource(R.string.in_game_call_incoming)
        auto.answer -> stringResource(R.string.in_game_call_answering_in, secondsLeft)
        else -> stringResource(R.string.in_game_call_rejecting_in, secondsLeft)
    }
    var isDismissing by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    val scale by animateFloatAsState(
        targetValue = if (!isDismissing && isVisible) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "shrink_scale",
    )

    val fadeAlpha by animateFloatAsState(
        targetValue = if (isDismissing) 0f else 1f,
        animationSpec = motion.defaultEffectsSpec(),
        label = "fade",
    )

    var showPhoto by remember { mutableStateOf(false) }
    val photoCrossfade by animateFloatAsState(
        targetValue = if (showPhoto && callerPhoto != null) 1f else 0f,
        animationSpec = motion.slowEffectsSpec(),
        label = "photo_crossfade",
    )

    LaunchedEffect(Unit) {
        isVisible = true
        if (callerPhoto != null) {
            while (isVisible) {
                delay(1800)
                showPhoto = !showPhoto
            }
        }
    }

    LaunchedEffect(isDismissing) {
        if (isDismissing) {
            isVisible = false
            delay(250)
            onDismissAnimation()
        }
    }

    // The window sits on an absolute side, so keep the name card inward in RTL too
    Row(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                alpha = fadeAlpha,
            ),
        horizontalArrangement = Arrangement.Absolute.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alignRight) {
            CallerNameCard(callerName, subtitle, visible = isVisible && !isDismissing, fromRight = true)
        }
        OverlaySurface(
            shape = CircleShape,
            cornerRadius = 40.dp,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(10.dp),
            ) {
                FilledIconButton(
                    onClick = {
                        onReject()
                        isDismissing = true
                    },
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = scheme.error,
                        contentColor = scheme.onError,
                    ),
                    modifier = Modifier
                        .size(56.dp)
                        .countdownRing(scheme.onError) { if (auto?.answer == false) autoProgress.value else 0f },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cd_reject),
                        modifier = Modifier.size(26.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .countdownRing(scheme.onPrimary) { if (auto?.answer == true) autoProgress.value else 0f },
                    contentAlignment = Alignment.Center,
                ) {
                    FilledIconButton(
                        onClick = {
                            onAccept()
                            isDismissing = true
                        },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 1f - photoCrossfade },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_call),
                            contentDescription = stringResource(R.string.cd_accept),
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    callerPhoto?.let { photo ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = photoCrossfade }
                                .clip(MaterialShapes.Cookie9Sided.toShape())
                                .clickable {
                                    onAccept()
                                    isDismissing = true
                                },
                        ) {
                            Image(
                                bitmap = photo,
                                contentDescription = stringResource(R.string.cd_caller_photo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                FilledTonalIconButton(
                    onClick = {
                        isDismissing = true
                        onDismiss()
                    },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                        contentDescription = stringResource(R.string.cd_dismiss),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (!alignRight) {
            CallerNameCard(callerName, subtitle, visible = isVisible && !isDismissing, fromRight = false)
        }
    }
}

@Composable
private fun CallerNameCard(callerName: String, subtitle: String, visible: Boolean, fromRight: Boolean) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(motion.defaultSpatialSpec()) { if (fromRight) it else -it } +
            fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutHorizontally(motion.fastSpatialSpec()) { if (fromRight) it else -it } +
            fadeOut(motion.fastEffectsSpec()),
    ) {
        OverlaySurface(
            shape = CircleShape,
            cornerRadius = 28.dp,
            modifier = Modifier.widthIn(max = 196.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text(
                    text = callerName,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun remainingMs(auto: AutoHandle): Long =
    (auto.deadline - SystemClock.uptimeMillis()).coerceIn(0L, auto.durationMs)

private fun Modifier.countdownRing(ringColor: Color, progress: () -> Float): Modifier = drawWithContent {
    drawContent()
    val fraction = progress()
    if (fraction <= 0f) return@drawWithContent
    val stroke = 3.dp.toPx()
    drawArc(
        color = ringColor,
        startAngle = -90f,
        sweepAngle = 360f * fraction,
        useCenter = false,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
}
