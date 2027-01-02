package com.lynxlock.app.ui.state

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lynxlock.app.LynxLockApplication
import com.lynxlock.app.data.MockLynxLockData
import com.lynxlock.app.data.QuizEngine
import com.lynxlock.app.data.datastore.PersistedLockState
import com.lynxlock.app.data.importer.LynxResult
import com.lynxlock.app.data.remote.ai.AiDeckResult
import com.lynxlock.app.data.remote.ai.ExtractedDeckDto
import com.lynxlock.app.data.remote.ai.toEditableText
import com.lynxlock.app.data.share.ReviewerShareCodec
import com.lynxlock.app.domain.engine.EmergencyPassPolicy
import com.lynxlock.app.domain.engine.LockGuards
import com.lynxlock.app.domain.engine.QuizGrader
import com.lynxlock.app.domain.engine.SessionEngine
import com.lynxlock.app.domain.engine.SessionPhase
import com.lynxlock.app.domain.engine.restoredOutcome
import com.lynxlock.app.service.LynxLockAccessibilityService
import com.lynxlock.app.ui.model.AnswerOutcome
import com.lynxlock.app.ui.model.AssessmentAttempt
import com.lynxlock.app.ui.model.CardEdit
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.SessionOutcome
import com.lynxlock.app.ui.model.SetupDraft
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.model.StudySession
import com.lynxlock.app.ui.model.LOCK_DURATION_OPTIONS
import com.lynxlock.app.ui.model.nextUnmasteredChunkAfter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as LynxLockApplication).container

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var persisted = PersistedLockState()
    private var importJob: Job? = null
    private var aiImportJob: Job? = null
    private var pendingAiDeck: ExtractedDeckDto? = null
    private var pendingAiDeckText: String? = null

    private fun update(transform: (MainUiState) -> MainUiState) {
        _uiState.value = transform(_uiState.value)
    }

    init {
        viewModelScope.launch {
            container.ensureInitialized()
            persisted = container.lockStateStore.state.first()
            val initialReviewers = container.reviewerRepository.reviewers.first()
            update { it.copy(reviewers = initialReviewers) }
            loadInstalledAppsInternal(persisted)
            restoreSession(persisted)
            update {
                it.copy(
                    isLoaded = true,
                    disclosureAccepted = persisted.disclosureAccepted,
                    accessibilityConsent = persisted.disclosureAccepted,
                    accessibilityServiceEnabled = LynxLockAccessibilityService.isServiceEnabled(getApplication()),
                    notificationsEnabled = notificationsEnabled(),
                    emergencyPassesLeft = emergencyPassesLeftFor(persisted),
                )
            }
            launch {
                container.reviewerRepository.reviewers.collect { reviewers ->
                    update { it.copy(reviewers = reviewers) }
                }
            }
            launch {
                container.lockStateStore.state.collect { state -> onPersistedState(state) }
            }
            launch {
                container.documentImportManager.progress.collect { progress ->
                    update { it.copy(importProgress = progress) }
                }
            }
            launch {
                container.connectivityObserver.isOnline.collect { online ->
                    update { it.copy(isOnline = online) }
                }
            }
        }
    }

    private fun onPersistedState(next: PersistedLockState) {
        persisted = next
        val left = emergencyPassesLeftFor(next)
        update { state ->
            state.copy(
                disclosureAccepted = next.disclosureAccepted || state.disclosureAccepted,
                emergencyPassesLeft = left,
            )
        }
        if (next.phase == SessionPhase.ASSESSMENT) {
            val session = _uiState.value.session
            if (session != null && session.attempt == null && session.relockEndsAtElapsed == null) {
                startAssessment()
            }
        }
        if (next.phase == SessionPhase.UNLOCKED) {
            val session = _uiState.value.session
            if (session != null && session.outcome == null) {
                update { it.copy(session = null) }
            }
        }
    }

    private fun notificationsEnabled(): Boolean =
        NotificationManagerCompat.from(getApplication()).areNotificationsEnabled()

    private fun emergencyPassesLeftFor(state: PersistedLockState): Int =
        if (container.emergencyPassPolicy.isQuotaAvailable(
                state.emergencyPassUsedAtEpochMs,
                System.currentTimeMillis(),
            )
        ) {
            MockLynxLockData.MAX_EMERGENCY_PASSES
        } else {
            0
        }

    private suspend fun loadInstalledAppsInternal(snapshot: PersistedLockState) {
        val catalog = withContext(Dispatchers.IO) {
            container.installedAppsRepository.loadCatalog(snapshot.defaultBlocklist)
        }
        update { state ->
            val defaultIds = catalog.defaultBlockedIds
            state.copy(
                installedApps = catalog.installed,
                safetyApps = catalog.safety,
                defaultBlockedAppIds = defaultIds,
                setup = if (state.setup.chunkId == null) {
                    state.setup.copy(blockedAppIds = defaultIds)
                } else {
                    state.setup
                },
                interceptAppId = state.interceptAppId?.takeIf { id -> catalog.installed.any { it.id == id } },
            )
        }
    }

    private suspend fun restoreSession(state: PersistedLockState) {
        if (state.phase == SessionPhase.IDLE) return
        if (state.phase == SessionPhase.UNLOCKED) {
            container.sessionEngine.endSession()
            return
        }
        val chunkId = state.activeChunkId ?: return
        val pair = _uiState.value.chunkById(chunkId.toString())
        if (pair == null) {
            container.sessionEngine.endSession()
            return
        }
        val (reviewer, chunk) = pair
        val now = SystemClock.elapsedRealtime()
        val mode = state.mode
        val isTimed = mode != StrictnessMode.NORMAL && state.lockDurationMs > 0L
        val lockMinutes = if (isTimed) {
            val storedMinutes = (state.lockDurationMs / 60_000L).toInt()
            LOCK_DURATION_OPTIONS.minByOrNull { kotlin.math.abs(it - storedMinutes) } ?: 30
        } else {
            30
        }
        val timerElapsed = LockGuards.hasTimedLockElapsed(
            mode = mode,
            phase = state.phase,
            lockStartElapsedMs = state.lockStartElapsedMs,
            lockDurationMs = state.lockDurationMs,
            nowElapsedMs = now,
        )
        if (timerElapsed) {
            container.sessionEngine.onLockTimerElapsed()
            // Only a passed Deep Focus session returns to the complete screen with the
            // lock already over; other expired sessions end and go to Home.
            if (state.phase != SessionPhase.MASTERED_LOCKED) return
        }
        val lockEndsAt = if (isTimed && !timerElapsed) state.lockStartElapsedMs + state.lockDurationMs else null
        var session = StudySession(
            reviewerId = reviewer.id,
            reviewerTitle = reviewer.title,
            chunkId = chunk.id,
            chunkIndex = chunk.index,
            chunk = chunk,
            mode = mode,
            lockMinutes = lockMinutes,
            startedAtElapsed = if (state.sessionStartedAtElapsedMs > 0L) state.sessionStartedAtElapsedMs else now,
            lockEndsAtElapsed = lockEndsAt,
            blockedAppIds = state.selectedBlocklist,
        )
        when (state.phase) {
            SessionPhase.STUDYING -> update { it.copy(session = session) }
            SessionPhase.ASSESSMENT -> {
                // Backgrounding during an assessment resets the attempt: restore with a fresh queue.
                val questions = QuizEngine.buildQuestions(
                    items = session.chunk.items,
                    chunkItems = session.chunk.items,
                    seed = assessmentSeed(session.chunkId, 1),
                    deckItems = reviewer.items,
                )
                session = session.copy(
                    attempt = AssessmentAttempt(questions = questions, isRetest = false),
                    attemptCounter = 1,
                )
                update { it.copy(session = session) }
            }
            SessionPhase.MASTERED_LOCKED -> {
                val outcome = state.restoredOutcome(reviewer, chunk) ?: return
                update {
                    it.copy(
                        session = session.copy(
                            chunk = chunk.copy(mastered = true),
                            outcome = outcome,
                        )
                    )
                }
            }
            SessionPhase.MINI_RELOCK -> {
                val storedEnd = state.relockEndElapsedMs
                val endAt = if (storedEnd > 0L) storedEnd else now + RELOCK_DURATION_MS
                session = session.copy(
                    relockEndsAtElapsed = endAt,
                    relockMissedItemIds = state.relockMissedItemIds.map { it.toString() },
                )
                update { it.copy(session = session) }
            }
            SessionPhase.IDLE, SessionPhase.UNLOCKED -> Unit
        }
    }

    // region Disclosure

    fun acceptDisclosure(consent: Boolean) {
        update { it.copy(disclosureAccepted = true, accessibilityConsent = consent) }
        viewModelScope.launch { container.lockStateStore.setDisclosureAccepted(true) }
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
                    lockMinutes = 30,
                    blockedAppIds = state.defaultBlockedAppIds,
                )
            )
        }
    }

    fun selectStrictness(mode: StrictnessMode) = update {
        it.copy(setup = it.setup.copy(mode = mode))
    }

    fun selectLockMinutes(minutes: Int) = update {
        if (minutes in LOCK_DURATION_OPTIONS) it.copy(setup = it.setup.copy(lockMinutes = minutes)) else it
    }

    fun toggleDraftBlockedApp(appId: String) = update { state ->
        if (state.appById(appId)?.alwaysAllowed != false) return@update state
        val ids = state.setup.blockedAppIds
        state.copy(setup = state.setup.copy(blockedAppIds = if (appId in ids) ids - appId else ids + appId))
    }

    /** Selects or clears a group of apps in the draft blocklist (picker "Select all"). */
    fun setDraftBlockedApps(appIds: Set<String>, blocked: Boolean) = update { state ->
        val eligible = appIds.filter { id -> state.appById(id)?.alwaysAllowed == false }.toSet()
        val current = state.setup.blockedAppIds
        val next = if (blocked) current + eligible else current - eligible
        state.copy(setup = state.setup.copy(blockedAppIds = next))
    }

    // endregion

    // region Study session

    fun startSession(): Boolean {
        val state = _uiState.value
        val draft = state.setup
        val pair = state.chunkById(draft.chunkId ?: return false) ?: return false
        val (reviewer, chunk) = pair
        val chunkId = chunk.id.toLongOrNull() ?: return false
        val now = SystemClock.elapsedRealtime()
        val isTimed = draft.mode != StrictnessMode.NORMAL
        val session = StudySession(
            reviewerId = reviewer.id,
            reviewerTitle = reviewer.title,
            chunkId = chunk.id,
            chunkIndex = chunk.index,
            chunk = chunk,
            mode = draft.mode,
            lockMinutes = draft.lockMinutes,
            startedAtElapsed = now,
            lockEndsAtElapsed = if (isTimed) now + draft.lockMinutes * 60_000L else null,
            blockedAppIds = draft.blockedAppIds,
        )
        update { it.copy(session = session) }
        viewModelScope.launch {
            container.sessionEngine.startStudy(
                chunkId = chunkId,
                mode = draft.mode,
                lockMinutes = draft.lockMinutes,
                blocklistPackages = draft.blockedAppIds,
            )
        }
        return true
    }

    /** True while an active Deep Focus timer blocks ending the session early. */
    private fun isDeepFocusLockActive(): Boolean {
        val now = SystemClock.elapsedRealtime()
        val session = _uiState.value.session
        if (session != null) {
            return !LockGuards.canExitSession(session.mode, session.lockEndsAtElapsed, now)
        }
        val deadline = LockGuards.deadlineElapsedMs(persisted.lockStartElapsedMs, persisted.lockDurationMs)
        return !LockGuards.canExitSession(persisted.mode, deadline, now)
    }

    /** Returns false when an active Deep Focus lock cannot be ended yet. */
    fun endSession(): Boolean {
        if (isDeepFocusLockActive()) return false
        update { it.copy(session = null) }
        viewModelScope.launch { container.sessionEngine.endSession() }
        return true
    }

    // endregion

    // region Assessment

    fun startAssessment() {
        if (_uiState.value.session?.attempt != null) return
        update { state ->
            val session = state.session ?: return@update state
            val counter = session.attemptCounter + 1
            val reviewer = state.reviewerById(session.reviewerId)
            val questions = QuizEngine.buildQuestions(
                items = session.chunk.items,
                chunkItems = session.chunk.items,
                seed = assessmentSeed(session.chunkId, counter),
                deckItems = reviewer?.items ?: session.chunk.items,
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
        viewModelScope.launch { container.sessionEngine.enterAssessment() }
    }

    /** Peek Back at Notes: clears answers, reshuffles the queue, and restarts the attempt. */
    fun peekAndRestart() = resetCurrentAttempt()

    /** Anti-cheat: leaving the assessment clears answers and restarts with a fresh queue. */
    fun onAppBackgroundedDuringAssessment() {
        if (_uiState.value.session?.attempt != null) resetCurrentAttempt()
    }

    private fun resetCurrentAttempt() {
        update { state ->
            val session = state.session ?: return@update state
            val attempt = session.attempt ?: return@update state
            val counter = session.attemptCounter + 1
            val reviewer = state.reviewerById(session.reviewerId)
            val missed = session.relockMissedItemIds.toSet()
            val items = if (attempt.isRetest && missed.isNotEmpty()) {
                session.chunk.items.filter { it.id in missed }
            } else {
                session.chunk.items
            }
            val questions = QuizEngine.buildQuestions(
                items = items,
                chunkItems = session.chunk.items,
                seed = assessmentSeed(session.chunkId, counter) + if (attempt.isRetest) 5 else 0,
                deckItems = reviewer?.items ?: session.chunk.items,
            )
            state.copy(
                session = session.copy(
                    attempt = AssessmentAttempt(
                        questions = questions,
                        isRetest = attempt.isRetest,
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
            finishSession(updated, correctCount, total)
            AnswerOutcome.PASSED
        } else {
            startRelock(updated, missed, correctCount, total)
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
            val reviewer = state.reviewerById(session.reviewerId)
            val questions = QuizEngine.buildQuestions(
                items = items,
                chunkItems = session.chunk.items,
                seed = assessmentSeed(session.chunkId, counter) + 5,
                deckItems = reviewer?.items ?: session.chunk.items,
            )
            state.copy(
                session = session.copy(
                    attempt = AssessmentAttempt(questions = questions, isRetest = true),
                    attemptCounter = counter,
                    relockEndsAtElapsed = null,
                )
            )
        }
        viewModelScope.launch { container.sessionEngine.enterAssessment() }
    }

    private fun assessmentSeed(chunkId: String, counter: Int): Int = chunkId.hashCode() * 31 + counter * 97

    private fun startRelock(
        session: StudySession,
        missedItemIds: List<String>,
        correctCount: Int,
        total: Int,
    ) {
        val endAt = SystemClock.elapsedRealtime() + RELOCK_DURATION_MS
        update { state ->
            state.copy(
                session = session.copy(
                    relockMissedItemIds = missedItemIds,
                    relockEndsAtElapsed = endAt,
                )
            )
        }
        val chunkId = session.chunkId.toLongOrNull() ?: return
        val missedIds = missedItemIds.mapNotNull { it.toLongOrNull() }
        val scorePercent = QuizGrader.scorePercent(correctCount, total)
        viewModelScope.launch {
            container.sessionEngine.recordMissedAttempt(
                chunkId = chunkId,
                mode = session.mode,
                sessionStartedAtElapsedMs = session.startedAtElapsed,
                scorePercent = scorePercent,
                missedItemIds = missedIds,
            )
        }
    }

    private fun finishSession(session: StudySession, passedCorrect: Int, passedTotal: Int) {
        val elapsedSeconds = ((SystemClock.elapsedRealtime() - session.startedAtElapsed) / 1000L).coerceAtLeast(0L)
        val reviewer = _uiState.value.reviewerById(session.reviewerId)
        val nextChunkId = reviewer?.nextUnmasteredChunkAfter(session.chunkIndex)?.id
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
        val chunkId = session.chunkId.toLongOrNull() ?: return
        val scorePercent = QuizGrader.scorePercent(passedCorrect, passedTotal)
        viewModelScope.launch {
            container.sessionEngine.completeAssessment(
                chunkId = chunkId,
                mode = session.mode,
                sessionStartedAtElapsedMs = session.startedAtElapsed,
                scorePercent = scorePercent,
                firstAttemptCorrect = outcome.firstAttemptCorrect,
                firstAttemptTotal = outcome.firstAttemptTotal,
                retestCorrect = outcome.retestCorrect,
                retestTotal = outcome.retestTotal,
                elapsedSeconds = outcome.elapsedSeconds,
            )
        }
    }

    /**
     * Deep Focus only: moves to the next unmastered chunk (or re-studies this chunk when none
     * remain) while the lock timer keeps running. The user is never stuck on the timer screen.
     */
    fun continueLearning(): Boolean {
        val state = _uiState.value
        val session = state.session ?: return false
        val outcome = session.outcome ?: return false
        val reviewer = state.reviewerById(outcome.reviewerId) ?: return false
        val nextChunk = reviewer.nextUnmasteredChunkAfter(session.chunkIndex) ?: session.chunk
        val chunkId = nextChunk.id.toLongOrNull() ?: return false
        val now = SystemClock.elapsedRealtime()
        update {
            it.copy(
                session = session.copy(
                    chunkId = nextChunk.id,
                    chunkIndex = nextChunk.index,
                    chunk = nextChunk,
                    attempt = null,
                    relockEndsAtElapsed = null,
                    relockMissedItemIds = emptyList(),
                    firstAttemptCorrect = null,
                    firstAttemptTotal = null,
                    retestCorrect = 0,
                    retestTotal = 0,
                    attemptCounter = 0,
                    outcome = null,
                    startedAtElapsed = now,
                )
            )
        }
        viewModelScope.launch { container.sessionEngine.continueStudying(chunkId) }
        return true
    }

    /** Selects the next chunk of the just-completed reviewer and clears the session. */
    fun prepareNextChunk(): Boolean {
        val state = _uiState.value
        val session = state.session ?: return false
        if (isDeepFocusLockActive()) return false
        val outcome = session.outcome ?: return false
        val reviewer = state.reviewerById(outcome.reviewerId) ?: return false
        val nextChunk = reviewer.nextUnmasteredChunkAfter(outcome.chunkIndex) ?: return false
        update {
            it.copy(
                session = null,
                setup = SetupDraft(
                    reviewerId = reviewer.id,
                    chunkId = nextChunk.id,
                    mode = StrictnessMode.NORMAL,
                    lockMinutes = 30,
                    blockedAppIds = it.defaultBlockedAppIds,
                ),
            )
        }
        viewModelScope.launch { container.sessionEngine.endSession() }
        return true
    }

    // endregion

    // region AI import

    fun importWithAi(rawText: String) {
        aiImportJob?.cancel()
        pendingAiDeck = null
        pendingAiDeckText = null
        update { it.copy(aiImportInProgress = true, aiImportError = null, aiExtractedDeck = null) }
        aiImportJob = viewModelScope.launch {
            when (val result = container.aiDeckApiClient.extractDeck(rawText)) {
                is AiDeckResult.Success -> {
                    pendingAiDeck = result.deck
                    pendingAiDeckText = result.deck.toEditableText()
                    update { it.copy(aiImportInProgress = false, aiExtractedDeck = result.deck) }
                }
                is AiDeckResult.Error -> update {
                    it.copy(aiImportInProgress = false, aiImportError = result.message)
                }
            }
        }
    }

    fun consumeAiExtractedDeck() = update { it.copy(aiExtractedDeck = null) }

    fun clearAiImportError() = update { it.copy(aiImportError = null) }

    /** Clears any pending AI deck when the user leaves or restarts the import screen. */
    fun discardAiDraft() {
        aiImportJob?.cancel()
        aiImportJob = null
        pendingAiDeck = null
        pendingAiDeckText = null
        update { it.copy(aiImportInProgress = false, aiImportError = null, aiExtractedDeck = null) }
    }

    // endregion

    // region Document import

    fun importDocument(uri: Uri) {
        importJob?.cancel()
        aiImportJob?.cancel()
        aiImportJob = null
        pendingAiDeck = null
        pendingAiDeckText = null
        update {
            it.copy(
                importError = null,
                importedDocument = null,
                aiImportInProgress = false,
                aiImportError = null,
                aiExtractedDeck = null,
            )
        }
        importJob = viewModelScope.launch {
            when (val result = container.documentImportManager.extractText(uri, null)) {
                is LynxResult.Ok -> update { it.copy(importedDocument = result.value) }
                is LynxResult.InvalidInput -> update { it.copy(importError = result.message) }
                is LynxResult.Failure -> update { it.copy(importError = result.message) }
            }
        }
    }

    fun cancelDocumentImport() {
        importJob?.cancel()
        importJob = null
    }

    fun consumeImportedDocument() = update { it.copy(importedDocument = null) }

    fun clearImportError() = update { it.copy(importError = null) }

    // endregion

    // region Reviewers

    fun saveReviewer(title: String, rawText: String, chunkSize: Int): String? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val aiDeck = pendingAiDeck?.takeIf { rawText == pendingAiDeckText }
        val created: Reviewer = runBlocking(Dispatchers.IO) {
            if (aiDeck != null) {
                container.reviewerRepository.saveExtractedDeck(cleanTitle, rawText, chunkSize, aiDeck)
            } else {
                container.reviewerRepository.createReviewer(cleanTitle, rawText, chunkSize, pendingAiDeck)
            }
        } ?: return null
        aiImportJob?.cancel()
        aiImportJob = null
        pendingAiDeck = null
        pendingAiDeckText = null
        update { state ->
            state.copy(
                reviewers = listOf(created) + state.reviewers.filter { it.id != created.id },
                aiImportInProgress = false,
                aiImportError = null,
                aiExtractedDeck = null,
            )
        }
        return created.id
    }

    /** Returns null on success, or a user-facing error message. */
    fun importReviewers(rawJson: String): String? {
        val payloads = try {
            ReviewerShareCodec.decodeAll(rawJson)
        } catch (error: IllegalArgumentException) {
            return error.message ?: "Could not import that JSON."
        }
        return try {
            val refreshed = runBlocking(Dispatchers.IO) {
                payloads.forEach { container.reviewerRepository.importShared(it) }
                container.reviewerRepository.reviewers.first()
            }
            update { it.copy(reviewers = refreshed) }
            null
        } catch (error: Exception) {
            "Could not save the imported reviewers on this device."
        }
    }

    /** Saves editor changes. Returns false while a lock-in is active or the input is invalid. */
    fun updateReviewer(
        reviewerId: String,
        title: String,
        cards: List<CardEdit>,
        unmasterChunkIds: Set<String>,
    ): Boolean {
        val id = reviewerId.toLongOrNull() ?: return false
        if (_uiState.value.session != null) return false
        return runBlocking(Dispatchers.IO) {
            container.reviewerRepository.updateReviewer(
                reviewerId = id,
                title = title,
                cards = cards,
                unmasterChunkIds = unmasterChunkIds.mapNotNull { it.toLongOrNull() }.toSet(),
            )
        }
    }

    /** Deletes a saved reviewer. Returns false while a lock-in is active or on failure. */
    fun deleteReviewer(reviewerId: String): Boolean {
        val id = reviewerId.toLongOrNull() ?: return false
        if (_uiState.value.session != null) return false
        val deleted = runBlocking(Dispatchers.IO) {
            container.reviewerRepository.deleteReviewer(id)
        }
        if (deleted) {
            update { state ->
                state.copy(
                    reviewers = state.reviewers.filterNot { it.id == reviewerId },
                    setup = if (state.setup.reviewerId == reviewerId) SetupDraft() else state.setup,
                )
            }
        }
        return deleted
    }

    fun toggleDefaultBlockedApp(appId: String) {
        val state = _uiState.value
        if (state.appById(appId)?.alwaysAllowed != false) return
        val ids = state.defaultBlockedAppIds
        val nextIds = if (appId in ids) ids - appId else ids + appId
        update { it.copy(defaultBlockedAppIds = nextIds) }
        viewModelScope.launch { container.sessionEngine.setDefaultBlocklist(nextIds) }
    }

    // endregion

    // region Intercept & emergency pass

    fun prepareInterceptPreview(): Boolean {
        val state = _uiState.value
        val blocked = state.installedApps.firstOrNull { it.id in state.defaultBlockedAppIds } ?: return false
        update { it.copy(interceptAppId = blocked.id) }
        return true
    }

    suspend fun useEmergencyPass(reason: String, waitStartedAtElapsedMs: Long): Boolean {
        val decision = container.sessionEngine.useEmergencyPass(reason, waitStartedAtElapsedMs)
        if (decision !is EmergencyPassPolicy.Decision.Allowed) return false
        update { it.copy(emergencyPassesLeft = 0) }
        return true
    }

    fun refreshSystemStatus() {
        update {
            it.copy(
                accessibilityServiceEnabled = LynxLockAccessibilityService.isServiceEnabled(getApplication()),
                notificationsEnabled = notificationsEnabled(),
                emergencyPassesLeft = emergencyPassesLeftFor(persisted),
            )
        }
        if (_uiState.value.isLoaded) {
            viewModelScope.launch { loadInstalledAppsInternal(persisted) }
        }
    }

    // endregion

    companion object {
        const val RELOCK_DURATION_MS = SessionEngine.RELOCK_DURATION_MS
    }
}
