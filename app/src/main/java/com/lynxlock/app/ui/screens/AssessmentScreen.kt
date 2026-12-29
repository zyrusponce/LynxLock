package com.lynxlock.app.ui.screens

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.lynxlock.app.R
import com.lynxlock.app.data.QuizEngine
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
import com.lynxlock.app.ui.theme.CrimsonContainer
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.GreenContainer
import com.lynxlock.app.ui.theme.LynxMono
import com.lynxlock.app.ui.theme.LynxSans
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.SignalCrimson
import com.lynxlock.app.ui.theme.SignalGreen
import com.lynxlock.app.ui.theme.SurfaceElevated
import com.lynxlock.app.ui.theme.TextSecondary
import com.lynxlock.app.ui.theme.WarmIvory
import kotlinx.coroutines.delay

private const val BLANK_MARKER = "________"
private const val CORRECT_FEEDBACK_MS = 900L
private const val WRONG_FEEDBACK_MS = 2500L
private const val CORRECT_VIBRATION_MS = 60L
private const val WRONG_VIBRATION_MS = 450L

private enum class AnswerFeedback { CORRECT, WRONG }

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
    var feedback by rememberSaveable(attempt.peekCount, attempt.isRetest, question.id) {
        mutableStateOf<AnswerFeedback?>(null)
    }
    val haptics = LocalHapticFeedback.current
    val sounds = rememberAnswerSounds()
    val vibrator = rememberAnswerVibrator()

    val isMultipleChoice = question.mode == QuestionMode.SCENARIO_CHECK
    val canSubmit = feedback == null && if (isMultipleChoice) selectedChoice >= 0 else input.isNotBlank()
    val isLastQuestion = attempt.index + 1 >= attempt.total
    val glowColor = when (feedback) {
        AnswerFeedback.CORRECT -> SignalGreen
        AnswerFeedback.WRONG -> SignalCrimson
        null -> null
    }
    var lastGlowColor by remember { mutableStateOf(SignalGreen) }
    LaunchedEffect(glowColor) { if (glowColor != null) lastGlowColor = glowColor }
    val glowAlpha by animateFloatAsState(
        targetValue = if (glowColor != null) 1f else 0f,
        animationSpec = tween(durationMillis = if (glowColor != null) 120 else 260),
        label = "answerEdgeGlow",
    )

    fun applyOutcome(outcome: AnswerOutcome) {
        when (outcome) {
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

    fun submit() {
        if (!canSubmit) return
        val raw = input.trim()
        val choice = if (isMultipleChoice) selectedChoice else null
        val correct = QuizEngine.grade(question, raw, choice)
        feedback = if (correct) AnswerFeedback.CORRECT else AnswerFeedback.WRONG
        if (correct) {
            vibrator.vibrate(CORRECT_VIBRATION_MS)
            sounds.playCorrect()
        } else {
            vibrator.vibrate(WRONG_VIBRATION_MS)
            sounds.playWrong()
        }
    }

    // The saved feedback flag survives rotation, so the advance must resume from composition
    // instead of a cancelled coroutine scope.
    LaunchedEffect(feedback, question.id) {
        val current = feedback ?: return@LaunchedEffect
        delay(if (current == AnswerFeedback.CORRECT) CORRECT_FEEDBACK_MS else WRONG_FEEDBACK_MS)
        val raw = input.trim()
        val choice = if (isMultipleChoice) selectedChoice else null
        feedback = null
        applyOutcome(onSubmit(raw, choice))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .edgeFeedbackGlow(color = glowColor ?: lastGlowColor, alpha = glowAlpha)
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
                                enabled = feedback == null,
                                onClick = { if (feedback == null) selectedChoice = index },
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
                        enabled = feedback == null,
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
                        enabled = feedback == null,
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
            val currentFeedback = feedback
            if (currentFeedback != null) {
                AnswerFeedbackBanner(
                    feedback = currentFeedback,
                    isLastQuestion = isLastQuestion,
                    correctAnswer = question.expectedAnswer,
                )
            } else {
                LynxPrimaryButton(
                    text = "Submit Answer",
                    onClick = ::submit,
                    enabled = canSubmit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                LynxTextButton(
                    text = "Peek back at notes",
                    onClick = { if (feedback == null) showPeekDialog = true },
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
private fun AnswerFeedbackBanner(
    feedback: AnswerFeedback,
    isLastQuestion: Boolean,
    correctAnswer: String,
) {
    val correct = feedback == AnswerFeedback.CORRECT
    val accent = if (correct) SignalGreen else SignalCrimson
    val container = if (correct) GreenContainer else CrimsonContainer
    val label = when {
        correct && isLastQuestion -> "Correct — finishing assessment"
        correct -> "Correct — next item"
        isLastQuestion -> "Not quite — finishing assessment"
        else -> "Not quite — next item"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(ControlShape)
            .background(container)
            .border(1.dp, accent, ControlShape)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = if (correct) Modifier.fillMaxWidth() else Modifier,
            horizontalArrangement = if (correct) Arrangement.Center else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (correct) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = label, style = LynxText.label, color = accent)
        }
        if (!correct) {
            Spacer(Modifier.height(8.dp))
            Text(text = "Correct answer", style = LynxText.meta, color = TextSecondary)
            Spacer(Modifier.height(2.dp))
            Text(text = correctAnswer, style = LynxText.body, color = WarmIvory)
        }
    }
}

private fun Modifier.edgeFeedbackGlow(color: Color, alpha: Float): Modifier = drawWithContent {
    drawContent()
    if (alpha <= 0.01f) return@drawWithContent
    val edgeWidth = 3.dp.toPx()
    val glowDepth = 44.dp.toPx().coerceAtMost(size.minDimension / 3f)
    val glow = color.copy(alpha = 0.42f * alpha)
    val clear = color.copy(alpha = 0f)
    drawRect(
        brush = Brush.horizontalGradient(listOf(glow, clear), startX = 0f, endX = glowDepth),
        size = Size(glowDepth, size.height),
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(clear, glow), startX = size.width - glowDepth, endX = size.width),
        topLeft = Offset(size.width - glowDepth, 0f),
        size = Size(glowDepth, size.height),
    )
    drawRect(
        brush = Brush.verticalGradient(listOf(glow, clear), startY = 0f, endY = glowDepth),
        size = Size(size.width, glowDepth),
    )
    drawRect(
        brush = Brush.verticalGradient(listOf(clear, glow), startY = size.height - glowDepth, endY = size.height),
        topLeft = Offset(0f, size.height - glowDepth),
        size = Size(size.width, glowDepth),
    )
    val edge = color.copy(alpha = 0.9f * alpha)
    drawRect(edge, size = Size(size.width, edgeWidth))
    drawRect(edge, topLeft = Offset(0f, size.height - edgeWidth), size = Size(size.width, edgeWidth))
    drawRect(edge, size = Size(edgeWidth, size.height))
    drawRect(edge, topLeft = Offset(size.width - edgeWidth, 0f), size = Size(edgeWidth, size.height))
}

private class AnswerVibrator(private val vibrator: Vibrator?) {
    fun vibrate(durationMs: Long) {
        val device = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            device.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            device.vibrate(durationMs)
        }
    }
}

@Composable
private fun rememberAnswerVibrator(): AnswerVibrator {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        AnswerVibrator(vibrator?.takeIf { it.hasVibrator() })
    }
}

private class AnswerSounds(val playCorrect: () -> Unit, val playWrong: () -> Unit)

@Composable
private fun rememberAnswerSounds(): AnswerSounds {
    val context = LocalContext.current
    val soundPool = remember {
        SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
    }
    val correctId = remember(soundPool) { soundPool.load(context, R.raw.answer_correct, 1) }
    val wrongId = remember(soundPool) { soundPool.load(context, R.raw.answer_wrong, 1) }
    var loadedIds by remember { mutableStateOf(emptySet<Int>()) }
    DisposableEffect(soundPool) {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedIds = loadedIds + sampleId
        }
        onDispose {
            soundPool.setOnLoadCompleteListener(null)
            soundPool.release()
        }
    }
    return remember(soundPool, correctId, wrongId) {
        AnswerSounds(
            playCorrect = { if (correctId in loadedIds) soundPool.play(correctId, 1f, 1f, 1, 0, 1f) },
            playWrong = { if (wrongId in loadedIds) soundPool.play(wrongId, 1f, 1f, 1, 0, 1f) },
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
    enabled: Boolean,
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
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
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
