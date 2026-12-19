package com.yueqianxinxu.mobilervc

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yueqianxinxu.mobilervc.domain.Screen
import com.yueqianxinxu.mobilervc.domain.UiAction
import com.yueqianxinxu.mobilervc.domain.UiEvent
import com.yueqianxinxu.mobilervc.engine.OnnxRvcEngine
import com.yueqianxinxu.mobilervc.ui.components.DisclaimerDialog
import com.yueqianxinxu.mobilervc.ui.components.GlassSnackbar
import com.yueqianxinxu.mobilervc.ui.components.StudioBackdrop
import com.yueqianxinxu.mobilervc.ui.screens.AppLoggerScreen
import com.yueqianxinxu.mobilervc.ui.screens.HistoryScreen
import com.yueqianxinxu.mobilervc.ui.screens.HomeScreen
import com.yueqianxinxu.mobilervc.ui.screens.SettingsScreen
import com.yueqianxinxu.mobilervc.ui.theme.StudioBlack
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun MobileRvcApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val engine = remember(appContext) { OnnxRvcEngine(appContext) }
    val factory = remember(engine) { MainViewModel.factory(engine) }
    val viewModel: MainViewModel = viewModel(factory = factory)
    MobileRvcApp(viewModel)
}

@Composable
fun MobileRvcApp(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hazeState = remember { HazeState() }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val view = LocalView.current

    // Screen-off throttles the CPU and makes real-time inference much slower.
    DisposableEffect(state.isInferencing) {
        view.keepScreenOn = state.isInferencing
        onDispose { view.keepScreenOn = false }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::pickAudio)
    }
    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::setBackgroundImage)
    }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importModels(uris)
    }
    val preModelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importPreModels(uris)
    }
    var pendingIndexModelId by remember { mutableStateOf<String?>(null) }
    val indexPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val modelId = pendingIndexModelId
        pendingIndexModelId = null
        if (uri != null && modelId != null) {
            viewModel.bindIndex(modelId, uri)
        }
    }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onStoragePermissionResult(granted)
    }

    LaunchedEffect(viewModel, snackbarHostState, context) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short,
                    )
                }
                is UiEvent.Toast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                is UiEvent.RequestStoragePermission -> {
                    storagePermissionLauncher.launch(
                        Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    )
                }
            }
        }
    }

    BackHandler(enabled = state.screen != Screen.HOME) {
        val destination = if (state.screen == Screen.LOGS) Screen.SETTINGS else Screen.HOME
        viewModel.onAction(UiAction.Navigate(destination))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBlack),
    ) {
        StudioBackdrop(
            imageUri = state.backgroundImageUri,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp),
                ) { data ->
                    GlassSnackbar(message = data.visuals.message)
                }
            },
        ) { padding ->
            AnimatedContent(
                targetState = state.screen,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                transitionSpec = {
                    if (targetState == Screen.HOME) {
                        (fadeIn(tween(260)) + slideInHorizontally(tween(320)) { -it / 14 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(320)) { it / 10 })
                    } else {
                        (fadeIn(tween(260)) + slideInHorizontally(tween(320)) { it / 12 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(320)) { -it / 16 })
                    }
                },
                label = "screenTransition",
            ) { screen ->
                when (screen) {
                    Screen.HOME -> HomeScreen(
                        state = state,
                        hazeState = hazeState,
                        onAction = viewModel::onAction,
                        onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                    )
                    Screen.HISTORY -> HistoryScreen(
                        state = state,
                        hazeState = hazeState,
                        onAction = viewModel::onAction,
                    )
                    Screen.SETTINGS -> SettingsScreen(
                        state = state,
                        hazeState = hazeState,
                        onAction = viewModel::onAction,
                        onPickBackground = { backgroundPicker.launch(arrayOf("image/*")) },
                        onImportModels = { modelPicker.launch(arrayOf("*/*")) },
                        onImportPreModels = { preModelPicker.launch(arrayOf("*/*")) },
                        onBindIndex = { model ->
                            pendingIndexModelId = model.id
                            indexPicker.launch(arrayOf("*/*"))
                        },
                        onUnbindIndex = { viewModel.unbindIndex(it.id) },
                    )
                    Screen.LOGS -> AppLoggerScreen(
                        hazeState = hazeState,
                        onBack = { viewModel.onAction(UiAction.Navigate(Screen.SETTINGS)) },
                    )
                }
            }
        }
    }

    if (!state.disclaimerAccepted) {
        DisclaimerDialog(onAccept = viewModel::acceptDisclaimer)
    }
}