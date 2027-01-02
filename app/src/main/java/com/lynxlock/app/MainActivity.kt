package com.lynxlock.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lynxlock.app.ui.components.LynxSplash
import com.lynxlock.app.ui.navigation.LynxLockNavGraph
import com.lynxlock.app.ui.navigation.LynxRoutes
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.state.MainViewModel
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.LynxLockTheme
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.SurfaceElevated
import com.lynxlock.app.ui.theme.WarmIvory
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshSystemStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        requestNotificationPermissionIfNeeded()
        setContent {
            LynxLockTheme {
                LynxLockApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemStatus()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.onAppBackgroundedDuringAssessment()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun startDestinationFor(state: MainUiState): String {
    val session = state.session
    return when {
        session?.outcome != null -> LynxRoutes.COMPLETE
        session?.attempt != null -> LynxRoutes.ASSESSMENT
        session?.relockEndsAtElapsed != null -> LynxRoutes.RELOCK
        session != null -> LynxRoutes.STUDY
        !state.disclosureAccepted -> LynxRoutes.DISCLOSURE
        else -> LynxRoutes.HOME
    }
}

@Composable
fun LynxLockApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Saveable, so rotating the phone does not replay the opening animation.
    var showSplash by rememberSaveable { mutableStateOf(true) }

    val notify: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    // Freeze the entry route when loading finishes, so later state changes never reset navigation.
    val startDestination = remember(state.isLoaded) {
        if (state.isLoaded) startDestinationFor(state) else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
    ) {
        if (startDestination != null) {
            LynxLockNavGraph(
                viewModel = viewModel,
                state = state,
                notify = notify,
                startDestination = startDestination,
                modifier = Modifier.fillMaxSize(),
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) { data ->
            Surface(
                shape = ControlShape,
                color = SurfaceElevated,
                border = BorderStroke(1.dp, BorderSubtle),
                contentColor = WarmIvory,
            ) {
                Text(
                    text = data.visuals.message,
                    style = LynxText.body,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }
        if (showSplash) {
            LynxSplash(onFinished = { showSplash = false })
        }
    }
}
