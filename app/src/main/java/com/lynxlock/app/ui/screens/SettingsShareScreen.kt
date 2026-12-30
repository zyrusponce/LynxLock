package com.lynxlock.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lynxlock.app.data.MockLynxLockData
import com.lynxlock.app.data.share.ReviewerShareCodec
import com.lynxlock.app.ui.components.BlockedAppRow
import com.lynxlock.app.ui.components.LynxPill
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxSecondaryButton
import com.lynxlock.app.ui.components.LynxSegmentedTabs
import com.lynxlock.app.ui.components.LynxTextButton
import com.lynxlock.app.ui.components.LynxTopBar
import com.lynxlock.app.ui.components.lynxTextFieldColors
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.AshGray
import com.lynxlock.app.ui.theme.BorderStrong
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.CardShape
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ModalScrim
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.PillShape
import com.lynxlock.app.ui.theme.SurfaceElevated
import com.lynxlock.app.ui.theme.TextSecondary
import com.lynxlock.app.ui.theme.WarmIvory

private val SettingsRowShape = RoundedCornerShape(14.dp)

@Composable
fun SettingsShareScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onToggleDefaultApp: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onPreviewIntercept: () -> Boolean,
    onOpenIntercept: () -> Unit,
    onImportReviewers: (String) -> String?,
    notify: (String) -> Unit,
) {
    var sheetTab by rememberSaveable { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LynxTopBar(
            title = "Settings & Share",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "accessibility") {
                AccessibilityCard(
                    state = state,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenAppInfo = onOpenAppInfo,
                )
            }

            item(key = "blocklist-title") {
                SectionLabel(
                    title = "DEFAULT BLOCKLIST",
                    subtitle = "Used every time you start a new lock-in.",
                )
            }

            items(state.installedApps, key = { it.id }) { app ->
                BlockedAppRow(
                    app = app,
                    checked = app.id in state.defaultBlockedAppIds,
                    onCheckedChange = { onToggleDefaultApp(app.id) },
                    modifier = Modifier
                        .clip(SettingsRowShape)
                        .background(GraphiteSlate)
                        .border(1.dp, BorderSubtle, SettingsRowShape),
                )
            }

            item(key = "preview-intercept") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SettingsRowShape)
                        .background(GraphiteSlate)
                        .border(1.dp, BorderSubtle, SettingsRowShape)
                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(text = "Blocked-app intercept", style = LynxText.title)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "See the screen shown when a blocked app opens.",
                            style = LynxText.meta,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    LynxTextButton(
                        text = "Preview",
                        color = FocusAmber,
                        onClick = {
                            if (onPreviewIntercept()) {
                                onOpenIntercept()
                            } else {
                                notify("Select at least one app in the default blocklist first.")
                            }
                        },
                    )
                }
            }

            item(key = "safety-label") {
                Text(
                    text = "ALWAYS ALLOWED",
                    style = LynxText.overline,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            items(state.safetyApps, key = { it.id }) { app ->
                BlockedAppRow(
                    app = app,
                    checked = true,
                    onCheckedChange = {},
                    modifier = Modifier
                        .clip(SettingsRowShape)
                        .background(GraphiteSlate)
                        .border(1.dp, BorderSubtle, SettingsRowShape),
                )
            }

            item(key = "share-title") {
                SectionLabel(
                    title = "SHARE & BACKUP",
                    subtitle = "Send reviewers to a class group chat, or bring a classmate's file in.",
                )
            }

            item(key = "share-buttons") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LynxSecondaryButton(
                        text = "Export JSON",
                        onClick = { sheetTab = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    LynxSecondaryButton(
                        text = "Import JSON",
                        onClick = { sheetTab = 1 },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "emergency") {
                EmergencyPassCard(state)
            }

            item(key = "passes") {
                PassesCard()
            }
        }
    }

    if (sheetTab >= 0) {
        ShareSheet(
            initialTab = sheetTab,
            state = state,
            onImportReviewers = onImportReviewers,
            onDismiss = { sheetTab = -1 },
            notify = notify,
        )
    }
}

@Composable
private fun SectionLabel(
    title: String,
    subtitle: String,
) {
    Column(Modifier.padding(top = 10.dp)) {
        Text(text = title, style = LynxText.overline)
        Spacer(Modifier.height(4.dp))
        Text(text = subtitle, style = LynxText.meta)
    }
}

@Composable
private fun AccessibilityCard(
    state: MainUiState,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
) {
    val ready = state.accessibilityServiceEnabled
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, CardShape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (ready) FocusAmber else AshGray),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(text = "Accessibility service", style = LynxText.title)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when {
                        ready -> "Enabled in Android settings"
                        state.disclosureAccepted || state.accessibilityConsent -> "Disclosure accepted · not enabled yet"
                        else -> "Disclosure not accepted"
                    },
                    style = LynxText.meta,
                )
            }
            Spacer(Modifier.width(8.dp))
            LynxPill(
                text = if (ready) "Ready" else "Off",
                contentColor = if (ready) FocusAmber else TextSecondary,
                containerColor = if (ready) AmberContainer else SurfaceElevated,
                borderColor = null,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "LynxLock reads the open app's package name only and blocks the apps you choose. Phone and SMS always stay open.",
            style = LynxText.body,
            color = TextSecondary,
        )
        Spacer(Modifier.height(14.dp))
        LynxSecondaryButton(
            text = "Open accessibility settings",
            onClick = onOpenAccessibilitySettings,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!ready) {
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ControlShape)
                    .background(SurfaceElevated)
                    .border(1.dp, BorderSubtle, ControlShape)
                    .padding(14.dp),
            ) {
                Text(
                    text = "Restricted setting?",
                    style = LynxText.title,
                    color = FocusAmber,
                )
                Spacer(Modifier.height(8.dp))
                RestrictedSettingStep(
                    number = 1,
                    text = "Tap Open app info, open the menu at the top right, and choose Allow restricted settings.",
                )
                Spacer(Modifier.height(8.dp))
                RestrictedSettingStep(
                    number = 2,
                    text = "Come back here and turn on LynxLock under Accessibility.",
                )
                Spacer(Modifier.height(12.dp))
                LynxSecondaryButton(
                    text = "Open app info",
                    onClick = onOpenAppInfo,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun RestrictedSettingStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(AmberContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = number.toString(), style = LynxText.counter, color = FocusAmber)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = LynxText.body,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EmergencyPassCard(state: MainUiState) {
    val left = state.emergencyPassesLeft
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, CardShape)
            .padding(16.dp),
    ) {
        Text(text = "EMERGENCY PASS", style = LynxText.overline)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Weekly emergency exit",
                style = LynxText.title,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$left / ${MockLynxLockData.MAX_EMERGENCY_PASSES} left",
                style = LynxText.counter,
                color = if (left > 0) WarmIvory else TextSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${MockLynxLockData.EMERGENCY_PASS_RESET_LABEL}. Needs a 60-second wait and a 20-word reason.",
            style = LynxText.meta,
        )
    }
}

@Composable
private fun PassesCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, CardShape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "LYNXLOCK PASSES",
                style = LynxText.overline,
                modifier = Modifier.weight(1f),
            )
            LynxPill(
                text = "Not in this build",
                contentColor = TextSecondary,
                containerColor = SurfaceElevated,
                borderColor = null,
            )
        }
        Spacer(Modifier.height(12.dp))
        PassRow(
            title = "Exam-Week Pass",
            description = "7 days of unlimited lock-ins",
            price = "₱49–₱99",
        )
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BorderSubtle)
        )
        Spacer(Modifier.height(12.dp))
        PassRow(
            title = "Semester Pass",
            description = "5 months of unlimited lock-ins",
            price = "₱199",
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Pass purchases are not available in this preview build.",
            style = LynxText.meta,
        )
    }
}

@Composable
private fun PassRow(
    title: String,
    description: String,
    price: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = LynxText.title)
            Spacer(Modifier.height(2.dp))
            Text(text = description, style = LynxText.meta)
        }
        Spacer(Modifier.width(12.dp))
        Text(text = price, style = LynxText.counter, color = FocusAmber)
    }
}

@Composable
private fun ShareSheet(
    initialTab: Int,
    state: MainUiState,
    onImportReviewers: (String) -> String?,
    onDismiss: () -> Unit,
    notify: (String) -> Unit,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val exportJson = remember(state.reviewers) { ReviewerShareCodec.encodeReviewers(state.reviewers) }
    var importText by rememberSaveable { mutableStateOf("") }
    var importError by rememberSaveable { mutableStateOf<String?>(null) }
    var exportMessage by rememberSaveable { mutableStateOf<String?>(null) }

    fun shareJson() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "LynxLock reviewers")
            putExtra(Intent.EXTRA_TEXT, exportJson)
        }
        runCatching { context.startActivity(Intent.createChooser(send, "Share reviewer JSON")) }
            .onFailure { exportMessage = "No app is available to share the JSON on this device." }
    }

    fun copyJson() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard == null) {
            exportMessage = "Clipboard is not available on this device."
            return
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("LynxLock reviewers", exportJson))
        onDismiss()
        notify("Reviewer JSON copied to clipboard.")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ModalScrim)
                .imePadding()
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = SurfaceElevated,
                contentColor = WarmIvory,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(PillShape)
                                .background(BorderStrong)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 20.dp),
                    ) {
                        Text(text = "Share & backup", style = LynxText.headline)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Export every reviewer as JSON for your class group chat, or import a classmate's file.",
                            style = LynxText.meta,
                        )
                        Spacer(Modifier.height(14.dp))
                        LynxSegmentedTabs(
                            options = listOf("Export JSON", "Import JSON"),
                            selectedIndex = tab,
                            onSelect = {
                                tab = it
                                importError = null
                                exportMessage = null
                            },
                        )
                        Spacer(Modifier.height(14.dp))

                        if (tab == 0) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .clip(CardShape)
                                    .background(GraphiteSlate)
                                    .border(1.dp, BorderSubtle, CardShape)
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = exportJson,
                                    style = LynxText.code.copy(color = WarmIvory, lineHeight = 16.sp),
                                )
                            }
                            val message = exportMessage
                            if (message != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(text = message, style = LynxText.meta, color = FocusAmber)
                            }
                            Spacer(Modifier.height(14.dp))
                            LynxPrimaryButton(
                                text = "Share reviewer JSON",
                                onClick = ::shareJson,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            LynxSecondaryButton(
                                text = "Copy JSON",
                                onClick = ::copyJson,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            OutlinedTextField(
                                value = importText,
                                onValueChange = {
                                    importText = it
                                    importError = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(
                                        text = "{\"schemaVersion\":1,\"title\":\"NCM 112 — Fluids\",\"chunkSize\":7,\"chunks\":[{\"orderIndex\":0,\"items\":[{\"prompt\":\"…\",\"exactAnswer\":\"…\"}]}]}",
                                        style = LynxText.code.copy(fontSize = 12.sp, lineHeight = 18.sp),
                                    )
                                },
                                minLines = 4,
                                maxLines = 7,
                                shape = ControlShape,
                                colors = lynxTextFieldColors(),
                                textStyle = LynxText.code.copy(fontSize = 12.sp, lineHeight = 18.sp, color = WarmIvory),
                            )
                            val error = importError
                            if (error != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(text = error, style = LynxText.meta, color = FocusAmber)
                            }
                            Spacer(Modifier.height(10.dp))
                            LynxPrimaryButton(
                                text = "Import Reviewers",
                                onClick = {
                                    val problem = onImportReviewers(importText)
                                    if (problem == null) {
                                        onDismiss()
                                        notify("Reviewers imported.")
                                    } else {
                                        importError = problem
                                    }
                                },
                                enabled = importText.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
