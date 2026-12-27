package com.lynxlock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.components.BlockedAppRow
import com.lynxlock.app.ui.components.LynxChoiceChip
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxTopBar
import com.lynxlock.app.ui.components.StrictnessModeCard
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.model.TIMEOUT_DURATION_OPTIONS
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.TextSecondary

private val BlocklistRowShape = RoundedCornerShape(14.dp)

@Composable
fun SessionSetupScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSelectMode: (StrictnessMode) -> Unit,
    onSelectTimeout: (Int) -> Unit,
    onToggleApp: (String) -> Unit,
    onStart: () -> Boolean,
    onStarted: () -> Unit,
    notify: (String) -> Unit,
) {
    val draft = state.setup
    val reviewer = draft.reviewerId?.let { state.reviewerById(it) }
    val chunk = reviewer?.chunks?.firstOrNull { it.id == draft.chunkId }
    val haptics = LocalHapticFeedback.current

    if (reviewer == null || chunk == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack)
                .statusBarsPadding(),
        ) {
            LynxTopBar(title = "Set up lock-in", onBack = onBack)
            Text(
                text = "Pick a chunk from Home to start a lock-in.",
                style = LynxText.body,
                color = TextSecondary,
                modifier = Modifier.padding(20.dp),
            )
        }
        return
    }

    val blockedCount = draft.blockedAppIds.count { id -> state.installedApps.any { it.id == id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LynxTopBar(
            title = "Set up lock-in",
            subtitle = reviewer.title,
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "chunk-header") {
                Column {
                    Text(text = "SELECTED CHUNK", style = LynxText.overline, color = FocusAmber)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${chunk.label} · ${chunk.items.size} terms",
                        style = LynxText.headline,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = chunk.items.joinToString(" · ") { it.term },
                        style = LynxText.meta,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            item(key = "strictness-label") {
                Text(
                    text = "LOCK-IN STRICTNESS",
                    style = LynxText.overline,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            items(StrictnessMode.entries, key = { it.name }) { mode ->
                val showDurationChips = mode == StrictnessMode.TIMEOUT && draft.mode == StrictnessMode.TIMEOUT
                StrictnessModeCard(
                    mode = mode,
                    selected = draft.mode == mode,
                    onClick = { onSelectMode(mode) },
                    content = if (showDurationChips) {
                        {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TIMEOUT_DURATION_OPTIONS.forEach { minutes ->
                                    LynxChoiceChip(
                                        label = "${minutes}m",
                                        selected = draft.timeoutMinutes == minutes,
                                        onClick = { onSelectTimeout(minutes) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                )
            }

            item(key = "blocklist-label") {
                Column(Modifier.padding(top = 8.dp)) {
                    Text(text = "BLOCK DURING LOCK-IN", style = LynxText.overline)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Choose the apps that lock while you study. Phone and SMS always stay open.",
                        style = LynxText.meta,
                    )
                }
            }

            items(state.installedApps, key = { it.id }) { app ->
                BlockedAppRow(
                    app = app,
                    checked = app.id in draft.blockedAppIds,
                    onCheckedChange = { onToggleApp(app.id) },
                    modifier = Modifier
                        .clip(BlocklistRowShape)
                        .background(GraphiteSlate)
                        .border(1.dp, BorderSubtle, BlocklistRowShape),
                )
            }

            item(key = "safety-label") {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = "ALWAYS ALLOWED", style = LynxText.overline)
                }
            }

            items(state.safetyApps, key = { it.id }) { app ->
                BlockedAppRow(
                    app = app,
                    checked = true,
                    onCheckedChange = {},
                    modifier = Modifier
                        .clip(BlocklistRowShape)
                        .background(GraphiteSlate)
                        .border(1.dp, BorderSubtle, BlocklistRowShape),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        ) {
            val summary = buildString {
                append(draft.mode.title)
                if (draft.mode == StrictnessMode.TIMEOUT) append(" · ${draft.timeoutMinutes} min")
                append(" · ")
                append(if (blockedCount == 0) "no distracting apps blocked" else "$blockedCount apps blocked")
            }
            Text(
                text = summary,
                style = LynxText.meta,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            LynxPrimaryButton(
                text = "Start Lock-In",
                onClick = {
                    if (onStart()) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onStarted()
                    } else {
                        notify("Pick a chunk before starting.")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.Lock,
            )
        }
    }
}
