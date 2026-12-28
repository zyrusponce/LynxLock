package com.lynxlock.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lynxlock.app.LynxLockApplication
import com.lynxlock.app.MainActivity
import com.lynxlock.app.R
import com.lynxlock.app.domain.engine.ActiveLockSnapshot
import com.lynxlock.app.domain.engine.SessionPhase
import com.lynxlock.app.domain.engine.toSnapshot
import com.lynxlock.app.ui.model.StrictnessMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** Remaining milliseconds exposed to the app while a countdown is running. */
class LockTimerState {
    val active = kotlinx.coroutines.flow.MutableStateFlow(false)
    val remainingMs = kotlinx.coroutines.flow.MutableStateFlow(0L)

    fun reset() {
        active.value = false
        remainingMs.value = 0L
    }
}

/**
 * Drives TIMEOUT, 60-second MINI_RELOCK, and lock notifications with
 * SystemClock.elapsedRealtime(), so changing the wall clock cannot skip a lock.
 */
class LockTimerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTimer()
            return START_NOT_STICKY
        }
        val app = application as LynxLockApplication
        val container = app.container
        val snapshot: ActiveLockSnapshot = if (intent == null) {
            runBlocking { container.lockStateStore.state.first().toSnapshot() }
        } else {
            container.sessionEngine.activeLock.value
        }
        if (intent == null && !snapshot.isBlockingActive) {
            stopTimer()
            return START_NOT_STICKY
        }
        val config = resolveConfig(intent, snapshot)

        val initialNotification = buildNotification(config, remainingFor(config))
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, initialNotification, foregroundType)

        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            var doneNotified = false
            while (isActive) {
                val remaining = remainingFor(config)
                container.lockTimerState.active.value = true
                container.lockTimerState.remainingMs.value = if (config.hasDeadline) remaining else 0L

                if (config.hasDeadline && remaining <= 0L) {
                    notifySafely(buildNotification(config, 0L))
                    if (config.transitionOnDeadline) {
                        container.sessionEngine.onTimeoutElapsed()
                    } else if (!doneNotified) {
                        doneNotified = true
                    }
                    break
                }

                notifySafely(buildNotification(config, remaining))
                delay(1_000L)
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        (application as? LynxLockApplication)?.container?.lockTimerState?.reset()
        super.onDestroy()
    }

    private fun stopTimer() {
        tickerJob?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun resolveConfig(intent: Intent?, snapshot: ActiveLockSnapshot): TimerConfig {
        if (intent != null && intent.action == ACTION_START) {
            val mode = parseMode(intent.getStringExtra(EXTRA_MODE))
            val phase = parsePhase(intent.getStringExtra(EXTRA_PHASE))
            val deadline = intent.getLongExtra(EXTRA_DEADLINE, NO_DEADLINE)
            val hasDeadline = deadline > 0L
            return TimerConfig(
                mode = mode,
                label = intent.getStringExtra(EXTRA_LABEL) ?: labelFor(phase, mode),
                deadlineElapsedMs = deadline,
                hasDeadline = hasDeadline,
                transitionOnDeadline = intent.getBooleanExtra(EXTRA_TRANSITION_ON_DEADLINE, false),
            )
        }
        val hasDeadline = (snapshot.phase == SessionPhase.STUDYING && snapshot.mode == StrictnessMode.TIMEOUT) ||
            snapshot.phase == SessionPhase.MINI_RELOCK
        return TimerConfig(
            mode = snapshot.mode,
            label = labelFor(snapshot.phase, snapshot.mode),
            deadlineElapsedMs = if (hasDeadline) {
                snapshot.lockStartElapsedMs + snapshot.lockDurationMs
            } else {
                NO_DEADLINE
            },
            hasDeadline = hasDeadline,
            transitionOnDeadline = snapshot.phase == SessionPhase.STUDYING && snapshot.mode == StrictnessMode.TIMEOUT,
        )
    }

    private fun remainingFor(config: TimerConfig): Long =
        if (!config.hasDeadline) 0L
        else (config.deadlineElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)

    private fun buildNotification(config: TimerConfig, remainingMs: Long): Notification {
        val text = when {
            config.hasDeadline && remainingMs > 0L ->
                "${config.label} · ${formatMmSs(remainingMs)} left"
            config.hasDeadline && config.label == MINI_RELOCK_LABEL ->
                "$MINI_RELOCK_LABEL · Re-test missed items"
            else ->
                "${config.label} · Locked until you pass"
        }
        val openApp = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lynx)
            .setContentTitle("LynxLock")
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun notifySafely(notification: Notification) {
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun parseMode(value: String?): StrictnessMode =
        StrictnessMode.entries.firstOrNull { it.name == value } ?: StrictnessMode.DEEP_FOCUS

    private fun parsePhase(value: String?): SessionPhase =
        SessionPhase.entries.firstOrNull { it.name == value } ?: SessionPhase.STUDYING

    private data class TimerConfig(
        val mode: StrictnessMode,
        val label: String,
        val deadlineElapsedMs: Long,
        val hasDeadline: Boolean,
        val transitionOnDeadline: Boolean,
    )

    companion object {
        const val ACTION_START = "com.lynxlock.app.action.START_LOCK_TIMER"
        const val ACTION_STOP = "com.lynxlock.app.action.STOP_LOCK_TIMER"
        private const val EXTRA_MODE = "extra_mode"
        private const val EXTRA_PHASE = "extra_phase"
        private const val EXTRA_LABEL = "extra_label"
        private const val EXTRA_DEADLINE = "extra_deadline_elapsed_ms"
        private const val EXTRA_TRANSITION_ON_DEADLINE = "extra_transition_on_deadline"
        private const val NO_DEADLINE = -1L
        private const val NOTIFICATION_ID = 4101
        private const val CHANNEL_ID = "lynxlock_lock_timer"
        private const val MINI_RELOCK_LABEL = "Mini re-lock"

        fun start(
            context: Context,
            mode: StrictnessMode,
            phase: SessionPhase,
            deadlineElapsedMs: Long?,
        ) {
            val intent = Intent(context, LockTimerForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode.name)
                putExtra(EXTRA_PHASE, phase.name)
                putExtra(EXTRA_LABEL, labelFor(phase, mode))
                if (deadlineElapsedMs != null && deadlineElapsedMs > 0L) {
                    putExtra(EXTRA_DEADLINE, deadlineElapsedMs)
                }
                putExtra(
                    EXTRA_TRANSITION_ON_DEADLINE,
                    phase == SessionPhase.STUDYING && mode == StrictnessMode.TIMEOUT,
                )
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, LockTimerForegroundService::class.java)) }
        }

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.lock_timer_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.lock_timer_channel_description)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }

        private fun labelFor(phase: SessionPhase, mode: StrictnessMode): String = when (phase) {
            SessionPhase.STUDYING -> mode.title
            SessionPhase.ASSESSMENT -> "Assessment"
            SessionPhase.MINI_RELOCK -> MINI_RELOCK_LABEL
            SessionPhase.IDLE, SessionPhase.UNLOCKED -> mode.title
        }

        private fun formatMmSs(millis: Long): String {
            val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1000L
            return String.format(java.util.Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
        }
    }
}
