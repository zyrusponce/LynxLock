package com.lynxlock.app.ui.model

import kotlinx.serialization.Serializable

enum class LynxEyesState { NORMAL, TIMEOUT, DEEP_FOCUS, INTERCEPT, UNLOCKED }

enum class StrictnessMode(val title: String, val description: String) {
    NORMAL(
        title = "Normal Mode",
        description = "Completely open—no locks, blocks, limits, or schedules active. Every app on your phone works as usual.",
    ),
    TIMEOUT(
        title = "Time Out Mode",
        description = "A temporary cooldown lock. You block distracting apps for a set amount of time (like 15 minutes, 1 hour, or overnight) so you can step away and reset when you catch yourself doomscrolling.",
    ),
    DEEP_FOCUS(
        title = "Deep Focus Mode",
        description = "The strictest lockdown mode. Blocked apps are completely locked out and you can't easily cancel, snooze, or bypass the session until the timer finishes—built for heavy studying, exams, or urgent work.",
    ),
}

val LOCK_DURATION_OPTIONS = listOf(15, 30, 60, 480)

/** Quick filters for the app picker. [ALL] matches every installed app. */
enum class AppCategory(val label: String, val packages: Set<String>) {
    ALL("All", emptySet()),
    SOCIAL(
        "Social",
        setOf(
            "com.facebook.katana",
            "com.facebook.lite",
            "com.facebook.orca",
            "com.instagram.android",
            "com.twitter.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
        ),
    ),
    VIDEO(
        "Video",
        setOf(
            "com.google.android.youtube",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
        ),
    ),
    BROWSERS(
        "Browsers",
        setOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.brave.browser",
            "com.microsoft.emmx",
            "com.opera.browser",
            "com.sec.android.app.sbrowser",
        ),
    ),
}

/** Short label for a timed lock duration in minutes (8 hours reads as overnight). */
fun formatLockDuration(minutes: Int): String = when (minutes) {
    480 -> "Overnight"
    else -> if (minutes % 60 == 0) "${minutes / 60}h" else "${minutes}m"
}

val CHUNK_SIZE_OPTIONS = listOf(5, 7, 10)
const val PASSING_PERCENT = 80

enum class QuestionMode(val label: String) {
    IDENTIFICATION("Identification"),
    FILL_IN_THE_BLANK("Fill-in-the-Blank"),
    SCENARIO_CHECK("Scenario Check"),
}

data class StudyItem(
    val id: String,
    val term: String,
    val definition: String,
    val aiQuiz: AiQuiz? = null,
)

/** Question wording written by the AI at generation time and stored for offline quizzes. */
@Serializable
data class AiQuiz(
    val identification: String = "",
    val blank: String = "",
    val scenario: String = "",
    val distractors: List<String> = emptyList(),
)

/** One card as edited in the saved-reviewer editor. */
data class CardEdit(
    val itemId: String,
    val term: String,
    val definition: String,
)

data class Chunk(
    val id: String,
    val index: Int,
    val items: List<StudyItem>,
    val mastered: Boolean = false,
) {
    val label: String get() = "Chunk ${index + 1}"
}

data class Reviewer(
    val id: String,
    val title: String,
    val chunkSize: Int,
    val items: List<StudyItem>,
    val chunks: List<Chunk>,
) {
    val itemCount: Int get() = items.size
    val masteredChunkCount: Int get() = chunks.count { it.mastered }
    val masteredItemCount: Int get() = chunks.filter { it.mastered }.sumOf { it.items.size }
}

/** First chunk after [chunkIndex] that is not mastered yet, or null when none remain. */
fun Reviewer.nextUnmasteredChunkAfter(chunkIndex: Int): Chunk? =
    chunks.drop(chunkIndex + 1).firstOrNull { !it.mastered }

data class BlockableApp(
    val id: String,
    val name: String,
    val packageName: String,
    val monogram: String,
    val toneIndex: Int = 0,
    val alwaysAllowed: Boolean = false,
)

data class QuizQuestion(
    val id: String,
    val itemId: String,
    val itemNumber: Int,
    val term: String,
    val mode: QuestionMode,
    val prompt: String,
    val helper: String,
    val expectedAnswer: String,
    val choices: List<String> = emptyList(),
    val correctChoiceIndex: Int = -1,
)

enum class AnswerOutcome { NEXT_QUESTION, PASSED, NEEDS_RELOCK }

data class AssessmentAttempt(
    val questions: List<QuizQuestion>,
    val index: Int = 0,
    val results: Map<String, Boolean> = emptyMap(),
    val isRetest: Boolean = false,
    val peekCount: Int = 0,
) {
    val currentQuestion: QuizQuestion? get() = questions.getOrNull(index)
    val total: Int get() = questions.size
    val passedCount: Int get() = results.values.count { it }
}

data class SetupDraft(
    val reviewerId: String? = null,
    val chunkId: String? = null,
    val mode: StrictnessMode = StrictnessMode.NORMAL,
    val lockMinutes: Int = 30,
    val blockedAppIds: Set<String> = emptySet(),
)

data class SessionOutcome(
    val masteredCount: Int,
    val totalCount: Int,
    val firstAttemptCorrect: Int,
    val firstAttemptTotal: Int,
    val retestCorrect: Int,
    val retestTotal: Int,
    val elapsedSeconds: Long,
    val reviewerId: String,
    val chunkIndex: Int,
    val nextChunkId: String?,
) {
    val firstAttemptPercent: Int
        get() = if (firstAttemptTotal == 0) 0 else firstAttemptCorrect * 100 / firstAttemptTotal
    val retestPercent: Int
        get() = if (retestTotal == 0) 0 else retestCorrect * 100 / retestTotal
    val retestHappened: Boolean get() = retestTotal > 0
}

data class StudySession(
    val reviewerId: String,
    val reviewerTitle: String,
    val chunkId: String,
    val chunkIndex: Int,
    val chunk: Chunk,
    val mode: StrictnessMode,
    val lockMinutes: Int,
    val startedAtElapsed: Long,
    /** Monotonic deadline for Time Out and Deep Focus locks; null in Normal Mode. */
    val lockEndsAtElapsed: Long?,
    val blockedAppIds: Set<String>,
    val attempt: AssessmentAttempt? = null,
    val relockEndsAtElapsed: Long? = null,
    val relockMissedItemIds: List<String> = emptyList(),
    val firstAttemptCorrect: Int? = null,
    val firstAttemptTotal: Int? = null,
    val retestCorrect: Int = 0,
    val retestTotal: Int = 0,
    val attemptCounter: Int = 0,
    val outcome: SessionOutcome? = null,
)
