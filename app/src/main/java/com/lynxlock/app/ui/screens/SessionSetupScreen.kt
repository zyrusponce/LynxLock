package com.lynxlock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.components.BlockedAppRow
import com.lynxlock.app.ui.components.LynxChoiceChip
import com.lynxlock.app.ui.components.LynxMark
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxTextButton
import com.lynxlock.app.ui.components.LynxTopBar
import com.lynxlock.app.ui.components.StrictnessModeCard
import com.lynxlock.app.ui.components.lynxTextFieldColors
import com.lynxlock.app.ui.model.AppCategory
import com.lynxlock.app.ui.model.LOCK_DURATION_OPTIONS
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.model.formatLockDuration
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.CardShape
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.SignalCrimson
import com.lynxlock.app.ui.theme.SignalGreen
import com.lynxlock.app.ui.theme.TextSecondary

@Composable
private fun LockHealthCard(
    accessibilityEnabled: Boolean,
    notificationsEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
) {
    val hasProblem = !accessibilityEnabled || !notificationsEnabled
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(GraphiteSlate)
            .border(1.dp, if (hasProblem) SignalCrimson else BorderSubtle, CardShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(text = "LOCK HEALTH CHECK", style = LynxText.overline)
        Spacer(Modifier.height(8.dp))
        HealthRow(
            label = "Accessibility service",
            ready = accessibilityEnabled,
            readyText = "On",
            offText = "Off",
            onFix = onOpenAccessibilitySettings,
        )
        Spacer(Modifier.height(4.dp))
        HealthRow(
            label = "Notifications",
            ready = notificationsEnabled,
            readyText = "Allowed",
            offText = "Not allowed",
            onFix = onOpenNotificationSettings,
        )
    }
}

private fun lockHealthWarnings(
    accessibilityEnabled: Boolean,
    notificationsEnabled: Boolean,
): List<String> = buildList {
    if (!accessibilityEnabled) add("Accessibility is off. Apps will not be blocked.")
    if (!notificationsEnabled) add("Notifications are not allowed. The lock timer notice stays hidden.")
}

@Composable
private fun HealthRow(
    label: String,
    ready: Boolean,
    readyText: String,
    offText: String,
    onFix: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (ready) SignalGreen else SignalCrimson),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = label, style = LynxText.meta, modifier = Modifier.weight(1f))
        if (ready) {
            Text(text = readyText, style = LynxText.meta, color = SignalGreen)
        } else {
            Text(text = offText, style = LynxText.meta, color = SignalCrimson)
            Spacer(Modifier.width(4.dp))
            LynxTextButton(text = "Fix", color = FocusAmber, onClick = onFix)
        }
    }
}

private val BlocklistRowShape = RoundedCornerShape(14.dp)

private val StrictnessMode.eyesState: LynxEyesState
    get() = when (this) {
        StrictnessMode.NORMAL -> LynxEyesState.NORMAL
        StrictnessMode.TIMEOUT -> LynxEyesState.TIMEOUT
        StrictnessMode.DEEP_FOCUS -> LynxEyesState.DEEP_FOCUS
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionSetupScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSelectMode: (StrictnessMode) -> Unit,
    onSelectLockMinutes: (Int) -> Unit,
    onToggleApp: (String) -> Unit,
    onSetAppsBlocked: (Set<String>, Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onStart: () -> Boolean,
    onStarted: () -> Unit,
    notify: (String) -> Unit,
) {
    val draft = state.setup
    val reviewer = draft.reviewerId?.let { state.reviewerById(it) }
    val chunk = reviewer?.chunks?.firstOrNull { it.id == draft.chunkId }
    val haptics = LocalHapticFeedback.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(AppCategory.ALL) }
    val filteredApps = remember(state.installedApps, searchQuery, category) {
        val query = searchQuery.trim()
        state.installedApps.filter { app ->
            (category == AppCategory.ALL || app.packageName in category.packages) &&
                (query.isEmpty() || app.name.contains(query, ignoreCase = true))
        }
    }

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

            if (draft.mode != StrictnessMode.NORMAL) {
                item(key = "health-check") {
                    LockHealthCard(
                        accessibilityEnabled = state.accessibilityServiceEnabled,
                        notificationsEnabled = state.notificationsEnabled,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                    )
                }
            }

            item(key = "mode-preview") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(GraphiteSlate)
                        .border(1.dp, BorderSubtle, CardShape)
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LynxMark(
                        modifier = Modifier.size(88.dp),
                        state = draft.mode.eyesState,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(text = draft.mode.title, style = LynxText.title)
                }
            }

            item(key = "strictness-label") {
                Text(
                    text = "CHOOSE A MODE",
                    style = LynxText.overline,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            items(StrictnessMode.entries, key = { it.name }) { mode ->
                val showDurationChips = mode != StrictnessMode.NORMAL && draft.mode == mode
                StrictnessModeCard(
                    mode = mode,
                    selected = draft.mode == mode,
                    onClick = { onSelectMode(mode) },
                    content = if (showDurationChips) {
                        {
                            Column {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LOCK_DURATION_OPTIONS.forEach { minutes ->
                                        LynxChoiceChip(
                                            label = formatLockDuration(minutes),
                                            selected = draft.lockMinutes == minutes,
                                            onClick = { onSelectLockMinutes(minutes) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (mode == StrictnessMode.TIMEOUT) {
                                        "Apps unlock when the timer hits 00:00. You can end the cooldown early."
                                    } else {
                                        "Apps stay locked until the timer hits 00:00. No early exit or snooze."
                                    },
                                    style = LynxText.meta,
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }

            if (draft.mode == StrictnessMode.NORMAL) {
                item(key = "normal-note") {
                    Text(
                        text = "Normal Mode blocks nothing. Every app stays open and you can leave at any time.",
                        style = LynxText.meta,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                item(key = "blocklist-label") {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text(text = "BLOCK DURING LOCK-IN", style = LynxText.overline)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Choose the apps that lock while the timer runs. Phone and SMS always stay open.",
                            style = LynxText.meta,
                        )
                    }
                }

                item(key = "app-picker-controls") {
                    Column(Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(text = "Search apps", style = LynxText.body, color = TextSecondary)
                            },
                            singleLine = true,
                            shape = ControlShape,
                            colors = lynxTextFieldColors(),
                            textStyle = LynxText.body,
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppCategory.entries.forEach { option ->
                                LynxChoiceChip(
                                    label = option.label,
                                    selected = category == option,
                                    onClick = { category = option },
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (filteredApps.size == 1) "1 app shown" else "${filteredApps.size} apps shown",
                                style = LynxText.meta,
                                modifier = Modifier.weight(1f),
                            )
                            val allShownBlocked = filteredApps.isNotEmpty() &&
                                filteredApps.all { it.id in draft.blockedAppIds }
                            LynxTextButton(
                                text = if (allShownBlocked) "Clear shown" else "Select all",
                                color = FocusAmber,
                                enabled = filteredApps.isNotEmpty(),
                                onClick = {
                                    onSetAppsBlocked(
                                        filteredApps.map { it.id }.toSet(),
                                        !allShownBlocked,
                                    )
                                },
                            )
                        }
                    }
                }

                if (filteredApps.isEmpty()) {
                    item(key = "app-picker-empty") {
                        Text(
                            text = "No installed apps match this search.",
                            style = LynxText.meta,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                } else {
                    items(filteredApps, key = { it.id }) { app ->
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
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        ) {
            if (draft.mode != StrictnessMode.NORMAL) {
                lockHealthWarnings(
                    state.accessibilityServiceEnabled,
                    state.notificationsEnabled,
                ).forEach { message ->
                    Text(
                        text = message,
                        style = LynxText.meta,
                        color = SignalCrimson,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }
            val summary = buildString {
                append(draft.mode.title)
                if (draft.mode != StrictnessMode.NORMAL) append(" · ${formatLockDuration(draft.lockMinutes)}")
                append(" · ")
                append(
                    when {
                        draft.mode == StrictnessMode.NORMAL -> "no apps blocked"
                        blockedCount == 0 -> "no distracting apps blocked"
                        else -> "$blockedCount apps blocked"
                    }
                )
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
