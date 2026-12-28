package com.lynxlock.app.service

import android.content.Context
import android.os.SystemClock
import android.provider.Telephony
import android.telecom.TelecomManager
import com.lynxlock.app.ui.model.BlockableApp

/**
 * Resolves the always-allowed packages at runtime: the user's default dialer and SMS app,
 * LynxLock itself, and system packages needed for calls, emergency calls, and in-call UI.
 */
class SystemAllowlistResolver(context: Context) {

    private val appContext = context.applicationContext
    private var cachedAt = 0L
    private var cachedPackages: Set<String>? = null

    fun resolveAllowedPackages(forceRefresh: Boolean = false): Set<String> {
        val now = SystemClock.elapsedRealtime()
        val cached = cachedPackages
        if (!forceRefresh && cached != null && now - cachedAt < CACHE_TTL_MS) return cached

        val allowed = FALLBACK_SAFETY_PACKAGES.toMutableSet()
        allowed += appContext.packageName
        defaultDialerPackage()?.let { allowed += it }
        defaultSmsPackage()?.let { allowed += it }

        cachedPackages = allowed
        cachedAt = now
        return allowed
    }

    fun resolveSafetyApps(): List<BlockableApp> {
        val dialer = defaultDialerPackage() ?: FALLBACK_DIALER_PACKAGE
        val sms = defaultSmsPackage() ?: FALLBACK_SMS_PACKAGE
        return listOf(
            BlockableApp(
                id = dialer,
                name = "Phone / Dialer",
                packageName = dialer,
                monogram = "PH",
                toneIndex = 0,
                alwaysAllowed = true,
            ),
            BlockableApp(
                id = sms,
                name = "SMS / Messages",
                packageName = sms,
                monogram = "SM",
                toneIndex = 0,
                alwaysAllowed = true,
            ),
        )
    }

    private fun defaultDialerPackage(): String? {
        val telecom = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        return runCatching { telecom?.defaultDialerPackage }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun defaultSmsPackage(): String? =
        runCatching { Telephony.Sms.getDefaultSmsPackage(appContext) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }

    companion object {
        const val FALLBACK_DIALER_PACKAGE = "com.android.dialer"
        const val FALLBACK_SMS_PACKAGE = "com.google.android.apps.messaging"
        private const val CACHE_TTL_MS = 15_000L

        private val FALLBACK_SAFETY_PACKAGES = setOf(
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.android.emergency",
            "com.google.android.emergency",
            "com.android.contacts",
            "com.google.android.contacts",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.mms",
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
        )
    }
}
