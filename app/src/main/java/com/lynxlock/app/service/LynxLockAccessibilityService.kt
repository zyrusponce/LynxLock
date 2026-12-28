package com.lynxlock.app.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import com.lynxlock.app.InterceptOverlayActivity
import com.lynxlock.app.LynxLockApplication
import com.lynxlock.app.domain.engine.ActiveLockSnapshot
import com.lynxlock.app.ui.model.StrictnessMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Blocks distracting apps while a lock is active. It reads only
 * AccessibilityEvent.packageName; window content is disabled in the service config.
 */
class LynxLockAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var allowlistResolver: SystemAllowlistResolver

    @Volatile
    private var activeLock = ActiveLockSnapshot()

    private var lastBlockedPackage: String? = null
    private var lastInterceptAtElapsedMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        allowlistResolver = SystemAllowlistResolver(this)
        val container = (application as LynxLockApplication).container
        serviceScope.launch {
            container.sessionEngine.activeLock.collect { snapshot -> activeLock = snapshot }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString()?.takeIf { it.isNotEmpty() } ?: return
        if (packageName == this.packageName) return

        val snapshot = activeLock
        if (!snapshot.isBlockingActive) return

        val allowed = allowlistResolver.resolveAllowedPackages()
        if (packageName in allowed) return

        val settingsProtected = snapshot.blockSettingsDuringDeepFocus &&
            snapshot.mode == StrictnessMode.DEEP_FOCUS &&
            packageName in SETTINGS_PACKAGES
        if (packageName !in snapshot.blocklist && !settingsProtected) return

        val now = SystemClock.elapsedRealtime()
        if (packageName == lastBlockedPackage && now - lastInterceptAtElapsedMs < INTERCEPT_DEBOUNCE_MS) {
            return
        }
        lastBlockedPackage = packageName
        lastInterceptAtElapsedMs = now
        launchIntercept(packageName)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun launchIntercept(packageName: String) {
        val label = runCatching {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName

        val intent = Intent(this, InterceptOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(InterceptOverlayActivity.EXTRA_BLOCKED_PACKAGE, packageName)
            putExtra(InterceptOverlayActivity.EXTRA_BLOCKED_LABEL, label)
            putExtra(InterceptOverlayActivity.EXTRA_EYE_STATE, InterceptOverlayActivity.EYE_STATE_LOCKIN)
        }
        runCatching { startActivity(intent) }
    }

    companion object {
        private const val INTERCEPT_DEBOUNCE_MS = 350L
        private val SETTINGS_PACKAGES = setOf(
            "com.android.settings",
            "com.samsung.android.settings",
            "com.miui.securitycenter",
        )

        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, LynxLockAccessibilityService::class.java)
            val globallyEnabled = Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0,
            ) == 1
            if (!globallyEnabled) return false
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            while (splitter.hasNext()) {
                val component = ComponentName.unflattenFromString(splitter.next())
                if (component != null && component == expected) return true
            }
            return false
        }
    }
}
