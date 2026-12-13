package com.example

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AiReconstructionProvider
import com.example.data.FirestoreRepository
import com.example.data.RenderBridgeClient
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.model.WorkbenchDestination
import com.example.ui.UiState
import com.example.ui.WorkbenchViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CliAndLedgerTabScreen
import com.example.ui.screens.InspectTabScreen
import com.example.ui.screens.RebuildTabScreen
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.screens.WorkbenchTabScreen
import com.example.ui.theme.ForgeBenchTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val CRASH_PREFS = "lm_ai_crash_prefs"
private const val CRASH_KEY = "last_crash_trace"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashRecorder(applicationContext)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Configure Firebase App Check with launch intent before setContent or ViewModels
        configureAppCheck(this, intent)

        setContent {
            ForgeBenchTheme {
                AppContent()
            }
        }
    }

    private fun installCrashRecorder(appContext: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous?.javaClass?.name?.contains("MainActivity") == true) return
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val trace = Log.getStackTraceString(throwable).take(2500)
                appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(CRASH_KEY, trace)
                    .commit()
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    var previousCrash by remember {
        mutableStateOf(
            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .getString(CRASH_KEY, null)
        )
    }

    if (!previousCrash.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Last Crash Log (lm ai)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = previousCrash.orEmpty(),
                        style = MaterialTheme.typography.labelSmall
                    )
                    Button(
                        onClick = {
                            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                                .edit()
                                .remove(CRASH_KEY)
                                .apply()
                            previousCrash = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Dismiss & Continue")
                    }
                }
            }
        }
        return
    }

    val firebaseReady = remember {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context) != null
            } else {
                true
            }
        }.getOrDefault(false)
    }

    if (!firebaseReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("firebase_not_initialized_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Firebase Not Initialized",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "google-services.json configuration could not be initialized in this build.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        return
    }

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            WorkbenchRoot(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkbenchRoot(
    currentUserId: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: WorkbenchViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                WorkbenchViewModel(
                    repository = FirestoreRepository(db, Firebase.auth),
                    aiProvider = AiReconstructionProvider(),
                    renderBridge = RenderBridgeClient(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val evidenceState by viewModel.evidenceState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val selectedSessionId by viewModel.selectedSessionId.collectAsStateWithLifecycle()
    val selectedNode by viewModel.selectedDiagramNode.collectAsStateWithLifecycle()
    val currentInspection by viewModel.currentInspection.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val cliHistory by viewModel.cliHistory.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val renderStatus by viewModel.renderStatus.collectAsStateWithLifecycle()

    val sessionsList = (sessionsState as? UiState.Success)?.data.orEmpty()
    val activeSession = remember(sessionsList, selectedSessionId) {
        sessionsList.firstOrNull { it.id == selectedSessionId } ?: sessionsList.firstOrNull()
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: WorkbenchDestination.WORKBENCH.route
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val navigateTo: (WorkbenchDestination) -> Unit = { dest ->
        if (currentRoute != dest.route) {
            navController.navigate(dest.route) {
                popUpTo(WorkbenchDestination.WORKBENCH.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val navItems = listOf(
        Triple(WorkbenchDestination.WORKBENCH, Icons.Filled.AccountTree, "nav_workbench"),
        Triple(WorkbenchDestination.INSPECT, Icons.Filled.Science, "nav_inspect"),
        Triple(WorkbenchDestination.REBUILD, Icons.Filled.AutoAwesome, "nav_rebuild"),
        Triple(WorkbenchDestination.CLI_LEDGER, Icons.Filled.Terminal, "nav_cli_ledger"),
        Triple(WorkbenchDestination.SETTINGS, Icons.Filled.Settings, "nav_settings")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = activeSession?.name ?: "lm ai",
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { (dest, icon, tag) ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest) },
                                icon = { Icon(icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(tag)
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
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { (dest, icon, tag) ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest) },
                                icon = { Icon(icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = WorkbenchDestination.WORKBENCH.route,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 880.dp)
                    ) {
                        composable(WorkbenchDestination.WORKBENCH.route) {
                            WorkbenchTabScreen(
                                sessionsState = sessionsState,
                                activeSession = activeSession,
                                selectedNode = selectedNode,
                                onSelectNode = viewModel::selectDiagramNode,
                                onSelectSession = viewModel::selectSession,
                                onDeleteSession = viewModel::deleteSession,
                                onImportFile = { uri ->
                                    viewModel.importAndInspectFile(context.contentResolver, uri)
                                },
                                onCreatePresetSession = viewModel::createSampleSession,
                                onNavigate = navigateTo
                            )
                        }
                        composable(WorkbenchDestination.INSPECT.route) {
                            InspectTabScreen(
                                activeSession = activeSession,
                                inspection = currentInspection,
                                onReInspect = viewModel::inspectActiveTargetAgain
                            )
                        }
                        composable(WorkbenchDestination.REBUILD.route) {
                            RebuildTabScreen(
                                activeSession = activeSession,
                                aiStreamState = aiStreamState,
                                onRunRebuild = viewModel::runAiReconstruction,
                                onRunBuildChecks = viewModel::runBuildChecks
                            )
                        }
                        composable(WorkbenchDestination.CLI_LEDGER.route) {
                            CliAndLedgerTabScreen(
                                cliHistory = cliHistory,
                                evidenceState = evidenceState,
                                onExecuteCli = { cmd ->
                                    viewModel.executeCliCommand(cmd, navigateTo)
                                },
                                onDeleteEvidence = viewModel::deleteEvidence
                            )
                        }
                        composable(WorkbenchDestination.SETTINGS.route) {
                            SettingsTabScreen(
                                userEmail = userEmail,
                                settingsState = settingsState,
                                renderStatus = renderStatus,
                                onSaveSettings = viewModel::saveSettings,
                                onPingRender = viewModel::pingRenderBackend,
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
