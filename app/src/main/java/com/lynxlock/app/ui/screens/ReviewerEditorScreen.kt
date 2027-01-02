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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.components.LynxCrimsonButton
import com.lynxlock.app.ui.components.LynxPill
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxSecondaryButton
import com.lynxlock.app.ui.components.LynxTextButton
import com.lynxlock.app.ui.components.LynxTopBar
import com.lynxlock.app.ui.components.MissingSessionScreen
import com.lynxlock.app.ui.components.lynxTextFieldColors
import com.lynxlock.app.ui.model.CardEdit
import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.CardShape
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.SurfaceElevated
import com.lynxlock.app.ui.theme.TextSecondary
import com.lynxlock.app.ui.theme.WarmIvory
import java.util.Locale

private val cardEditsSaver = listSaver<List<CardEdit>, String>(
    save = { cards -> cards.flatMap { listOf(it.itemId, it.term, it.definition) } },
    restore = { flat -> flat.chunked(3).map { CardEdit(it[0], it[1], it[2]) } },
)

@Composable
fun ReviewerEditorScreen(
    state: MainUiState,
    reviewerId: String,
    onBack: () -> Unit,
    onSave: (title: String, cards: List<CardEdit>, unmasterChunkIds: Set<String>) -> Boolean,
    onDelete: () -> Boolean,
    notify: (String) -> Unit,
) {
    val reviewer = state.reviewerById(reviewerId)
    if (reviewer == null) {
        MissingSessionScreen(
            message = "This reviewer is no longer saved on this device.",
            actionLabel = "Back to Home",
            onAction = onBack,
        )
        return
    }

    val originalCards = remember(reviewer.id) {
        reviewer.items.associate { it.id to (it.term to it.definition) }
    }
    val chunkOfItem = remember(reviewer.id) {
        reviewer.chunks.flatMap { chunk -> chunk.items.map { it.id to chunk.id } }.toMap()
    }
    var title by rememberSaveable(reviewer.id) { mutableStateOf(reviewer.title) }
    var cards by rememberSaveable(reviewer.id, stateSaver = cardEditsSaver) {
        mutableStateOf(
            reviewer.chunks.flatMap { chunk ->
                chunk.items.map { CardEdit(it.id, it.term, it.definition) }
            }
        )
    }
    var resetChunkIds by rememberSaveable(reviewer.id) { mutableStateOf(arrayListOf<String>()) }
    var showDeleteDialog by rememberSaveable(reviewer.id) { mutableStateOf(false) }

    fun toggleReset(chunkId: String) {
        resetChunkIds = ArrayList(resetChunkIds).also { list ->
            if (chunkId in list) list.remove(chunkId) else list.add(chunkId)
        }
    }

    fun updateCard(itemId: String, transform: (CardEdit) -> CardEdit) {
        cards = cards.map { card -> if (card.itemId == itemId) transform(card) else card }
    }

    val dirtyCardIds = cards.filter { card ->
        val original = originalCards[card.itemId]
        original == null || original.first != card.term.trim() || original.second != card.definition.trim()
    }.map { it.itemId }.toSet()
    val dirtyChunkIds = dirtyCardIds.mapNotNull { chunkOfItem[it] }.toSet()
    val hasBlankCard = cards.any { it.term.isBlank() || it.definition.isBlank() }
    val canSave = title.isNotBlank() && !hasBlankCard &&
        (title.trim() != reviewer.title || dirtyCardIds.isNotEmpty() || resetChunkIds.isNotEmpty())

    fun save() {
        val saved = onSave(title.trim(), cards, resetChunkIds.toSet())
        if (saved) {
            notify("Changes saved.")
            onBack()
        } else {
            notify("Could not save these changes.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        LynxTopBar(
            title = "Edit reviewer",
            subtitle = "Rename, fix cards, or reset a chunk.",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "title") {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = "Reviewer title", style = LynxText.meta) },
                    singleLine = true,
                    isError = title.isBlank(),
                    shape = ControlShape,
                    colors = lynxTextFieldColors(),
                    textStyle = LynxText.body,
                )
            }
            reviewer.chunks.forEach { chunk ->
                item(key = "chunk-${chunk.id}") {
                    ChunkEditorHeader(
                        chunk = chunk,
                        resetPending = chunk.id in resetChunkIds,
                        changed = chunk.id in dirtyChunkIds,
                        onToggleReset = { toggleReset(chunk.id) },
                    )
                }
                itemsIndexed(chunk.items, key = { _, item -> item.id }) { position, item ->
                    val card = cards.firstOrNull { it.itemId == item.id } ?: return@itemsIndexed
                    CardEditor(
                        number = position + 1,
                        card = card,
                        onTermChange = { next -> updateCard(item.id) { it.copy(term = next) } },
                        onDefinitionChange = { next -> updateCard(item.id) { it.copy(definition = next) } },
                    )
                }
            }
            item(key = "delete") {
                Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Text(text = "DELETE REVIEWER", style = LynxText.overline)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Removes this reviewer, its chunks, and all mastery progress from this phone. This cannot be undone.",
                        style = LynxText.meta,
                    )
                    Spacer(Modifier.height(10.dp))
                    LynxSecondaryButton(
                        text = "Delete reviewer",
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.fillMaxWidth(),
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
            val problem = when {
                title.isBlank() -> "Add a title before saving."
                hasBlankCard -> "Each card needs a term and a definition."
                else -> null
            }
            if (problem != null) {
                Text(text = problem, style = LynxText.meta, color = FocusAmber)
                Spacer(Modifier.height(8.dp))
            }
            LynxPrimaryButton(
                text = "Save changes",
                onClick = ::save,
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = SurfaceElevated,
            titleContentColor = WarmIvory,
            textContentColor = TextSecondary,
            shape = CardShape,
            title = { Text(text = "Delete this reviewer?", style = LynxText.headline) },
            text = {
                Text(
                    text = "\"${reviewer.title}\" and its ${reviewer.itemCount} cards will be removed, including mastery progress. This cannot be undone.",
                    style = LynxText.body,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                LynxCrimsonButton(
                    text = "Delete reviewer",
                    onClick = {
                        showDeleteDialog = false
                        if (onDelete()) {
                            notify("Reviewer deleted.")
                            onBack()
                        } else {
                            notify("Could not delete this reviewer.")
                        }
                    },
                )
            },
            dismissButton = {
                LynxTextButton(text = "Keep reviewer", onClick = { showDeleteDialog = false })
            },
        )
    }
}

@Composable
private fun ChunkEditorHeader(
    chunk: Chunk,
    resetPending: Boolean,
    changed: Boolean,
    onToggleReset: () -> Unit,
) {
    val willUnmaster = chunk.mastered && (resetPending || changed)
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = chunk.label.uppercase(Locale.US),
                style = LynxText.overline,
                color = FocusAmber,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (chunk.items.size == 1) "1 card" else "${chunk.items.size} cards",
                style = LynxText.meta,
            )
        }
        if (chunk.mastered) {
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (willUnmaster) {
                    LynxPill(
                        text = "Will be un-mastered",
                        contentColor = FocusAmber,
                        containerColor = AmberContainer,
                        borderColor = null,
                    )
                    if (resetPending && !changed) {
                        Spacer(Modifier.width(4.dp))
                        LynxTextButton(text = "Undo", onClick = onToggleReset)
                    }
                } else {
                    LynxPill(
                        text = "Mastered",
                        contentColor = FocusAmber,
                        containerColor = AmberContainer,
                        borderColor = null,
                    )
                    Spacer(Modifier.width(4.dp))
                    LynxTextButton(text = "Un-master chunk", onClick = onToggleReset)
                }
            }
        }
    }
}

@Composable
private fun CardEditor(
    number: Int,
    card: CardEdit,
    onTermChange: (String) -> Unit,
    onDefinitionChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, ControlShape)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = String.format(Locale.US, "%02d", number),
            style = LynxText.code.copy(color = FocusAmber),
            modifier = Modifier.padding(top = 18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            OutlinedTextField(
                value = card.term,
                onValueChange = onTermChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = "Term", style = LynxText.meta) },
                singleLine = true,
                isError = card.term.isBlank(),
                shape = ControlShape,
                colors = lynxTextFieldColors(),
                textStyle = LynxText.body,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = card.definition,
                onValueChange = onDefinitionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = "Definition", style = LynxText.meta) },
                minLines = 2,
                maxLines = 6,
                isError = card.definition.isBlank(),
                shape = ControlShape,
                colors = lynxTextFieldColors(),
                textStyle = LynxText.body,
            )
        }
    }
}
