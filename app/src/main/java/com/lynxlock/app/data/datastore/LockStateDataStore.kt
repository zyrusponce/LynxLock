package com.lynxlock.app.data.datastore

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lynxlock.app.domain.engine.SessionPhase
import com.lynxlock.app.ui.model.StrictnessMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Crash-safe lock metadata persisted with DataStore, using monotonic clock values. */
data class PersistedLockState(
    val disclosureAccepted: Boolean = false,
    val phase: SessionPhase = SessionPhase.IDLE,
    val mode: StrictnessMode = StrictnessMode.NORMAL,
    val activeChunkId: Long? = null,
    val selectedBlocklist: Set<String> = emptySet(),
    val blockSettingsDuringDeepFocus: Boolean = false,
    val lockStartElapsedMs: Long = 0L,
    val lockDurationMs: Long = 0L,
    val bootIdOrRebootGuard: Long = 0L,
    val emergencyPassUsedAtEpochMs: Long? = null,
    val relockMissedItemIds: List<Long> = emptyList(),
    val sessionStartedAtElapsedMs: Long = 0L,
    val defaultBlocklist: Set<String>? = null,
) {
    val isBlockingActive: Boolean
        get() = when (phase) {
            SessionPhase.ASSESSMENT, SessionPhase.MINI_RELOCK -> true
            SessionPhase.STUDYING -> mode != StrictnessMode.NORMAL
            SessionPhase.IDLE, SessionPhase.UNLOCKED -> false
        }
}

private val Context.lockStateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lynxlock_lock_state"
)

class LockStateDataStore(context: Context) {

    private val appContext = context.applicationContext
    private val dataStore = appContext.lockStateDataStore

    val state: Flow<PersistedLockState> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> normalizeForBoot(prefs.toState()) }

    suspend fun update(transform: (PersistedLockState) -> PersistedLockState): PersistedLockState {
        var result = PersistedLockState()
        dataStore.edit { prefs ->
            val current = normalizeForBoot(prefs.toState())
            val next = transform(current).copy(bootIdOrRebootGuard = currentBootGuard())
            prefs.writeFrom(next)
            result = next
        }
        return result
    }

    suspend fun setDisclosureAccepted(accepted: Boolean) {
        update { it.copy(disclosureAccepted = accepted) }
    }

    suspend fun setDefaultBlocklist(packages: Set<String>) {
        update { it.copy(defaultBlocklist = packages) }
    }

    /**
     * Clears a stale active lock after a device reboot. Returns true when an active lock was
     * dropped. Disclosure consent, blocklist preferences, and Emergency Pass history are kept.
     */
    suspend fun reconcileAfterReboot(): Boolean {
        var dropped = false
        dataStore.edit { prefs ->
            val stored = prefs.toState()
            val normalized = normalizeForBoot(stored)
            if (normalized != stored) {
                dropped = stored.phase in ACTIVE_PHASES
                prefs.writeFrom(normalized)
            }
        }
        return dropped
    }

    private fun normalizeForBoot(state: PersistedLockState): PersistedLockState {
        if (state.phase !in ACTIVE_PHASES) return state
        val now = SystemClock.elapsedRealtime()
        val rebooted = state.bootIdOrRebootGuard != currentBootGuard() ||
            (state.lockStartElapsedMs > 0L && state.lockStartElapsedMs > now)
        if (!rebooted) return state
        return state.copy(
            phase = SessionPhase.IDLE,
            mode = StrictnessMode.NORMAL,
            activeChunkId = null,
            lockStartElapsedMs = 0L,
            lockDurationMs = 0L,
            relockMissedItemIds = emptyList(),
            sessionStartedAtElapsedMs = 0L,
            bootIdOrRebootGuard = currentBootGuard(),
        )
    }

    private fun currentBootGuard(): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, 0).toLong()
            }.getOrDefault(0L)
        } else {
            0L
        }

    private fun Preferences.toState(): PersistedLockState {
        val phase = this[Keys.ACTIVE_SESSION_PHASE]
            ?.let { name -> SessionPhase.entries.firstOrNull { it.name == name } }
            ?: SessionPhase.IDLE
        val mode = this[Keys.ACTIVE_MODE]
            ?.let { name -> StrictnessMode.entries.firstOrNull { it.name == name } }
            ?: StrictnessMode.NORMAL
        return PersistedLockState(
            disclosureAccepted = this[Keys.DISCLOSURE_ACCEPTED] ?: false,
            phase = phase,
            mode = mode,
            activeChunkId = this[Keys.ACTIVE_CHUNK_ID],
            selectedBlocklist = this[Keys.SELECTED_BLOCKLIST] ?: emptySet(),
            blockSettingsDuringDeepFocus = this[Keys.BLOCK_SETTINGS_DURING_DEEP_FOCUS] ?: false,
            lockStartElapsedMs = this[Keys.LOCK_START_ELAPSED_MS] ?: 0L,
            lockDurationMs = this[Keys.LOCK_DURATION_MS] ?: 0L,
            bootIdOrRebootGuard = this[Keys.BOOT_GUARD] ?: 0L,
            emergencyPassUsedAtEpochMs = this[Keys.EMERGENCY_PASS_USED_AT_EPOCH_MS],
            relockMissedItemIds = (this[Keys.RELOCK_MISSED_IDS] ?: emptySet())
                .mapNotNull { it.toLongOrNull() }
                .sorted(),
            sessionStartedAtElapsedMs = this[Keys.SESSION_STARTED_AT_ELAPSED_MS] ?: 0L,
            defaultBlocklist = this[Keys.DEFAULT_BLOCKLIST],
        )
    }

    private fun MutablePreferences.writeFrom(state: PersistedLockState) {
        this[Keys.DISCLOSURE_ACCEPTED] = state.disclosureAccepted
        this[Keys.ACTIVE_SESSION_PHASE] = state.phase.name
        this[Keys.ACTIVE_MODE] = state.mode.name
        if (state.activeChunkId != null) {
            this[Keys.ACTIVE_CHUNK_ID] = state.activeChunkId
        } else {
            remove(Keys.ACTIVE_CHUNK_ID)
        }
        this[Keys.SELECTED_BLOCKLIST] = state.selectedBlocklist
        this[Keys.BLOCK_SETTINGS_DURING_DEEP_FOCUS] = state.blockSettingsDuringDeepFocus
        this[Keys.LOCK_START_ELAPSED_MS] = state.lockStartElapsedMs
        this[Keys.LOCK_DURATION_MS] = state.lockDurationMs
        this[Keys.BOOT_GUARD] = state.bootIdOrRebootGuard
        if (state.emergencyPassUsedAtEpochMs != null) {
            this[Keys.EMERGENCY_PASS_USED_AT_EPOCH_MS] = state.emergencyPassUsedAtEpochMs
        } else {
            remove(Keys.EMERGENCY_PASS_USED_AT_EPOCH_MS)
        }
        this[Keys.RELOCK_MISSED_IDS] = state.relockMissedItemIds.map { it.toString() }.toSet()
        this[Keys.SESSION_STARTED_AT_ELAPSED_MS] = state.sessionStartedAtElapsedMs
        if (state.defaultBlocklist != null) {
            this[Keys.DEFAULT_BLOCKLIST] = state.defaultBlocklist
        } else {
            remove(Keys.DEFAULT_BLOCKLIST)
        }
    }

    private object Keys {
        val DISCLOSURE_ACCEPTED = booleanPreferencesKey("disclosureAccepted")
        val ACTIVE_SESSION_PHASE = stringPreferencesKey("activeSessionPhase")
        val ACTIVE_MODE = stringPreferencesKey("activeMode")
        val ACTIVE_CHUNK_ID = longPreferencesKey("activeChunkId")
        val SELECTED_BLOCKLIST = stringSetPreferencesKey("selectedBlocklist")
        val BLOCK_SETTINGS_DURING_DEEP_FOCUS = booleanPreferencesKey("blockSettingsDuringDeepFocus")
        val LOCK_START_ELAPSED_MS = longPreferencesKey("lockStartElapsedMs")
        val LOCK_DURATION_MS = longPreferencesKey("lockDurationMs")
        val BOOT_GUARD = longPreferencesKey("bootIdOrRebootGuard")
        val EMERGENCY_PASS_USED_AT_EPOCH_MS = longPreferencesKey("emergencyPassUsedAtEpochMs")
        val RELOCK_MISSED_IDS = stringSetPreferencesKey("relockMissedItemIds")
        val SESSION_STARTED_AT_ELAPSED_MS = longPreferencesKey("sessionStartedAtElapsedMs")
        val DEFAULT_BLOCKLIST = stringSetPreferencesKey("defaultBlocklistPackages")
    }

    companion object {
        private val ACTIVE_PHASES = setOf(
            SessionPhase.STUDYING,
            SessionPhase.ASSESSMENT,
            SessionPhase.MINI_RELOCK,
        )
    }
}
