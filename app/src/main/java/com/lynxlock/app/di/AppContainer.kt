package com.lynxlock.app.di

import android.content.Context
import com.lynxlock.app.data.datastore.LockStateDataStore
import com.lynxlock.app.data.importer.DocumentImportManager
import com.lynxlock.app.data.local.LynxLockDatabase
import com.lynxlock.app.data.remote.LocalOnlyRemoteSync
import com.lynxlock.app.data.remote.NetworkConnectivityObserver
import com.lynxlock.app.data.remote.RemoteSyncDataSource
import com.lynxlock.app.data.remote.ai.AiDeckApiClient
import com.lynxlock.app.data.repository.InstalledAppsRepository
import com.lynxlock.app.data.repository.ReviewerRepository
import com.lynxlock.app.data.repository.SessionRepository
import com.lynxlock.app.domain.engine.EmergencyPassPolicy
import com.lynxlock.app.domain.engine.SessionEngine
import com.lynxlock.app.service.LockTimerForegroundService
import com.lynxlock.app.service.LockTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Manual dependency container for the offline-first backend. */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: LynxLockDatabase = LynxLockDatabase.get(appContext)
    val lockStateStore = LockStateDataStore(appContext)
    val reviewerRepository = ReviewerRepository(database)
    val sessionRepository = SessionRepository(database.sessionLogDao())
    val installedAppsRepository = InstalledAppsRepository(appContext)
    val documentImportManager = DocumentImportManager(appContext)
    val connectivityObserver = NetworkConnectivityObserver(appContext)
    val aiDeckApiClient = AiDeckApiClient()
    val emergencyPassPolicy = EmergencyPassPolicy()
    val remoteSync: RemoteSyncDataSource = LocalOnlyRemoteSync()
    val lockTimerState = LockTimerState()
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionEngine = SessionEngine(
        context = appContext,
        lockStateStore = lockStateStore,
        reviewerRepository = reviewerRepository,
        sessionRepository = sessionRepository,
        emergencyPassPolicy = emergencyPassPolicy,
        lockTimerState = lockTimerState,
        scope = appScope,
    )

    private val initMutex = Mutex()

    @Volatile
    private var initialized = false

    fun initialize() {
        LockTimerForegroundService.createChannel(appContext)
        appScope.launch {
            ensureInitialized()
            sessionEngine.resyncServiceFromStore()
        }
    }

    suspend fun ensureInitialized() {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return
            lockStateStore.reconcileAfterReboot()
            reviewerRepository.seedIfEmpty()
            initialized = true
        }
    }
}
