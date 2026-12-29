package com.lynxlock.app.data.repository

import android.content.Context
import android.content.Intent
import com.lynxlock.app.data.MockLynxLockData
import com.lynxlock.app.service.SystemAllowlistResolver
import com.lynxlock.app.ui.model.BlockableApp
import java.util.Locale
import kotlin.math.abs

data class AppCatalog(
    val installed: List<BlockableApp>,
    val safety: List<BlockableApp>,
    val defaultBlockedIds: Set<String>,
)

/** Reads real launchable apps from PackageManager and pins Phone / SMS as always allowed. */
class InstalledAppsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val allowlistResolver = SystemAllowlistResolver(appContext)

    fun loadCatalog(persistedDefaultBlocklist: Set<String>?): AppCatalog {
        val allowed = allowlistResolver.resolveAllowedPackages(forceRefresh = true)
        val excluded = allowed + appContext.packageName + homePackages()
        val packageManager = appContext.packageManager

        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            packageManager.queryIntentActivities(launchIntent, 0)
        }.getOrDefault(emptyList())

        val seen = mutableSetOf<String>()
        val installed = mutableListOf<BlockableApp>()
        resolved.forEach { info ->
            val activityInfo = info.activityInfo ?: return@forEach
            val packageName = activityInfo.packageName ?: return@forEach
            if (packageName in excluded || !seen.add(packageName)) return@forEach
            val label = runCatching { info.loadLabel(packageManager).toString().trim() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: packageName
            installed += BlockableApp(
                id = packageName,
                name = label,
                packageName = packageName,
                monogram = monogram(label),
                toneIndex = abs(packageName.hashCode()) % 4,
            )
        }
        // Common distractors first, in this order, then everything else by name.
        installed.sortWith(
            compareBy<BlockableApp> { app ->
                PINNED.indexOf(app.packageName).let { if (it < 0) PINNED.size else it }
            }.thenBy { it.name.lowercase(Locale.US) },
        )

        val installedIds = installed.map { it.id }.toSet()
        val recommended = installed
            .filter { it.packageName in MockLynxLockData.KNOWN_DISTRACTOR_PACKAGES }
            .map { it.id }
            .toSet()
        val defaultBlocked = when {
            persistedDefaultBlocklist == null -> recommended
            else -> persistedDefaultBlocklist.intersect(installedIds)
        }
        return AppCatalog(
            installed = installed,
            safety = allowlistResolver.resolveSafetyApps(),
            defaultBlockedIds = defaultBlocked,
        )
    }

    private fun homePackages(): Set<String> {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            appContext.packageManager.queryIntentActivities(homeIntent, 0)
        }.getOrDefault(emptyList())
        return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun monogram(label: String): String {
        val words = label.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        val raw = if (words.size >= 2) {
            "${words[0].first()}${words[1].first()}"
        } else {
            words.firstOrNull()?.take(2) ?: "AP"
        }
        return raw.uppercase(Locale.US)
    }

    companion object {
        private val PINNED = listOf(
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.facebook.katana",
            "com.facebook.orca", "com.instagram.android", "com.google.android.youtube",
        )
        private val WHITESPACE = Regex("""\s+""")
    }
}
