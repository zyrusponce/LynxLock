package com.lynxlock.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lynxlock.app.data.MockLynxLockData
import com.lynxlock.app.ui.components.AppMonogramBadge
import com.lynxlock.app.ui.components.LynxCrimsonButton
import com.lynxlock.app.ui.components.LynxEyes
import com.lynxlock.app.ui.components.LynxPill
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxSecondaryButton
import com.lynxlock.app.ui.components.LynxTextButton
import com.lynxlock.app.ui.components.MonotonicRingTimer
import com.lynxlock.app.ui.components.lynxTextFieldColors
import com.lynxlock.app.ui.components.rememberMonotonicRemaining
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.CrimsonContainer
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.PillShape
import com.lynxlock.app.ui.theme.SignalCrimson
import com.lynxlock.app.ui.theme.SurfaceElevated
import com.lynxlock.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.os.SystemClock

@Composable
fun InterceptOverlayScreen(
    state: MainUiState,
    onReturn: () -> Unit,
    onGoHome: () -> Unit,
    onUseEmergencyPass: suspend (reason: String, waitStartedAtElapsedMs: Long) -> Boolean,
    notify: (String) -> Unit,
) {
    var showEmergencyDialog by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val app = state.interceptApp
    val scope = rememberCoroutineScope()

    // Double subtle pulse when the intercept triggers.
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        delay(90)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Back leaves to the home screen instead of returning to the blocked app.
    BackHandler { onGoHome() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        LynxEyes(
            state = LynxEyesState.INTERCEPT,
            modifier = Modifier
                .width(220.dp)
                .height(94.dp),
        )
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Focus Mode Active.",
            style = LynxText.display,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Complete your review to unlock.",
            style = LynxText.reviewerBody,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        if (app != null) {
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .background(GraphiteSlate)
                    .border(1.dp, BorderSubtle, PillShape)
                    .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppMonogramBadge(app = app, size = 30.dp)
                Spacer(Modifier.width(10.dp))
                Text(text = app.name, style = LynxText.title)
                Spacer(Modifier.width(10.dp))
                LynxPill(
                    text = "Blocked",
                    contentColor = SignalCrimson,
                    containerColor = CrimsonContainer,
                    borderColor = null,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        LynxPrimaryButton(
            text = "Start Quiz",
            onClick = onReturn,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        LynxSecondaryButton(
            text = "Return Home",
            onClick = onGoHome,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (state.emergencyPassesLeft > 0) {
                LynxTextButton(
                    text = "Use Emergency Pass (${state.emergencyPassesLeft} left)",
                    onClick = { showEmergencyDialog = true },
                )
            } else {
                Text(
                    text = "Emergency Pass used · ${MockLynxLockData.EMERGENCY_PASS_RESET_LABEL}",
                    style = LynxText.meta,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showEmergencyDialog) {
        EmergencyPassDialog(
            onDismiss = { showEmergencyDialog = false },
            onConfirm = { reason, waitStartedAt ->
                scope.launch {
                    if (onUseEmergencyPass(reason, waitStartedAt)) {
                        showEmergencyDialog = false
                        notify("Emergency Pass used. Apps are unlocked.")
                        onReturn()
                    } else {
                        notify("Emergency Pass is not available yet.")
                    }
                }
            },
        )
    }
}

@Composable
private fun EmergencyPassDialog(
    onDismiss: () -> Unit,
    onConfirm: (reason: String, waitStartedAtElapsedMs: Long) -> Unit,
) {
    var reason by rememberSaveable { mutableStateOf("") }
    val waitTotalMs = MockLynxLockData.EMERGENCY_PASS_WAIT_SECONDS * 1000L
    val waitStartedAt = rememberSaveable { SystemClock.elapsedRealtime() }
    val endAt = waitStartedAt + waitTotalMs
    val remaining by rememberMonotonicRemaining(endAt)
    val words = remember(reason) {
        reason.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val waitDone = remaining <= 0L
    val requiredWords = MockLynxLockData.EMERGENCY_PASS_MIN_WORDS
    val canUnlock = waitDone && words >= requiredWords

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding(),
            shape = RoundedCornerShape(20.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, BorderSubtle),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = "EMERGENCY PASS", style = LynxText.overline, color = FocusAmber)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Open apps for 5 minutes",
                    style = LynxText.headline,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Wait for the timer, then write at least $requiredWords words about why you need to leave the lock-in now.",
                    style = LynxText.body,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                MonotonicRingTimer(
                    remainingMs = remaining,
                    totalMs = waitTotalMs,
                    diameter = 128.dp,
                    strokeWidth = 6.dp,
                    color = FocusAmber,
                    caption = if (waitDone) "wait complete" else "wait",
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = "Example: My adviser asked me to confirm the thesis defense schedule before noon.",
                            style = LynxText.body,
                            color = TextSecondary,
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = ControlShape,
                    colors = lynxTextFieldColors(),
                    textStyle = LynxText.body,
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Reason",
                        style = LynxText.meta,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$words / $requiredWords words",
                        style = LynxText.counter,
                        color = if (words >= requiredWords) FocusAmber else TextSecondary,
                    )
                }
                Spacer(Modifier.height(16.dp))
                LynxCrimsonButton(
                    text = "Unlock apps",
                    onClick = { onConfirm(reason, waitStartedAt) },
                    enabled = canUnlock,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LynxSecondaryButton(
                    text = "Stay in Lock-In",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
