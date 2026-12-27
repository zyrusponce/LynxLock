package com.lynxlock.app.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.components.LynxPill
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxProgressBar
import com.lynxlock.app.ui.components.LynxRadioMark
import com.lynxlock.app.ui.components.LynxTextButton
import com.lynxlock.app.ui.components.MissingSessionScreen
import com.lynxlock.app.ui.components.lynxTextFieldColors
import com.lynxlock.app.ui.model.AnswerOutcome
import com.lynxlock.app.ui.model.QuestionMode
import com.lynxlock.app.ui.model.QuizQuestion
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.BorderStrong
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.CardShape
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxMono
import com.lynxlock.app.ui.theme.LynxSans
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.SignalCrimson
import com.lynxlock.app.ui.theme.SurfaceElevated
import com.lynxlock.app.ui.theme.TextSecondary
import com.lynxlock.app.ui.theme.WarmIvory

private const val BLANK_MARKER = "________"

@Composable
fun AssessmentScreen(
    state: MainUiState,
    onSubmit: (String, Int?) -> AnswerOutcome,
    onPeekRestart: () -> Unit,
    onPassed: () -> Unit,
    onNeedsRelock: () -> Unit,
    onExitToHome: () -> Unit,
    notify: (String) -> Unit,
) {
    val session = state.session
    val attempt = session?.attempt
    val question = attempt?.currentQuestion
    if (session == null || attempt == null || question == null) {
        MissingSessionScreen(
            message = "No assessment is in progress.",
            actionLabel = "Back to Home",
            onAction = onExitToHome,
        )
        return
    }

    // Back is guarded. "Peek back at notes" is the only way to leave, and it restarts the attempt.
    BackHandler { notify("Complete the assessment to leave.") }

    var input by rememberSaveable(attempt.peekCount, attempt.isRetest, question.id) { mutableStateOf("") }
    var selectedChoice by rememberSaveable(attempt.peekCount, attempt.isRetest, question.id) { mutableIntStateOf(-1) }
    var showPeekDialog by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    val isMultipleChoice = question.mode == QuestionMode.SCENARIO_CHECK
    val canSubmit = if (isMultipleChoice) selectedChoice >= 0 else input.isNotBlank()
    val isLastQuestion = attempt.index + 1 >= attempt.total

    fun submit() {
        if (!canSubmit) return
        val choice = if (isMultipleChoice) selectedChoice else null
        when (onSubmit(input.trim(), choice)) {
            AnswerOutcome.NEXT_QUESTION -> Unit
            AnswerOutcome.PASSED -> {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPassed()
            }
            AnswerOutcome.NEEDS_RELOCK -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onNeedsRelock()
            }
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
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (attempt.isRetest) "Re-test" else "Closed-book assessment",
                    style = LynxText.title,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "${attempt.index + 1} / ${attempt.total}",
                    style = LynxText.counter,
                )
            }
            Spacer(Modifier.height(10.dp))
            LynxProgressBar(progress = attempt.index.toFloat() / attempt.total.toFloat())
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LynxPill(
                    text = question.mode.label,
                    contentColor = FocusAmber,
                    containerColor = AmberContainer,
                    borderColor = null,
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Item ${question.itemNumber} · ${session.chunk.label}",
                    style = LynxText.meta,
                    maxLines = 1,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 16.dp),
        ) {
            PromptCard(question)
            Spacer(Modifier.height(16.dp))
            when (question.mode) {
                QuestionMode.SCENARIO_CHECK -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        question.choices.forEachIndexed { index, choice ->
                            ChoiceRow(
                                text = choice,
                                selected = selectedChoice == index,
                                onClick = { selectedChoice = index },
                            )
                        }
                    }
                }

                QuestionMode.VERBATIM_MATCH -> {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "Type the definition from memory…",
                                style = LynxText.body,
                                color = TextSecondary,
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = ControlShape,
                        colors = lynxTextFieldColors(),
                        textStyle = LynxText.body,
                    )
                }

                QuestionMode.FILL_IN_THE_BLANK -> {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "Type the missing term",
                                style = LynxText.body,
                                color = TextSecondary,
                            )
                        },
                        singleLine = true,
                        shape = ControlShape,
                        colors = lynxTextFieldColors(),
                        textStyle = LynxText.body,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 4.dp),
        ) {
            LynxPrimaryButton(
                text = "Submit Answer",
                onClick = ::submit,
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                LynxTextButton(
                    text = "Peek back at notes",
                    onClick = { showPeekDialog = true },
                )
            }
        }
    }

    if (showPeekDialog) {
        AlertDialog(
            onDismissRequest = { showPeekDialog = false },
            containerColor = SurfaceElevated,
            shape = CardShape,
            titleContentColor = WarmIvory,
            textContentColor = TextSecondary,
            title = {
                Text(text = "Peek at your notes?", style = LynxText.title)
            },
            text = {
                Text(
                    text = "This attempt restarts from item 1 with a new question order. Your ${com.lynxlock.app.ui.model.PASSING_PERCENT}% unlock gate does not change.",
                    style = LynxText.body,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPeekDialog = false
                        onPeekRestart()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = SignalCrimson),
                ) {
                    Text(text = "Reshuffle & restart", style = LynxText.label)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPeekDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = TextSecondary),
                ) {
                    Text(text = "Keep answering", style = LynxText.label)
                }
            },
        )
    }
}

@Composable
private fun PromptCard(question: QuizQuestion) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, CardShape)
            .padding(18.dp),
    ) {
        when (question.mode) {
            QuestionMode.VERBATIM_MATCH -> {
                Text(text = "DEFINE FROM MEMORY", style = LynxText.overline, color = FocusAmber)
                Spacer(Modifier.height(10.dp))
                Text(text = question.prompt, style = LynxText.headline)
                Spacer(Modifier.height(8.dp))
                Text(text = question.helper, style = LynxText.body, color = TextSecondary)
            }

            QuestionMode.FILL_IN_THE_BLANK -> {
                Text(text = "RECALL THE TERM", style = LynxText.overline, color = FocusAmber)
                Spacer(Modifier.height(10.dp))
                Text(text = blankHighlighted(question.prompt), style = LynxText.reviewerBody)
                Spacer(Modifier.height(8.dp))
                Text(text = question.helper, style = LynxText.meta)
            }

            QuestionMode.SCENARIO_CHECK -> {
                Text(text = "READ THE SCENARIO", style = LynxText.overline, color = FocusAmber)
                Spacer(Modifier.height(10.dp))
                Text(text = question.prompt, style = LynxText.title)
                Spacer(Modifier.height(8.dp))
                Text(text = "“${question.helper}”", style = LynxText.reviewerBody)
            }
        }
    }
}

@Composable
private fun blankHighlighted(text: String): AnnotatedString {
    val parts = text.split(BLANK_MARKER)
    return buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            append(part)
            if (index < parts.lastIndex) {
                withStyle(
                    SpanStyle(
                        color = FocusAmber,
                        fontFamily = LynxMono,
                        fontWeight = FontWeight.SemiBold,
                    )
                ) {
                    append("______")
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(ControlShape)
            .background(if (selected) AmberContainer else GraphiteSlate)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) FocusAmber else BorderStrong,
                shape = ControlShape,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LynxRadioMark(selected = selected)
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = LynxText.reviewerBody.copy(fontFamily = LynxSans),
            color = WarmIvory,
            modifier = Modifier.weight(1f),
        )
    }
}
