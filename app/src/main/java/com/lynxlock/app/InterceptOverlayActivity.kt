package com.lynxlock.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

    private var blockedPackage by mutableStateOf("")
    private var blockedLabel by mutableStateOf("Blocked app")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        applyBlockedIntent(intent)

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
                    onGoHome = { goHome() },
                    onUseEmergencyPass = { reason, waitStartedAtElapsedMs ->
                        val decision = container.sessionEngine.useEmergencyPass(reason, waitStartedAtElapsedMs)
                        decision is EmergencyPassPolicy.Decision.Allowed
                    },
                    notify = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() },
                )
            }
        }
    }

    /** The service reuses this activity with SINGLE_TOP, so a new blocked app arrives here. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyBlockedIntent(intent)
    }

    override fun onBackPressed() {
        goHome()
    }

    private fun applyBlockedIntent(intent: Intent?) {
        val packageName = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        val label = intent?.getStringExtra(EXTRA_BLOCKED_LABEL)
            ?.takeIf { it.isNotBlank() }
            ?: packageName.ifBlank { "Blocked app" }
        blockedPackage = packageName
        blockedLabel = label
    }

    private fun openLynxLock() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        )
        finish()
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(home) }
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
