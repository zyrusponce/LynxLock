package com.lynxlock.app

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lynxlock.app.data.MockLynxLockData
import com.lynxlock.app.data.datastore.PersistedLockState
import com.lynxlock.app.domain.engine.EmergencyPassPolicy
import com.lynxlock.app.ui.model.BlockableApp
import com.lynxlock.app.ui.screens.InterceptOverlayScreen
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.theme.LynxLockTheme
import java.util.Locale
import kotlin.math.abs

/** Full-screen intercept launched by the accessibility service when a blocked app opens. */
class InterceptOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val blockedPackage = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        val blockedLabel = intent.getStringExtra(EXTRA_BLOCKED_LABEL)
            ?.takeIf { it.isNotBlank() }
            ?: blockedPackage.ifBlank { "Blocked app" }

        setContent {
            LynxLockTheme {
                val container = (application as LynxLockApplication).container
                val persisted by container.lockStateStore.state
                    .collectAsStateWithLifecycle(initialValue = PersistedLockState())
                val app = remember(blockedPackage, blockedLabel) {
                    buildBlockedApp(blockedPackage, blockedLabel)
                }
                val passesLeft = if (
                    container.emergencyPassPolicy.isQuotaAvailable(
                        persisted.emergencyPassUsedAtEpochMs,
                        System.currentTimeMillis(),
                    )
                ) {
                    MockLynxLockData.MAX_EMERGENCY_PASSES
                } else {
                    0
                }
                val uiState = MainUiState(
                    isLoaded = true,
                    disclosureAccepted = persisted.disclosureAccepted,
                    accessibilityConsent = persisted.disclosureAccepted,
                    installedApps = listOf(app),
                    emergencyPassesLeft = passesLeft,
                    interceptAppId = app.id,
                )
                InterceptOverlayScreen(
                    state = uiState,
                    onReturn = { openLynxLock() },
                    onUseEmergencyPass = { reason, waitStartedAtElapsedMs ->
                        val decision = container.sessionEngine.useEmergencyPass(reason, waitStartedAtElapsedMs)
                        decision is EmergencyPassPolicy.Decision.Allowed
                    },
                    notify = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() },
                )
            }
        }
    }

    private fun openLynxLock() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        )
        finish()
    }

    private fun buildBlockedApp(packageName: String, label: String): BlockableApp {
        val id = packageName.ifBlank { "blocked-app" }
        val words = label.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        val monogram = if (words.size >= 2) {
            "${words[0].first()}${words[1].first()}"
        } else {
            words.firstOrNull()?.take(2) ?: "AP"
        }
        return BlockableApp(
            id = id,
            name = label,
            packageName = packageName,
            monogram = monogram.uppercase(Locale.US),
            toneIndex = abs(id.hashCode()) % 4,
        )
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_BLOCKED_LABEL = "extra_blocked_label"
        const val EXTRA_EYE_STATE = "extra_eye_state"
        const val EYE_STATE_LOCKIN = "LOCKIN"
    }
}
