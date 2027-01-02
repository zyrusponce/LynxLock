package com.lynxlock.app.ui.state

import com.lynxlock.app.data.importer.ExtractedDocument
import com.lynxlock.app.data.importer.ImportProgress
import com.lynxlock.app.data.remote.ai.ExtractedDeckDto
import com.lynxlock.app.ui.model.BlockableApp
import com.lynxlock.app.ui.model.Chunk
import com.lynxlock.app.ui.model.Reviewer
import com.lynxlock.app.ui.model.SetupDraft
import com.lynxlock.app.ui.model.StudySession

data class MainUiState(
    val isLoaded: Boolean = false,
    val disclosureAccepted: Boolean = false,
    val accessibilityConsent: Boolean = false,
    val accessibilityServiceEnabled: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val reviewers: List<Reviewer> = emptyList(),
    val installedApps: List<BlockableApp> = emptyList(),
    val safetyApps: List<BlockableApp> = emptyList(),
    val defaultBlockedAppIds: Set<String> = emptySet(),
    val setup: SetupDraft = SetupDraft(),
    val session: StudySession? = null,
    val emergencyPassesLeft: Int = 0,
    val interceptAppId: String? = null,
    val importProgress: ImportProgress = ImportProgress.Idle,
    val importedDocument: ExtractedDocument? = null,
    val importError: String? = null,
    val isOnline: Boolean = false,
    val aiImportInProgress: Boolean = false,
    val aiExtractedDeck: ExtractedDeckDto? = null,
    val aiImportError: String? = null,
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
