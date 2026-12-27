package com.lynxlock.app.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynxlock.app.data.ReviewerParser
import com.lynxlock.app.ui.components.LynxChoiceChip
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxSegmentedTabs
import com.lynxlock.app.ui.components.LynxTopBar
import com.lynxlock.app.ui.components.lynxTextFieldColors
import com.lynxlock.app.ui.model.CHUNK_SIZE_OPTIONS
import com.lynxlock.app.ui.model.Chunk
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

private const val PREVIEW_ID = "__preview__"

@Composable
fun ImportReviewerScreen(
    onBack: () -> Unit,
    onSaveReviewer: (title: String, rawText: String, chunkSize: Int) -> String?,
    onOpenSetup: (reviewerId: String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var rawText by rememberSaveable { mutableStateOf("") }
    var chunkSize by rememberSaveable { mutableIntStateOf(7) }
    var previewTab by rememberSaveable { mutableIntStateOf(0) }

    val items = remember(rawText) { ReviewerParser.parseItems(rawText, PREVIEW_ID) }
    val chunks = remember(items, chunkSize) { ReviewerParser.chunkItems(PREVIEW_ID, items, chunkSize) }
    val canSave = title.isNotBlank() && items.isNotEmpty()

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
            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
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
                Text(
                    text = "Add a title and at least one term pair to continue.",
                    style = LynxText.meta,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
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
