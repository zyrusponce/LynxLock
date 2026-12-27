package com.lynxlock.app.ui.state

import com.lynxlock.app.data.MockLynxLockData
import com.lynxlock.app.ui.model.BlockableApp
import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.SetupDraft
import com.lynxlock.app.ui.model.StudySession

data class MainUiState(
    val disclosureAccepted: Boolean = false,
    val accessibilityConsent: Boolean = false,
    val reviewers: List<Reviewer> = MockLynxLockData.reviewers,
    val installedApps: List<BlockableApp> = MockLynxLockData.installedApps,
    val safetyApps: List<BlockableApp> = MockLynxLockData.safetyApps,
    val defaultBlockedAppIds: Set<String> = MockLynxLockData.defaultBlockedAppIds,
    val setup: SetupDraft = SetupDraft(blockedAppIds = MockLynxLockData.defaultBlockedAppIds),
    val session: StudySession? = null,
    val emergencyPassesLeft: Int = MockLynxLockData.MAX_EMERGENCY_PASSES,
    val interceptAppId: String? = null,
) {
    val totalChunks: Int get() = reviewers.sumOf { it.chunks.size }
    val masteredChunks: Int get() = reviewers.sumOf { reviewer -> reviewer.chunks.count { it.mastered } }
    val totalMasteredItems: Int get() = reviewers.sumOf { it.masteredItemCount }
    val allApps: List<BlockableApp> get() = installedApps + safetyApps

    val interceptApp: BlockableApp?
        get() = allApps.firstOrNull { it.id == interceptAppId }
            ?: installedApps.firstOrNull { it.id in defaultBlockedAppIds }

    fun appById(appId: String): BlockableApp? = allApps.firstOrNull { it.id == appId }

    fun reviewerById(reviewerId: String): Reviewer? = reviewers.firstOrNull { it.id == reviewerId }

    fun chunkById(chunkId: String): Pair<Reviewer, Chunk>? {
        reviewers.forEach { reviewer ->
            val chunk = reviewer.chunks.firstOrNull { it.id == chunkId }
            if (chunk != null) return reviewer to chunk
        }
        return null
    }
}
