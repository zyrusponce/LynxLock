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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lynxlock.app.domain.engine.LockGuards
import com.lynxlock.app.ui.components.LockedSwitchPill
import com.lynxlock.app.ui.components.LynxEyes
import com.lynxlock.app.ui.components.LynxIconButton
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

    // Normal and Time Out can end early. Deep Focus stays locked until the timer reaches 00:00.
    BackHandler {
        val canExit = LockGuards.canExitSession(
            mode = session.mode,
            lockEndsAtElapsedMs = session.lockEndsAtElapsed,
            nowElapsedMs = SystemClock.elapsedRealtime(),
        )
        if (canExit) onExit() else notify(NOT_DEEP_FOCUS_EXIT)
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
                        text = if (session.mode == StrictnessMode.NORMAL) {
                            "Test these $itemCount terms to finish"
                        } else {
                            "Study these $itemCount terms"
                        },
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
                    Text(text = session.mode.title, style = LynxText.title)
                    Text(text = "No apps blocked · exit any time", style = LynxText.meta)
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

        StrictnessMode.TIMEOUT -> TimedLockHeader(
            session = session,
            strict = false,
            onExit = onExit,
            onLockedTap = onLockedTap,
        )

        StrictnessMode.DEEP_FOCUS -> TimedLockHeader(
            session = session,
            strict = true,
            onExit = onExit,
            onLockedTap = onLockedTap,
        )
    }
}

private const val NOT_DEEP_FOCUS_EXIT = "Deep Focus stays locked until the timer ends."

@Composable
private fun TimedLockHeader(
    session: StudySession,
    strict: Boolean,
    onExit: () -> Unit,
    onLockedTap: (String) -> Unit,
) {
    val endAt = session.lockEndsAtElapsed ?: 0L
    val totalMs = session.lockMinutes * 60_000L
    val remaining by rememberMonotonicRemaining(endAt)
    val expired = remaining <= 0L
    val caption = when {
        expired -> "Timer ended. Unlocking apps…"
        strict -> "Locked until 00:00. No exit, snooze, or bypass."
        else -> "Apps unlock at 00:00. You can end early."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LynxEyes(
                state = if (strict) LynxEyesState.DEEP_FOCUS else LynxEyesState.TIMEOUT,
                modifier = Modifier
                    .width(44.dp)
                    .height(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(text = session.mode.title, style = LynxText.title, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (expired) "00:00" else "${formatCountdown(remaining)} left",
                    style = LynxText.timerCompact,
                    color = FocusAmber,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (strict) {
                LockedSwitchPill(
                    locked = true,
                    onTap = { onLockedTap(NOT_DEEP_FOCUS_EXIT) },
                    contentDescription = "Switch locked on. Deep Focus stays locked until the timer ends.",
                )
            } else {
                LynxIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "End time out",
                    onClick = onExit,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LynxProgressBar(
            progress = if (totalMs > 0L) remaining.toFloat() / totalMs.toFloat() else 0f,
            color = FocusAmber,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = caption,
            style = LynxText.meta,
            maxLines = 1,
        )
    }
}
