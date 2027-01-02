package com.lynxlock.app.ui.screens

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lynxlock.app.data.MockLynxLockData
import com.lynxlock.app.ui.components.LynxChoiceChip
import com.lynxlock.app.ui.components.LynxEyes
import com.lynxlock.app.ui.components.LynxIconButton
import com.lynxlock.app.ui.components.LynxMark
import com.lynxlock.app.ui.components.LynxPill
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.formatCountdown
import com.lynxlock.app.ui.components.rememberMonotonicRemaining
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.model.StudySession
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.CardShape
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.TextSecondary
import com.lynxlock.app.ui.theme.WarmIvory
import java.util.Locale

@Composable
fun HomeScreen(
    state: MainUiState,
    onSettings: () -> Unit,
    onNewLockIn: () -> Unit,
    onChunkClick: (reviewerId: String, chunkIndex: Int) -> Unit,
    onEditReviewer: (reviewerId: String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "LynxLock",
                style = LynxText.wordmark,
                modifier = Modifier.weight(1f),
            )
            LynxIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "Settings and share",
                onClick = onSettings,
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val liveSession = state.session
            if (liveSession != null) {
                item(key = "live-session") {
                    LiveSessionCard(session = liveSession)
                }
            }
            item(key = "hero") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HomeLynx()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Close your notes. Lock out the noise.",
                        style = LynxText.title,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Unlock only when you prove you know it.",
                        style = LynxText.meta,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item(key = "stats") {
                StatStrip(state)
            }
            item(key = "reviewers-header") {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(text = "Your reviewers", style = LynxText.title)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Pick a chunk to lock in. Each chunk is one closed-book session.",
                            style = LynxText.meta,
                        )
                    }
                }
            }
            if (state.reviewers.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CardShape)
                            .background(GraphiteSlate)
                            .border(1.dp, BorderSubtle, CardShape)
                            .padding(20.dp),
                    ) {
                        Text(text = "No reviewers yet", style = LynxText.title)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap New Lock-In, paste your notes, and LynxLock will split them into chunks without changing a word.",
                            style = LynxText.body,
                            color = TextSecondary,
                        )
                    }
                }
            }
            items(state.reviewers, key = { it.id }) { reviewer ->
                ReviewerCard(
                    reviewer = reviewer,
                    editingEnabled = state.session == null,
                    onChunkClick = onChunkClick,
                    onEdit = { onEditReviewer(reviewer.id) },
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Fade so cards do not clip abruptly above the button.
                .drawBehind {
                    val fade = 32.dp.toPx()
                    drawRect(
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(androidx.compose.ui.graphics.Color.Transparent, com.lynxlock.app.ui.theme.ObsidianBlack),
                            startY = -fade, endY = 0f,
                        ),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, -fade),
                        size = androidx.compose.ui.geometry.Size(size.width, fade),
                    )
                }
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        ) {
            LynxPrimaryButton(
                text = "New Lock-In",
                onClick = onNewLockIn,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.Add,
            )
        }
    }
}

@Composable
private fun LiveSessionCard(session: StudySession) {
    val modeState = when (session.mode) {
        StrictnessMode.NORMAL -> LynxEyesState.NORMAL
        StrictnessMode.TIMEOUT -> LynxEyesState.TIMEOUT
        StrictnessMode.DEEP_FOCUS -> LynxEyesState.DEEP_FOCUS
    }
    val phaseLabel = when {
        session.attempt != null -> "Assessment in progress"
        session.relockEndsAtElapsed != null -> "Mini relock"
        session.outcome != null -> "Mastered · lock active"
        else -> "Studying"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AmberContainer)
            .border(1.dp, FocusAmber, CardShape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LynxEyes(
            state = modeState,
            modifier = Modifier
                .width(40.dp)
                .height(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "${session.mode.title} · $phaseLabel",
                style = LynxText.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${session.chunk.label} · ${session.reviewerTitle}",
                style = LynxText.meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        SessionRemaining(session = session)
    }
}

@Composable
private fun SessionRemaining(session: StudySession) {
    val relockEnd = session.relockEndsAtElapsed
    val lockEnd = session.lockEndsAtElapsed
    when {
        relockEnd != null -> {
            val left by rememberMonotonicRemaining(relockEnd)
            Text(text = formatCountdown(left), style = LynxText.timerCompact, color = FocusAmber)
        }
        lockEnd != null -> {
            val left by rememberMonotonicRemaining(lockEnd)
            Text(text = formatCountdown(left), style = LynxText.timerCompact, color = FocusAmber)
        }
        else -> LynxPill(
            text = "Open",
            contentColor = TextSecondary,
            containerColor = GraphiteSlate,
            borderColor = null,
        )
    }
}

@Composable
private fun StatStrip(state: MainUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatTile(
            label = "Decks",
            value = state.reviewers.size.toString(),
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = "Mastered",
            value = "${state.masteredChunks}/${state.totalChunks}",
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = "Passes",
            value = "${state.emergencyPassesLeft}/${MockLynxLockData.MAX_EMERGENCY_PASSES}",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(ControlShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, ControlShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(text = label.uppercase(Locale.US), style = LynxText.overline)
        Spacer(Modifier.height(4.dp))
        Text(text = value, style = LynxText.statValue)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewerCard(
    reviewer: Reviewer,
    editingEnabled: Boolean,
    onChunkClick: (reviewerId: String, chunkIndex: Int) -> Unit,
    onEdit: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, CardShape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = reviewer.title, style = LynxText.title)
                Spacer(Modifier.height(4.dp))
                val chunkLabel = if (reviewer.chunks.size == 1) "1 chunk" else "${reviewer.chunks.size} chunks"
                Text(
                    text = "${reviewer.itemCount} terms · $chunkLabel · ${reviewer.masteredChunkCount} mastered",
                    style = LynxText.meta,
                )
            }
            if (editingEnabled) {
                LynxIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = "Edit ${reviewer.title}",
                    onClick = onEdit,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val progress = reviewer.masteredChunkCount.toFloat() / reviewer.chunks.size.coerceAtLeast(1)
        Box(
            Modifier.fillMaxWidth().height(4.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(BorderSubtle),
        ) {
            Box(
                Modifier.fillMaxWidth(progress).height(4.dp)
                    .background(com.lynxlock.app.ui.theme.FocusAmber),
            )
        }
        Spacer(Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            reviewer.chunks.forEach { chunk ->
                LynxChoiceChip(
                    label = "${chunk.label} · ${chunk.items.size} terms",
                    selected = chunk.mastered,
                    onClick = { onChunkClick(reviewer.id, chunk.index) },
                    leadingIcon = if (chunk.mastered) Icons.Rounded.Check else null,
                )
            }
        }
    }
}

/** The Home lynx steps through the eye states in the order of the brand GIF. */
@Composable
private fun HomeLynx() {
    var state by remember { mutableStateOf(LynxEyesState.NORMAL) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            state = LynxEyesState.entries[(state.ordinal + 1) % LynxEyesState.entries.size]
        }
    }
    LynxMark(modifier = Modifier.size(150.dp), state = state, eyesContentDescription = "LynxLock lynx")
}
