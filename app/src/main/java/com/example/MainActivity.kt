package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.AiChatRepository
import com.example.data.ai.configureAppCheck
import com.example.data.cloud.FirestoreSyncRepository
import com.example.data.local.ChatDatabase
import com.example.data.local.ChatRepository
import com.example.data.local.PreferencesRepository
import com.example.device.DeviceController
import com.example.ui.MainViewModel
import com.example.ui.MyLoveAiApp
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.theme.MyLoveAiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE Compose UI,
        // ViewModels, or any Firebase operation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            AppContent()
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        MyLoveAiTheme {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: MainViewModel = viewModel(
                key = uid,
                factory = remember(uid) {
                    val appCtx = context.applicationContext
                    val db = ChatDatabase.getInstance(appCtx)
                    MainViewModel.Factory(
                        aiRepository = AiChatRepository(),
                        chatRepository = ChatRepository(db.chatDao()),
                        preferencesRepository = PreferencesRepository(appCtx),
                        firestoreRepository = FirestoreSyncRepository(appCtx),
                        currentUserId = uid,
                        deviceController = DeviceController(appCtx),
                        appContext = appCtx
                    )
                }
            )

            MyLoveAiApp(
                viewModel = viewModel,
                currentUserEmail = user.email,
                onSignOut = {
                    viewModel.detachCloudListeners()
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}
