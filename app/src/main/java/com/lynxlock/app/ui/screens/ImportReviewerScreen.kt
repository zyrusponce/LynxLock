package com.lynxlock.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynxlock.app.data.ReviewerParser
import com.lynxlock.app.data.importer.DocumentImportRules
import com.lynxlock.app.data.importer.ImportProgress
import com.lynxlock.app.data.remote.ai.AI_MAX_RAW_TEXT_CHARS
import com.lynxlock.app.data.remote.ai.AI_MIN_RAW_TEXT_CHARS
import com.lynxlock.app.data.remote.ai.cardCount
import com.lynxlock.app.data.remote.ai.toEditableText
import com.lynxlock.app.ui.components.LynxChoiceChip
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxProgressBar
import com.lynxlock.app.ui.components.LynxSecondaryButton
import com.lynxlock.app.ui.components.LynxSegmentedTabs
import com.lynxlock.app.ui.components.LynxTextButton
import com.lynxlock.app.ui.components.LynxTopBar
import com.lynxlock.app.ui.components.lynxTextFieldColors
import com.lynxlock.app.ui.model.CHUNK_SIZE_OPTIONS
import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.CardShape
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.TextSecondary
import com.lynxlock.app.ui.theme.WarmIvory
import kotlinx.coroutines.delay
import java.util.Locale

private const val PREVIEW_ID = "__preview__"

private val IMPORT_PICKER_MIME_TYPES = arrayOf(
    DocumentImportRules.MIME_PDF,
    DocumentImportRules.MIME_DOCX,
    DocumentImportRules.MIME_PPTX,
    DocumentImportRules.MIME_TXT,
    DocumentImportRules.MIME_MARKDOWN,
    DocumentImportRules.MIME_MARKDOWN_ALT,
    DocumentImportRules.MIME_JPEG,
    DocumentImportRules.MIME_PNG,
    DocumentImportRules.MIME_WEBP,
    DocumentImportRules.MIME_LEGACY_DOC,
    DocumentImportRules.MIME_LEGACY_PPT,
)

@Composable
fun ImportReviewerScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSaveReviewer: (title: String, rawText: String, chunkSize: Int) -> String?,
    onOpenSetup: (reviewerId: String) -> Unit,
    onImportFile: (Uri) -> Unit,
    onAiImport: (String) -> Unit,
    onConsumeAiExtractedDeck: () -> Unit,
    onClearAiImportError: () -> Unit,
    onCancelImport: () -> Unit,
    onConsumeImportedDocument: () -> Unit,
    onClearImportError: () -> Unit,
    notify: (String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var rawText by rememberSaveable { mutableStateOf("") }
    var chunkSize by rememberSaveable { mutableIntStateOf(7) }
    var previewTab by rememberSaveable { mutableIntStateOf(0) }
    // Text that came from an AI result. Edits on it never trigger another AI run.
    var aiOutputText by rememberSaveable { mutableStateOf("") }
    var aiFailedText by rememberSaveable { mutableStateOf("") }
    var autoAiPending by rememberSaveable { mutableStateOf(false) }

    fun canUseAi(text: String): Boolean {
        val length = text.trim().length
        return length in AI_MIN_RAW_TEXT_CHARS..AI_MAX_RAW_TEXT_CHARS
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportFile(uri)
    }
    val importInProgress = state.importProgress != ImportProgress.Idle
    val importedDocument = state.importedDocument
    LaunchedEffect(importedDocument) {
        if (importedDocument != null) {
            rawText = importedDocument.text
            if (title.isBlank()) title = importedDocument.suggestedTitle
            aiOutputText = ""
            aiFailedText = ""
            autoAiPending = canUseAi(importedDocument.text)
            val pages = if (importedDocument.pageCount == 1) "1 page" else "${importedDocument.pageCount} pages"
            notify(
                if (importedDocument.usedOcr) {
                    "Read $pages with on-device OCR. Check the text for typos before saving."
                } else {
                    "Imported $pages. Check the text before saving."
                }
            )
            onConsumeImportedDocument()
        }
    }
    val importError = state.importError
    LaunchedEffect(importError) {
        if (importError != null) {
            notify(importError)
            onClearImportError()
        }
    }
    val aiExtractedDeck = state.aiExtractedDeck
    LaunchedEffect(aiExtractedDeck) {
        if (aiExtractedDeck != null) {
            val deckText = aiExtractedDeck.toEditableText()
            if (title.isBlank()) title = aiExtractedDeck.title.trim()
            rawText = deckText
            aiOutputText = deckText
            aiFailedText = ""
            autoAiPending = false
            previewTab = 0
            val cards = aiExtractedDeck.cardCount
            val chunkCount = aiExtractedDeck.chunks.size
            notify("AI built $cards cards in $chunkCount chunks. Review and edit before saving.")
            onConsumeAiExtractedDeck()
        }
    }
    val aiImportError = state.aiImportError
    LaunchedEffect(aiImportError) {
        if (aiImportError != null) {
            notify(aiImportError)
            aiFailedText = rawText
            onClearAiImportError()
        }
    }
    // Builds cards with AI after an import or paste, as soon as the phone is online.
    LaunchedEffect(autoAiPending, rawText, state.isOnline, importInProgress, state.aiImportInProgress) {
        if (!autoAiPending) return@LaunchedEffect
        if (!state.isOnline || importInProgress || state.aiImportInProgress) return@LaunchedEffect
        if (!canUseAi(rawText) || rawText == aiOutputText) {
            autoAiPending = false
            return@LaunchedEffect
        }
        delay(350)
        autoAiPending = false
        aiFailedText = ""
        onAiImport(rawText)
    }

    val items = remember(rawText) { ReviewerParser.parseItems(rawText, PREVIEW_ID) }
    val chunks = remember(items, chunkSize) { ReviewerParser.chunkItems(PREVIEW_ID, items, chunkSize) }
    val canSave = !importInProgress && !state.aiImportInProgress && title.isNotBlank() && items.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        LynxTopBar(
            title = "Feed the Lynx",
            subtitle = "Paste your reviewer word for word.",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = "Reviewer title, e.g. NCM 112 — Fluid and Electrolytes",
                        style = LynxText.body,
                        color = TextSecondary,
                    )
                },
                singleLine = true,
                shape = ControlShape,
                colors = lynxTextFieldColors(),
                textStyle = LynxText.body,
            )
            Spacer(Modifier.height(12.dp))
            LynxSecondaryButton(
                text = if (importInProgress) "Importing file…" else "Import from file",
                onClick = { if (!importInProgress) launcher.launch(IMPORT_PICKER_MIME_TYPES) },
                enabled = !importInProgress,
                leadingIcon = Icons.Rounded.FileOpen,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "PDF, DOCX, PPTX, TXT, MD, JPG, PNG, or WebP. Files stay on this phone.",
                style = LynxText.meta,
            )
            val progressLabel = state.importProgress.label()
            if (progressLabel != null) {
                Spacer(Modifier.height(10.dp))
                ImportProgressRow(
                    label = progressLabel,
                    progress = state.importProgress,
                    onCancel = onCancelImport,
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = rawText,
                enabled = !state.aiImportInProgress,
                onValueChange = { next ->
                    val pasted = next.length - rawText.length >= AI_MIN_RAW_TEXT_CHARS
                    rawText = next
                    if (next.isBlank()) {
                        aiOutputText = ""
                        autoAiPending = false
                        aiFailedText = ""
                    } else if (pasted && next != aiOutputText && canUseAi(next)) {
                        aiFailedText = ""
                        autoAiPending = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = "INNER JOIN - Returns only the rows where the join condition matches in both tables.\nLEFT JOIN: Returns every row from the left table, plus matching rows from the right table.",
                        style = LynxText.body,
                        color = TextSecondary,
                    )
                },
                minLines = 8,
                maxLines = 12,
                shape = ControlShape,
                colors = lynxTextFieldColors(),
                textStyle = LynxText.body,
            )
            Spacer(Modifier.height(8.dp))
            val helperText = when {
                rawText.isBlank() ->
                    "One pair per line: Term - Definition, Term: Definition, or term and definition on separate lines."
                items.isEmpty() ->
                    "No term pairs found yet. Use 'Term - Definition', 'Term: Definition', or two lines per term."
                else ->
                    "${items.size} terms detected. Every word stays exactly as you pasted it."
            }
            Text(
                text = helperText,
                style = LynxText.meta,
                color = if (rawText.isNotBlank() && items.isEmpty()) FocusAmber else TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            val tooLongForAi = rawText.trim().length > AI_MAX_RAW_TEXT_CHARS
            val aiFailed = aiFailedText.isNotBlank() && aiFailedText == rawText
            AiStatusBlock(
                rawTextBlank = rawText.isBlank(),
                isOnline = state.isOnline,
                inProgress = state.aiImportInProgress,
                tooLong = tooLongForAi,
                failed = aiFailed,
                canRunManual = state.isOnline && !state.aiImportInProgress &&
                    !importInProgress && !autoAiPending &&
                    canUseAi(rawText) && rawText != aiOutputText,
                onRunAi = {
                    aiFailedText = ""
                    autoAiPending = true
                },
            )

            Spacer(Modifier.height(22.dp))
            Text(text = "CHUNK SIZE", style = LynxText.overline)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CHUNK_SIZE_OPTIONS.forEach { size ->
                    LynxChoiceChip(
                        label = "$size items",
                        selected = chunkSize == size,
                        onClick = { chunkSize = size },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Splits this reviewer into chunks of $chunkSize items. Smaller chunks make shorter lock-ins.",
                style = LynxText.meta,
            )

            Spacer(Modifier.height(22.dp))
            LynxSegmentedTabs(
                options = listOf("Chunks", "Raw"),
                selectedIndex = previewTab,
                onSelect = { previewTab = it },
            )
            Spacer(Modifier.height(12.dp))
            if (previewTab == 0) {
                if (chunks.isEmpty()) {
                    PreviewBox {
                        Text(
                            text = "Your parsed chunks will show here, word for word. Nothing is rewritten or summarized.",
                            style = LynxText.body,
                            color = TextSecondary,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        chunks.forEach { chunk ->
                            ChunkPreview(chunk = chunk, chunkSize = chunkSize)
                        }
                    }
                }
            } else {
                PreviewBox {
                    if (rawText.isBlank()) {
                        Text(
                            text = "Pasted text appears here unchanged.",
                            style = LynxText.body,
                            color = TextSecondary,
                        )
                    } else {
                        Text(
                            text = rawText,
                            style = LynxText.code.copy(fontSize = 12.sp, lineHeight = 18.sp, color = WarmIvory),
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        ) {
            if (!canSave) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.padding(bottom = 8.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Title" to title.isNotBlank(), "1+ pair" to items.isNotEmpty()).forEach { (label, done) ->
                        com.lynxlock.app.ui.components.LynxPill(
                            text = (if (done) "✓ " else "○ ") + label,
                            contentColor = if (done) com.lynxlock.app.ui.theme.FocusAmber else TextSecondary,
                            containerColor = if (done) com.lynxlock.app.ui.theme.AmberContainer else com.lynxlock.app.ui.theme.SurfaceElevated,
                            borderColor = null,
                        )
                    }
                }
            }
            LynxPrimaryButton(
                text = "Save & Setup Lock-In",
                onClick = {
                    val reviewerId = onSaveReviewer(title, rawText, chunkSize)
                    if (reviewerId != null) onOpenSetup(reviewerId)
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AiStatusBlock(
    rawTextBlank: Boolean,
    isOnline: Boolean,
    inProgress: Boolean,
    tooLong: Boolean,
    failed: Boolean,
    canRunManual: Boolean,
    onRunAi: () -> Unit,
) {
    if (inProgress) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = FocusAmber,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = "Building cards with AI…", style = LynxText.meta, color = WarmIvory)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
            color = FocusAmber,
            trackColor = BorderSubtle,
        )
        return
    }
    val note = when {
        rawTextBlank -> if (isOnline) {
            "Paste notes or import a file. AI builds the cards automatically."
        } else {
            "Paste notes or import a file. AI needs internet; offline notes stay word-for-word."
        }
        tooLong -> "Notes are over 14,000 characters. They stay word-for-word without AI."
        !isOnline -> "Internet needed for AI import. Your notes stay word-for-word until you go online."
        failed -> "AI could not build cards. Your notes are unchanged and still work word-for-word."
        else -> "AI builds cards from your notes automatically. Study stays offline after saving."
    }
    val warn = !rawTextBlank && (tooLong || !isOnline || failed)
    Text(
        text = note,
        style = LynxText.meta,
        color = if (warn) FocusAmber else TextSecondary,
    )
    if (canRunManual) {
        LynxTextButton(
            text = if (failed) "Try AI again" else "Build cards with AI",
            color = FocusAmber,
            onClick = onRunAi,
        )
    }
}

private fun ImportProgress.label(): String? = when (this) {
    ImportProgress.Idle -> null
    is ImportProgress.ReadingFile -> "Reading file…"
    is ImportProgress.ScanningPage -> "Scanning page $page of $totalPages…"
    ImportProgress.CleaningText -> "Cleaning text…"
}

@Composable
private fun ImportProgressRow(
    label: String,
    progress: ImportProgress,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, ControlShape)
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = LynxText.meta,
                color = WarmIvory,
                modifier = Modifier.weight(1f),
            )
            LynxTextButton(text = "Cancel", onClick = onCancel)
        }
        val fraction = when (progress) {
            is ImportProgress.ScanningPage -> if (progress.totalPages > 0) {
                progress.page.toFloat() / progress.totalPages
            } else {
                null
            }
            else -> null
        }
        if (fraction != null) {
            LynxProgressBar(progress = fraction)
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = FocusAmber,
                trackColor = BorderSubtle,
            )
        }
    }
}

@Composable
private fun PreviewBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, CardShape)
            .padding(16.dp),
    ) {
        content()
    }
}

@Composable
private fun ChunkPreview(
    chunk: Chunk,
    chunkSize: Int,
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
            Text(
                text = chunk.label.uppercase(Locale.US),
                style = LynxText.overline,
                color = FocusAmber,
                modifier = Modifier.weight(1f),
            )
            Text(text = "${chunk.items.size} items", style = LynxText.meta)
        }
        chunk.items.forEachIndexed { position, item ->
            Spacer(Modifier.height(14.dp))
            val number = chunk.index * chunkSize + position + 1
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = String.format(Locale.US, "%02d", number),
                    style = LynxText.code.copy(fontWeight = FontWeight.SemiBold, color = FocusAmber),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(text = item.term, style = LynxText.title)
                    Spacer(Modifier.height(3.dp))
                    Text(text = item.definition, style = LynxText.body, color = TextSecondary)
                }
            }
        }
    }
}
