package com.lynxlock.app.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.components.LynxEyes
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.MissingSessionScreen
import com.lynxlock.app.ui.components.MonotonicRingTimer
import com.lynxlock.app.ui.components.ReviewerChunkCard
import com.lynxlock.app.ui.components.rememberMonotonicRemaining
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.state.MainViewModel
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.SignalCrimson
import com.lynxlock.app.ui.theme.TextSecondary

@Composable
fun MiniRelockScreen(
    state: MainUiState,
    onRetestReady: () -> Unit,
    onExitToHome: () -> Unit,
    notify: (String) -> Unit,
) {
    val session = state.session
    val endAt = session?.relockEndsAtElapsed
    if (session == null || endAt == null) {
        MissingSessionScreen(
            message = "No re-lock is in progress.",
            actionLabel = "Back to Home",
            onAction = onExitToHome,
        )
        return
    }

    val missedItems = remember(session.relockMissedItemIds, session.chunk.id) {
        val missed = session.relockMissedItemIds.toSet()
        session.chunk.items.withIndex().filter { it.value.id in missed }
    }
    val startOffset = state.reviewerById(session.reviewerId)
        ?.chunks
        ?.take(session.chunkIndex)
        ?.sumOf { it.items.size } ?: 0

    val remaining by rememberMonotonicRemaining(endAt)
    val unlocked = remaining <= 0L

    // The 60-second re-lock cannot be skipped with Back.
    BackHandler {
        val done = SystemClock.elapsedRealtime() >= endAt
        notify(
            if (done) {
                "Re-test the missed items to unlock."
            } else {
                "Re-lock timer is still running."
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LynxEyes(
                state = LynxEyesState.INTERCEPT,
                contentDescription = "Crimson lynx eyes, missed items on re-lock",
                modifier = Modifier
                    .width(96.dp)
                    .height(42.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(text = "60-second re-lock", style = LynxText.headline)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "You missed ${missedItems.size} ${if (missedItems.size == 1) "item" else "items"}. Read the exact answers below — the re-test unlocks at 00:00.",
                style = LynxText.meta,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            MonotonicRingTimer(
                remainingMs = remaining,
                totalMs = MainViewModel.RELOCK_DURATION_MS,
                diameter = 180.dp,
                strokeWidth = 8.dp,
                color = SignalCrimson,
                caption = if (unlocked) "ready to re-test" else "until re-test",
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "missed-label") {
                Text(text = "MISSED ITEMS · EXACT ANSWERS", style = LynxText.overline)
            }
            items(missedItems, key = { it.value.id }) { indexed ->
                ReviewerChunkCard(
                    item = indexed.value,
                    index = startOffset + indexed.index + 1,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        ) {
            LynxPrimaryButton(
                text = "Re-Test Missed Items",
                onClick = onRetestReady,
                enabled = unlocked,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!unlocked) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "The re-test button activates when the timer reaches 00:00.",
                    style = LynxText.meta,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
