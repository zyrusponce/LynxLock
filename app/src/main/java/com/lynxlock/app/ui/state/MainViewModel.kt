package com.lynxlock.app.ui.state

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import com.lynxlock.app.data.QuizEngine
import com.lynxlock.app.data.ReviewerJson
import com.lynxlock.app.data.ReviewerParser
import com.lynxlock.app.ui.model.AnswerOutcome
import com.lynxlock.app.ui.model.AssessmentAttempt
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.SessionOutcome
import com.lynxlock.app.ui.model.SetupDraft
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.model.StudySession
import com.lynxlock.app.ui.model.TIMEOUT_DURATION_OPTIONS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var customReviewerCounter = 0
    private var importCounter = 0

    private fun update(transform: (MainUiState) -> MainUiState) {
        _uiState.value = transform(_uiState.value)
    }

    // region Disclosure

    fun acceptDisclosure(consent: Boolean) = update {
        it.copy(disclosureAccepted = true, accessibilityConsent = consent)
    }

    // endregion

    // region Setup

    fun prepareSetup(reviewerId: String, chunkIndex: Int) {
        update { state ->
            val reviewer = state.reviewerById(reviewerId) ?: return@update state
            val chunk = reviewer.chunks.getOrNull(chunkIndex) ?: return@update state
            if (state.setup.reviewerId == reviewerId && state.setup.chunkId == chunk.id) return@update state
            state.copy(
                setup = SetupDraft(
                    reviewerId = reviewerId,
                    chunkId = chunk.id,
                    mode = StrictnessMode.NORMAL,
                    timeoutMinutes = 20,
                    blockedAppIds = state.defaultBlockedAppIds,
                )
            )
        }
    }

    fun selectStrictness(mode: StrictnessMode) = update {
        it.copy(setup = it.setup.copy(mode = mode))
    }

    fun selectTimeoutMinutes(minutes: Int) = update {
        if (minutes in TIMEOUT_DURATION_OPTIONS) it.copy(setup = it.setup.copy(timeoutMinutes = minutes)) else it
    }

    fun toggleDraftBlockedApp(appId: String) = update { state ->
        if (state.appById(appId)?.alwaysAllowed != false) return@update state
        val ids = state.setup.blockedAppIds
        state.copy(setup = state.setup.copy(blockedAppIds = if (appId in ids) ids - appId else ids + appId))
    }

    // endregion

    // region Study session

    fun startSession(): Boolean {
        val state = _uiState.value
        val draft = state.setup
        val pair = state.chunkById(draft.chunkId ?: return false) ?: return false
        val (reviewer, chunk) = pair
        val now = SystemClock.elapsedRealtime()
        val session = StudySession(
            reviewerId = reviewer.id,
            reviewerTitle = reviewer.title,
            chunkId = chunk.id,
            chunkIndex = chunk.index,
            chunk = chunk,
            mode = draft.mode,
            timeoutMinutes = draft.timeoutMinutes,
            startedAtElapsed = now,
            timeoutEndsAtElapsed = if (draft.mode == StrictnessMode.TIMEOUT) {
                now + draft.timeoutMinutes * 60_000L
            } else {
                null
            },
            blockedAppIds = draft.blockedAppIds,
        )
        update { it.copy(session = session) }
        return true
    }

    fun endSession() = update { it.copy(session = null) }

    // endregion

    // region Assessment

    fun startAssessment() {
        update { state ->
            val session = state.session ?: return@update state
            val counter = session.attemptCounter + 1
            val questions = QuizEngine.buildQuestions(
                items = session.chunk.items,
                chunkItems = session.chunk.items,
                seed = assessmentSeed(session.chunkId, counter),
            )
            state.copy(
                session = session.copy(
                    attempt = AssessmentAttempt(questions = questions, isRetest = false),
                    attemptCounter = counter,
                    relockEndsAtElapsed = null,
                    relockMissedItemIds = emptyList(),
                    firstAttemptCorrect = null,
                    firstAttemptTotal = null,
                    retestCorrect = 0,
                    retestTotal = 0,
                    outcome = null,
                )
            )
        }
    }

    /** Peek Back at Notes: the attempt restarts from item 1 with a reshuffled question order. */
    fun peekAndRestart() {
        update { state ->
            val session = state.session ?: return@update state
            val attempt = session.attempt ?: return@update state
            val counter = session.attemptCounter + 1
            val questions = QuizEngine.buildQuestions(
                items = session.chunk.items,
                chunkItems = session.chunk.items,
                seed = assessmentSeed(session.chunkId, counter),
            )
            state.copy(
                session = session.copy(
                    attempt = AssessmentAttempt(
                        questions = questions,
                        isRetest = false,
                        peekCount = attempt.peekCount + 1,
                    ),
                    attemptCounter = counter,
                )
            )
        }
    }

    fun submitAnswer(rawAnswer: String, selectedChoice: Int?): AnswerOutcome {
        val session = _uiState.value.session ?: return AnswerOutcome.NEXT_QUESTION
        val attempt = session.attempt ?: return AnswerOutcome.NEXT_QUESTION
        val question = attempt.currentQuestion ?: return AnswerOutcome.NEXT_QUESTION

        val correct = QuizEngine.grade(question, rawAnswer, selectedChoice)
        val results = attempt.results + (question.itemId to correct)
        val isLastQuestion = attempt.index + 1 >= attempt.total

        if (!isLastQuestion) {
            update { state ->
                val active = state.session ?: return@update state
                val activeAttempt = active.attempt ?: return@update state
                state.copy(
                    session = active.copy(
                        attempt = activeAttempt.copy(index = activeAttempt.index + 1, results = results)
                    )
                )
            }
            return AnswerOutcome.NEXT_QUESTION
        }

        val correctCount = results.values.count { it }
        val total = attempt.total
        val missed = attempt.questions.filter { results[it.itemId] == false }.map { it.itemId }
        val passing = QuizEngine.isPassing(correctCount, total)

        val updated = if (attempt.isRetest) {
            session.copy(
                attempt = null,
                retestCorrect = session.retestCorrect + correctCount,
                retestTotal = session.retestTotal + total,
            )
        } else {
            session.copy(
                attempt = null,
                firstAttemptCorrect = correctCount,
                firstAttemptTotal = total,
            )
        }

        return if (passing) {
            finishSession(updated)
            AnswerOutcome.PASSED
        } else {
            startRelock(updated, missed)
            AnswerOutcome.NEEDS_RELOCK
        }
    }

    fun startRetest() {
        update { state ->
            val session = state.session ?: return@update state
            val missed = session.relockMissedItemIds.toSet()
            if (missed.isEmpty()) return@update state
            val counter = session.attemptCounter + 1
            val items = session.chunk.items.filter { it.id in missed }
            val questions = QuizEngine.buildQuestions(
                items = items,
                chunkItems = session.chunk.items,
                seed = assessmentSeed(session.chunkId, counter) + 5,
            )
            state.copy(
                session = session.copy(
                    attempt = AssessmentAttempt(questions = questions, isRetest = true),
                    attemptCounter = counter,
                    relockEndsAtElapsed = null,
                )
            )
        }
    }

    private fun assessmentSeed(chunkId: String, counter: Int): Int = chunkId.hashCode() * 31 + counter * 97

    private fun startRelock(session: StudySession, missedItemIds: List<String>) {
        update {
            it.copy(
                session = session.copy(
                    relockMissedItemIds = missedItemIds,
                    relockEndsAtElapsed = SystemClock.elapsedRealtime() + RELOCK_DURATION_MS,
                )
            )
        }
    }

    private fun finishSession(session: StudySession) {
        val elapsedSeconds = ((SystemClock.elapsedRealtime() - session.startedAtElapsed) / 1000L).coerceAtLeast(0L)
        val reviewer = _uiState.value.reviewerById(session.reviewerId)
        val nextChunkId = reviewer?.chunks?.getOrNull(session.chunkIndex + 1)?.id
        val outcome = SessionOutcome(
            masteredCount = session.chunk.items.size,
            totalCount = session.chunk.items.size,
            firstAttemptCorrect = session.firstAttemptCorrect ?: 0,
            firstAttemptTotal = session.firstAttemptTotal ?: session.chunk.items.size,
            retestCorrect = session.retestCorrect,
            retestTotal = session.retestTotal,
            elapsedSeconds = elapsedSeconds,
            reviewerId = session.reviewerId,
            chunkIndex = session.chunkIndex,
            nextChunkId = nextChunkId,
        )
        update { state ->
            val reviewers = state.reviewers.map { current ->
                if (current.id != session.reviewerId) {
                    current
                } else {
                    current.copy(
                        chunks = current.chunks.map { chunk ->
                            if (chunk.id == session.chunkId) chunk.copy(mastered = true) else chunk
                        }
                    )
                }
            }
            state.copy(
                reviewers = reviewers,
                session = session.copy(
                    chunk = session.chunk.copy(mastered = true),
                    relockEndsAtElapsed = null,
                    relockMissedItemIds = emptyList(),
                    outcome = outcome,
                ),
            )
        }
    }

    /** Selects the next chunk of the just-completed reviewer and clears the session. */
    fun prepareNextChunk(): Boolean {
        val state = _uiState.value
        val outcome = state.session?.outcome ?: return false
        val reviewer = state.reviewerById(outcome.reviewerId) ?: return false
        val nextChunk = reviewer.chunks.getOrNull(outcome.chunkIndex + 1) ?: return false
        update {
            it.copy(
                session = null,
                setup = SetupDraft(
                    reviewerId = reviewer.id,
                    chunkId = nextChunk.id,
                    mode = StrictnessMode.NORMAL,
                    timeoutMinutes = 20,
                    blockedAppIds = it.defaultBlockedAppIds,
                ),
            )
        }
        return true
    }

    // endregion

    // region Reviewers

    fun saveReviewer(title: String, rawText: String, chunkSize: Int): String? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        customReviewerCounter += 1
        val reviewerId = "custom-$customReviewerCounter"
        val items = ReviewerParser.parseItems(rawText, reviewerId)
        if (items.isEmpty()) return null
        val reviewer = Reviewer(
            id = reviewerId,
            title = cleanTitle,
            chunkSize = chunkSize,
            items = items,
            chunks = ReviewerParser.chunkItems(reviewerId, items, chunkSize),
        )
        update { it.copy(reviewers = listOf(reviewer) + it.reviewers) }
        return reviewerId
    }

    /** Returns null on success, or a user-facing error message. */
    fun importReviewers(rawJson: String): String? {
        return try {
            importCounter += 1
            val imported = ReviewerJson.decode(rawJson, "imported-$importCounter")
            update { it.copy(reviewers = imported + it.reviewers) }
            null
        } catch (error: IllegalArgumentException) {
            error.message ?: "Could not import that JSON."
        }
    }

    fun toggleDefaultBlockedApp(appId: String) = update { state ->
        if (state.appById(appId)?.alwaysAllowed != false) return@update state
        val ids = state.defaultBlockedAppIds
        state.copy(defaultBlockedAppIds = if (appId in ids) ids - appId else ids + appId)
    }

    // endregion

    // region Intercept & emergency pass

    fun prepareInterceptPreview(): Boolean {
        val state = _uiState.value
        val blocked = state.installedApps.firstOrNull { it.id in state.defaultBlockedAppIds } ?: return false
        update { it.copy(interceptAppId = blocked.id) }
        return true
    }

    fun useEmergencyPass(): Boolean {
        val state = _uiState.value
        if (state.emergencyPassesLeft <= 0) return false
        update { it.copy(emergencyPassesLeft = it.emergencyPassesLeft - 1) }
        return true
    }

    // endregion

    companion object {
        const val RELOCK_DURATION_MS = 60_000L
    }
}
