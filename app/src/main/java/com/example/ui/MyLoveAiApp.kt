package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.ConfirmDeviceActionDialog
import com.example.ui.model.AppRoute
import com.example.ui.model.AppThemeMode
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ControlsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyLoveAiTheme

@Composable
fun MyLoveAiApp(
    viewModel: MainViewModel,
    currentUserEmail: String? = null,
    onSignOut: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val useDarkTheme = when (uiState.preferences.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    MyLoveAiTheme(darkTheme = useDarkTheme) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: AppRoute.CHAT.route
        val snackbarHostState = remember { SnackbarHostState() }

        val micPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            viewModel.onMicPermissionResult(granted)
            if (granted) {
                viewModel.toggleListening()
            }
        }

        LaunchedEffect(uiState.statusToast) {
            val msg = uiState.statusToast ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }

        val navigateToRoute: (AppRoute) -> Unit = { dest ->
            navController.navigate(dest.route) {
                popUpTo(AppRoute.CHAT.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        val onMicTapped: () -> Unit = {
            if (uiState.voiceState.micPermissionGranted) {
                viewModel.toggleListening()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedWidth = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!isExpandedWidth) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            AppRoute.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToRoute(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpandedWidth) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding()
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            AppRoute.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToRoute(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.CHAT.route,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .imePadding()
                    ) {
                        composable(AppRoute.CHAT.route) {
                            ChatScreen(
                                uiState = uiState,
                                onSendMessage = { viewModel.sendMessage(it) },
                                onMicClick = onMicTapped,
                                onStopListening = { viewModel.stopListening() },
                                onToggleVoiceOutput = { viewModel.toggleVoiceOutput(it) },
                                onSpeakMessage = { viewModel.speakMessage(it) },
                                onStopSpeaking = { viewModel.stopSpeaking() },
                                onNewChat = { viewModel.startNewConversation() },
                                onRetryLastPrompt = { viewModel.retryLastPrompt() },
                                onDismissError = { viewModel.dismissAiError() },
                                onDismissVoiceError = { viewModel.clearVoiceError() },
                                onCopyMessage = { viewModel.showToast(it) }
                            )
                        }

                        composable(AppRoute.CONTROLS.route) {
                            ControlsScreen(
                                uiState = uiState,
                                onRefreshDevice = { viewModel.refreshDeviceInfo() },
                                onOpenSettings = { action, label ->
                                    viewModel.openSettingsScreen(action, label)
                                },
                                onLaunchApp = { viewModel.launchSupportedApp(it) },
                                onRequestAction = { viewModel.requestActionConfirmation(it) }
                            )
                        }

                        composable(AppRoute.HISTORY.route) {
                            HistoryScreen(
                                uiState = uiState,
                                onOpenConversation = { id ->
                                    viewModel.openConversation(id)
                                    navigateToRoute(AppRoute.CHAT)
                                },
                                onDeleteConversation = { viewModel.deleteConversation(it) },
                                onStartNewChat = {
                                    viewModel.startNewConversation()
                                    navigateToRoute(AppRoute.CHAT)
                                },
                                onRequestClearAll = { viewModel.requestActionConfirmation(it) }
                            )
                        }

                        composable(AppRoute.SETTINGS.route) {
                            SettingsScreen(
                                uiState = uiState,
                                currentUserEmail = currentUserEmail,
                                onSignOut = onSignOut,
                                onUpdateUserName = { viewModel.updateUserName(it) },
                                onUpdateLanguage = { viewModel.updateLanguage(it) },
                                onUpdateTheme = { viewModel.updateThemeMode(it) },
                                onUpdateEmpathyTone = { viewModel.updateEmpathyTone(it) },
                                onToggleVoiceOutput = { viewModel.toggleVoiceOutput(it) },
                                onUpdateSpeechRate = { viewModel.updateSpeechRate(it) },
                                onTestVoice = { viewModel.testVoiceOutput() },
                                onToggleSaveHistory = { viewModel.toggleSaveHistoryLocally(it) },
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onOpenAppSettings = { viewModel.openAppPermissionSettings() },
                                onRequestClearHistory = { viewModel.requestActionConfirmation(it) }
                            )
                        }
                    }
                }
            }

            // Explicit confirmation dialog for sensitive actions (Call, SMS, Alarm, Timer, Reminder, Clear History)
            val pending = uiState.pendingAction
            if (pending != null) {
                ConfirmDeviceActionDialog(
                    action = pending,
                    onConfirm = { viewModel.confirmPendingAction() },
                    onDismiss = { viewModel.dismissPendingAction() }
                )
            }
        }
    }
}
