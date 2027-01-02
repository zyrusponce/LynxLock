package com.lynxlock.app.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynxlock.app.domain.engine.LockGuards
import com.lynxlock.app.ui.components.LynxEyes
import com.lynxlock.app.ui.components.LynxPill
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxSecondaryButton
import com.lynxlock.app.ui.components.MissingSessionScreen
import com.lynxlock.app.ui.components.formatCountdown
import com.lynxlock.app.ui.components.formatElapsed
import com.lynxlock.app.ui.components.rememberMonotonicRemaining
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.SurfaceElevated
import com.lynxlock.app.ui.theme.WarmIvory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionCompleteScreen(
    state: MainUiState,
    onNextChunk: () -> Unit,
    onContinueLearning: () -> Unit,
    onBackToHome: () -> Unit,
) {
    val session = state.session
    val outcome = session?.outcome
    if (session == null || outcome == null) {
        MissingSessionScreen(
            message = "This session has ended.",
            actionLabel = "Back to Home",
            onAction = onBackToHome,
        )
        return
    }

    val lockEndsAt = session.lockEndsAtElapsed
    val lockedRemaining by rememberMonotonicRemaining(lockEndsAt ?: 0L)
    val stillLocked = !LockGuards.canExitSession(
        mode = session.mode,
        lockEndsAtElapsedMs = lockEndsAt,
        nowElapsedMs = SystemClock.elapsedRealtime(),
    )

    BackHandler {
        if (!stillLocked) onBackToHome()
    }

    val numericPillStyle = LynxText.counter.copy(fontSize = 12.sp, lineHeight = 16.sp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        LynxEyes(
            state = if (stillLocked) LynxEyesState.DEEP_FOCUS else LynxEyesState.UNLOCKED,
            modifier = Modifier
                .width(160.dp)
                .height(68.dp),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = if (stillLocked) {
                "${outcome.masteredCount}/${outcome.totalCount} mastered. Deep Focus continues."
            } else {
                "${outcome.masteredCount}/${outcome.totalCount} mastered. Lock-in complete."
            },
            style = LynxText.headline,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${session.chunk.label} · ${session.reviewerTitle}",
            style = LynxText.meta,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LynxPill(
                text = "Score ${outcome.firstAttemptCorrect}/${outcome.firstAttemptTotal} · ${outcome.firstAttemptPercent}%",
                contentColor = WarmIvory,
                containerColor = SurfaceElevated,
                textStyle = numericPillStyle,
                uppercase = false,
            )
            if (outcome.retestHappened) {
                LynxPill(
                    text = "Re-test ${outcome.retestCorrect}/${outcome.retestTotal} · ${outcome.retestPercent}%",
                    contentColor = WarmIvory,
                    containerColor = SurfaceElevated,
                    textStyle = numericPillStyle,
                    uppercase = false,
                )
            }
            LynxPill(
                text = "Time ${formatElapsed(outcome.elapsedSeconds)}",
                contentColor = WarmIvory,
                containerColor = SurfaceElevated,
                textStyle = numericPillStyle,
                uppercase = false,
            )
        }
        Spacer(Modifier.height(16.dp))
        if (stillLocked) {
            LynxPill(
                text = "Deep Focus · ${formatCountdown(lockedRemaining)} left",
                contentColor = FocusAmber,
                containerColor = AmberContainer,
                borderColor = FocusAmber,
                leadingIcon = Icons.Rounded.Lock,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Apps stay locked until the timer reaches 00:00. You can leave after that.",
                style = LynxText.meta,
                textAlign = TextAlign.Center,
            )
        } else {
            LynxPill(
                text = "Apps unlocked",
                contentColor = FocusAmber,
                containerColor = AmberContainer,
                borderColor = FocusAmber,
                leadingIcon = Icons.Rounded.LockOpen,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Phone and SMS were never blocked.",
                style = LynxText.meta,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))

        if (stillLocked) {
            // Deep Focus timer still running: keep the lock, but never trap the user on the timer.
            LynxPrimaryButton(
                text = if (outcome.nextChunkId != null) "Continue Learning" else "Review This Chunk",
                onClick = onContinueLearning,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            LynxSecondaryButton(
                text = "Back to Home",
                onClick = onBackToHome,
                enabled = false,
                modifier = Modifier.fillMaxWidth(),
            )
        } else if (outcome.nextChunkId != null) {
            LynxPrimaryButton(
                text = "Next Chunk",
                onClick = onNextChunk,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            LynxSecondaryButton(
                text = "Back to Home",
                onClick = onBackToHome,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LynxPrimaryButton(
                text = "Back to Home",
                onClick = onBackToHome,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}
