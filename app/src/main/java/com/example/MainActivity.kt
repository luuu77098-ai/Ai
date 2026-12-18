package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ProjectRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BuilderStudioScreen
import com.example.ui.screens.ProjectsHomeScreen
import com.example.ui.theme.AppForgeTheme
import com.example.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE setContent, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge rendering
        enableEdgeToEdge()

        setContent {
            AppForgeTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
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
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedStudioShell(
                userId = uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    userId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: StudioViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                StudioViewModel(
                    repository = ProjectRepository(context.applicationContext)
                )
            }
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val previewDevice by viewModel.previewDevice.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val activeProject = remember(projectsState, selectedProjectId) {
        viewModel.resolveActiveProject(projectsState)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (activeProject == null) {
                ProjectsHomeScreen(
                    userEmail = userEmail,
                    projectsState = projectsState,
                    aiState = aiState,
                    onCreateApp = viewModel::createAppFromIdea,
                    onClearError = viewModel::clearAiError,
                    onOpenProject = viewModel::openProject,
                    onDeleteProject = viewModel::deleteProject,
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    }
                )
            } else {
                BuilderStudioScreen(
                    project = activeProject,
                    activeTab = activeTab,
                    messages = activeMessages,
                    previewDevice = previewDevice,
                    aiState = aiState,
                    isExporting = isExporting,
                    onBack = viewModel::closeProject,
                    onSelectTab = viewModel::selectTab,
                    onSelectPreviewDevice = viewModel::selectPreviewDevice,
                    onRefineApp = { instruction ->
                        viewModel.refineCurrentApp(activeProject, instruction)
                    },
                    onClearAiError = viewModel::clearAiError,
                    onExportToUri = { uri, platform ->
                        viewModel.exportPlatformToUri(context, uri, activeProject, platform)
                    },
                    onSharePlatform = { platform ->
                        viewModel.sharePlatformZip(context, activeProject, platform) { intent ->
                            context.startActivity(Intent.createChooser(intent, "এক্সপোর্ট শেয়ার করুন"))
                        }
                    },
                    onShowMessage = { msg ->
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                )
            }
        }
    }
}
