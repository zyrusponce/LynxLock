package com.lynxlock.app.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.components.LockedSwitchPill
import com.lynxlock.app.ui.components.LynxEyes
import com.lynxlock.app.ui.components.LynxIconButton
import com.lynxlock.app.ui.components.LynxPill
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxProgressBar
import com.lynxlock.app.ui.components.MissingSessionScreen
import com.lynxlock.app.ui.components.ReviewerChunkCard
import com.lynxlock.app.ui.components.formatCountdown
import com.lynxlock.app.ui.components.rememberMonotonicRemaining
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.model.StudySession
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.TextSecondary

@Composable
fun ActiveStudyScreen(
    state: MainUiState,
    onExit: () -> Unit,
    onStartAssessment: () -> Unit,
    notify: (String) -> Unit,
) {
    val session = state.session
    if (session == null) {
        MissingSessionScreen(
            message = "No active lock-in.",
            actionLabel = "Back to Home",
            onAction = onExit,
        )
        return
    }

    // Back is free only in Normal mode or after a Timeout timer reaches 00:00.
    BackHandler {
        val timeoutExpired = session.mode == StrictnessMode.TIMEOUT &&
            session.timeoutEndsAtElapsed != null &&
            SystemClock.elapsedRealtime() >= session.timeoutEndsAtElapsed
        when {
            session.mode == StrictnessMode.NORMAL || timeoutExpired -> onExit()
            session.mode == StrictnessMode.TIMEOUT -> notify("Switch locked until timer ends")
            else -> notify("Pass the assessment to unlock")
        }
    }

    val reviewer = state.reviewerById(session.reviewerId)
    val chunkCount = reviewer?.chunks?.size ?: 1
    val startOffset = reviewer?.chunks?.take(session.chunkIndex)?.sumOf { it.items.size } ?: 0
    val itemCount = session.chunk.items.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        StudyHeader(
            session = session,
            onExit = onExit,
            onLockedTap = notify,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "study-intro") {
                Column {
                    Text(
                        text = "Test these $itemCount terms to unlock",
                        style = LynxText.headline,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${session.chunk.label} of $chunkCount · ${session.reviewerTitle}",
                        style = LynxText.meta,
                    )
                }
            }
            itemsIndexed(session.chunk.items, key = { _, item -> item.id }) { position, item ->
                ReviewerChunkCard(item = item, index = startOffset + position + 1)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        ) {
            LynxPrimaryButton(
                text = "Start Assessment",
                onClick = onStartAssessment,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StudyHeader(
    session: StudySession,
    onExit: () -> Unit,
    onLockedTap: (String) -> Unit,
) {
    when (session.mode) {
        StrictnessMode.NORMAL -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LynxIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Exit review",
                    onClick = onExit,
                )
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(text = "Normal mode", style = LynxText.title)
                    Text(text = "Free exit until the assessment starts", style = LynxText.meta)
                }
                Spacer(Modifier.width(8.dp))
                LynxEyes(
                    state = LynxEyesState.NORMAL,
                    modifier = Modifier
                        .width(44.dp)
                        .height(20.dp),
                )
            }
        }

        StrictnessMode.TIMEOUT -> TimeoutHeader(
            session = session,
            onExit = onExit,
            onLockedTap = onLockedTap,
        )

        StrictnessMode.DEEP_FOCUS -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LynxEyes(
                    state = LynxEyesState.DEEP_FOCUS,
                    modifier = Modifier
                        .width(46.dp)
                        .height(21.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    LynxPill(
                        text = "Locked",
                        contentColor = FocusAmber,
                        containerColor = AmberContainer,
                        borderColor = null,
                        leadingIcon = Icons.Rounded.Lock,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Deep Focus · apps blocked until 80%+",
                        style = LynxText.meta,
                        maxLines = 1,
                    )
                }
                LockedSwitchPill(
                    locked = true,
                    onTap = { onLockedTap("Pass the assessment to unlock") },
                    contentDescription = "Switch locked on. Pass the assessment to unlock.",
                )
            }
        }
    }
}

@Composable
private fun TimeoutHeader(
    session: StudySession,
    onExit: () -> Unit,
    onLockedTap: (String) -> Unit,
) {
    val endAt = session.timeoutEndsAtElapsed ?: 0L
    val totalMs = session.timeoutMinutes * 60_000L
    val remaining by rememberMonotonicRemaining(endAt)
    val expired = remaining <= 0L

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Timeout", style = LynxText.meta)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (expired) "00:00 · Apps unlocked" else "${formatCountdown(remaining)} left",
                    style = LynxText.timerCompact,
                    color = FocusAmber,
                )
            }
            Spacer(Modifier.height(8.dp))
            LynxProgressBar(
                progress = if (totalMs > 0L) remaining.toFloat() / totalMs.toFloat() else 0f,
                color = FocusAmber,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (expired) {
                    "Timer ended. Tap the switch to end study."
                } else {
                    "Apps stay blocked while the timer runs."
                },
                style = LynxText.meta,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        LockedSwitchPill(
            locked = !expired,
            onTap = {
                if (expired) onExit() else onLockedTap("Switch locked until timer ends")
            },
            contentDescription = if (expired) {
                "Switch unlocked. Tap to end the study session."
            } else {
                "Switch locked on. Tap for details."
            },
        )
    }
}
