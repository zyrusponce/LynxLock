package com.lynxlock.app.ui.navigation

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lynxlock.app.ui.screens.ActiveStudyScreen
import com.lynxlock.app.ui.screens.AssessmentScreen
import com.lynxlock.app.ui.screens.DisclosureScreen
import com.lynxlock.app.ui.screens.HomeScreen
import com.lynxlock.app.ui.screens.ImportReviewerScreen
import com.lynxlock.app.ui.screens.InterceptOverlayScreen
import com.lynxlock.app.ui.screens.MiniRelockScreen
import com.lynxlock.app.ui.screens.ReviewerEditorScreen
import com.lynxlock.app.ui.screens.SessionCompleteScreen
import com.lynxlock.app.ui.screens.SessionSetupScreen
import com.lynxlock.app.ui.screens.SettingsShareScreen
import com.lynxlock.app.ui.state.MainUiState
import com.lynxlock.app.ui.state.MainViewModel

object LynxRoutes {
    const val DISCLOSURE = "disclosure"
    const val HOME = "home"
    const val IMPORT = "import"
    const val SETTINGS = "settings"
    const val REVIEWER_EDIT = "reviewer/{reviewerId}"
    const val SETUP = "setup/{reviewerId}/{chunkIndex}"
    const val STUDY = "study"
    const val ASSESSMENT = "assessment"
    const val RELOCK = "relock"
    const val INTERCEPT = "intercept"
    const val COMPLETE = "complete"

    fun setup(reviewerId: String, chunkIndex: Int): String = "setup/$reviewerId/$chunkIndex"

    fun reviewerEdit(reviewerId: String): String = "reviewer/$reviewerId"
}

private const val ARG_REVIEWER_ID = "reviewerId"
private const val ARG_CHUNK_INDEX = "chunkIndex"

@Composable
fun LynxLockNavGraph(
    viewModel: MainViewModel,
    state: MainUiState,
    notify: (String) -> Unit,
    modifier: Modifier = Modifier,
    startDestination: String = LynxRoutes.DISCLOSURE,
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    fun navigateHomeClearingStack() {
        navController.navigate(LynxRoutes.HOME) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        // Old screen leaves before the new one appears, so no ghosted frame.
        enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180, delayMillis = 90)) },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(90)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180, delayMillis = 90)) },
        popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(90)) },
    ) {
        composable(LynxRoutes.DISCLOSURE) {
            DisclosureScreen(
                onAgree = {
                    viewModel.acceptDisclosure(true)
                    navController.navigate(LynxRoutes.HOME) {
                        popUpTo(LynxRoutes.DISCLOSURE) { inclusive = true }
                    }
                },
                onNotNow = {
                    viewModel.acceptDisclosure(false)
                    navController.navigate(LynxRoutes.HOME) {
                        popUpTo(LynxRoutes.DISCLOSURE) { inclusive = true }
                    }
                },
            )
        }

        composable(LynxRoutes.HOME) {
            HomeScreen(
                state = state,
                onSettings = { navController.navigate(LynxRoutes.SETTINGS) },
                onNewLockIn = { navController.navigate(LynxRoutes.IMPORT) },
                onChunkClick = { reviewerId, chunkIndex ->
                    navController.navigate(LynxRoutes.setup(reviewerId, chunkIndex))
                },
                onEditReviewer = { reviewerId ->
                    navController.navigate(LynxRoutes.reviewerEdit(reviewerId))
                },
            )
        }

        composable(LynxRoutes.IMPORT) {
            ImportReviewerScreen(
                state = state,
                onBack = {
                    viewModel.discardAiDraft()
                    navController.popBackStack()
                },
                onSaveReviewer = { title, rawText, chunkSize ->
                    viewModel.saveReviewer(title, rawText, chunkSize)
                },
                onOpenSetup = { reviewerId ->
                    navController.navigate(LynxRoutes.setup(reviewerId, 0)) {
                        popUpTo(LynxRoutes.IMPORT) { inclusive = true }
                    }
                },
                onImportFile = viewModel::importDocument,
                onAiImport = viewModel::importWithAi,
                onConsumeAiExtractedDeck = viewModel::consumeAiExtractedDeck,
                onClearAiImportError = viewModel::clearAiImportError,
                onCancelImport = viewModel::cancelDocumentImport,
                onConsumeImportedDocument = viewModel::consumeImportedDocument,
                onClearImportError = viewModel::clearImportError,
                notify = notify,
            )
        }

        composable(
            route = LynxRoutes.REVIEWER_EDIT,
            arguments = listOf(navArgument(ARG_REVIEWER_ID) { type = NavType.StringType }),
        ) { entry ->
            val reviewerId = entry.arguments?.getString(ARG_REVIEWER_ID).orEmpty()
            ReviewerEditorScreen(
                state = state,
                reviewerId = reviewerId,
                onBack = { navController.popBackStack() },
                onSave = { title, cards, unmasterChunkIds ->
                    viewModel.updateReviewer(reviewerId, title, cards, unmasterChunkIds)
                },
                onDelete = { viewModel.deleteReviewer(reviewerId) },
                notify = notify,
            )
        }

        composable(
            route = LynxRoutes.SETUP,
            arguments = listOf(
                navArgument(ARG_REVIEWER_ID) { type = NavType.StringType },
                navArgument(ARG_CHUNK_INDEX) { type = NavType.IntType },
            ),
        ) { entry ->
            val reviewerId = entry.arguments?.getString(ARG_REVIEWER_ID).orEmpty()
            val chunkIndex = entry.arguments?.getInt(ARG_CHUNK_INDEX) ?: 0
            LaunchedEffect(reviewerId, chunkIndex) {
                viewModel.prepareSetup(reviewerId, chunkIndex)
            }
            SessionSetupScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onSelectMode = viewModel::selectStrictness,
                onSelectLockMinutes = viewModel::selectLockMinutes,
                onToggleApp = viewModel::toggleDraftBlockedApp,
                onSetAppsBlocked = viewModel::setDraftBlockedApps,
                onOpenAccessibilitySettings = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }.onFailure {
                        notify("Could not open Android accessibility settings.")
                    }
                },
                onOpenNotificationSettings = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }.onFailure {
                        notify("Could not open Android notification settings.")
                    }
                },
                onStart = viewModel::startSession,
                onStarted = { navController.navigate(LynxRoutes.STUDY) },
                notify = notify,
            )
        }

        composable(LynxRoutes.STUDY) {
            val hasAttempt = state.session?.attempt != null
            LaunchedEffect(hasAttempt) {
                if (hasAttempt) {
                    navController.navigate(LynxRoutes.ASSESSMENT) {
                        launchSingleTop = true
                    }
                }
            }
            LaunchedEffect(state.session == null) {
                if (state.session == null) navigateHomeClearingStack()
            }
            ActiveStudyScreen(
                state = state,
                onExit = {
                    if (viewModel.endSession()) {
                        navController.popBackStack(LynxRoutes.HOME, inclusive = false)
                    }
                },
                onStartAssessment = viewModel::startAssessment,
                notify = notify,
            )
        }

        composable(LynxRoutes.ASSESSMENT) {
            LaunchedEffect(state.session == null) {
                if (state.session == null) navigateHomeClearingStack()
            }
            AssessmentScreen(
                state = state,
                onSubmit = viewModel::submitAnswer,
                onPeekRestart = viewModel::peekAndRestart,
                onPassed = {
                    navController.navigate(LynxRoutes.COMPLETE) {
                        popUpTo(LynxRoutes.HOME) { inclusive = false }
                    }
                },
                onNeedsRelock = {
                    navController.navigate(LynxRoutes.RELOCK) {
                        popUpTo(LynxRoutes.ASSESSMENT) { inclusive = true }
                    }
                },
                onExitToHome = {
                    if (viewModel.endSession()) navigateHomeClearingStack()
                },
                notify = notify,
            )
        }

        composable(LynxRoutes.RELOCK) {
            LaunchedEffect(state.session == null) {
                if (state.session == null) navigateHomeClearingStack()
            }
            MiniRelockScreen(
                state = state,
                onRetestReady = {
                    viewModel.startRetest()
                    navController.navigate(LynxRoutes.ASSESSMENT) {
                        popUpTo(LynxRoutes.RELOCK) { inclusive = true }
                    }
                },
                onExitToHome = {
                    if (viewModel.endSession()) navigateHomeClearingStack()
                },
                notify = notify,
            )
        }

        composable(LynxRoutes.COMPLETE) {
            SessionCompleteScreen(
                state = state,
                onNextChunk = {
                    val outcome = state.session?.outcome
                    if (viewModel.prepareNextChunk() && outcome != null) {
                        navController.navigate(LynxRoutes.setup(outcome.reviewerId, outcome.chunkIndex + 1)) {
                            popUpTo(LynxRoutes.HOME) { inclusive = false }
                        }
                    }
                },
                onContinueLearning = {
                    if (viewModel.continueLearning()) {
                        navController.navigate(LynxRoutes.STUDY) {
                            popUpTo(LynxRoutes.HOME) { inclusive = false }
                        }
                    }
                },
                onBackToHome = {
                    if (viewModel.endSession()) {
                        navController.popBackStack(LynxRoutes.HOME, inclusive = false)
                    }
                },
            )
        }

        composable(LynxRoutes.INTERCEPT) {
            InterceptOverlayScreen(
                state = state,
                onReturn = { navController.popBackStack() },
                onGoHome = {
                    val home = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    runCatching { context.startActivity(home) }
                },
                onUseEmergencyPass = viewModel::useEmergencyPass,
                notify = notify,
            )
        }

        composable(LynxRoutes.SETTINGS) {
            SettingsShareScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onToggleDefaultApp = viewModel::toggleDefaultBlockedApp,
                onOpenAccessibilitySettings = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }.onFailure {
                        notify("Could not open Android accessibility settings.")
                    }
                },
                onOpenAppInfo = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                        )
                    }.onFailure {
                        notify("Could not open Android app info.")
                    }
                },
                onPreviewIntercept = viewModel::prepareInterceptPreview,
                onOpenIntercept = { navController.navigate(LynxRoutes.INTERCEPT) },
                onImportReviewers = viewModel::importReviewers,
                notify = notify,
            )
        }
    }
}
