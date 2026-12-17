package com.example.ui.navigation

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.PdfAndFileExtractor
import com.example.core.PreferencesStore
import com.example.core.rememberIsOnline
import com.example.core.signOutUser
import com.example.data.model.UiState
import com.example.data.repository.AiIntelligenceService
import com.example.data.repository.OrivelleRepository
import com.example.ui.components.OrivelleCard
import com.example.ui.components.OrivelleEmptyState
import com.example.ui.components.OrivelleLoadingState
import com.example.ui.screens.AccountDeleteScreen
import com.example.ui.screens.ActionsDashboardScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.CaptureAndProcessingScreen
import com.example.ui.screens.CirclesScreen
import com.example.ui.screens.DocumentDetailScreen
import com.example.ui.screens.HelpCenterScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.PersonalSearchScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.PrivacyAndStorageScreen
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.screens.ReminderCreateScreen
import com.example.ui.screens.TaskCreateScreen
import com.example.ui.screens.TaskDetailScreen
import com.example.ui.screens.VaultHomeScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.OrivelleTheme
import com.example.ui.viewmodel.OrivelleViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class TopNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topNavItems = listOf(
    TopNavItem(OrivelleRoutes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    TopNavItem(OrivelleRoutes.VAULT, R.string.nav_vault, Icons.Filled.Folder, Icons.Outlined.Folder),
    TopNavItem(OrivelleRoutes.PLANNER, R.string.nav_planner, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    TopNavItem(OrivelleRoutes.ASSISTANT, R.string.nav_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    TopNavItem(OrivelleRoutes.CIRCLES, R.string.nav_circles, Icons.Filled.Group, Icons.Outlined.Group)
)

@Composable
fun OrivelleApp(
    sharedIntentText: String? = null,
    sharedIntentUriString: String? = null,
    notificationTargetRoute: String? = null,
    onConsumeSharedIntent: () -> Unit = {},
    onConsumeNotificationRoute: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefsStore = remember(context) { PreferencesStore(context.applicationContext) }
    val localPrefs by prefsStore.preferences.collectAsStateWithLifecycle(
        initialValue = com.example.core.LocalAppPreferences()
    )

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    OrivelleTheme(themeMode = localPrefs.themeMode) {
        val user = currentUser
        if (user == null) {
            WelcomeAuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedOrivelleShell(
                    currentUserId = uid,
                    userEmail = user.email.orEmpty(),
                    userDisplayName = user.displayName.orEmpty(),
                    sharedIntentText = sharedIntentText,
                    sharedIntentUriString = sharedIntentUriString,
                    notificationTargetRoute = notificationTargetRoute,
                    onConsumeSharedIntent = onConsumeSharedIntent,
                    onConsumeNotificationRoute = onConsumeNotificationRoute
                )
            }
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun AuthenticatedOrivelleShell(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String,
    sharedIntentText: String?,
    sharedIntentUriString: String?,
    notificationTargetRoute: String?,
    onConsumeSharedIntent: () -> Unit,
    onConsumeNotificationRoute: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: OrivelleViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                OrivelleViewModel(
                    repo = OrivelleRepository(db),
                    aiService = AiIntelligenceService(),
                    prefsStore = PreferencesStore(app),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName
                )
            }
        }
    )

    val localPrefs by vm.localPrefs.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val docsState by vm.documentsState.collectAsStateWithLifecycle()
    val suggestionsState by vm.suggestionsState.collectAsStateWithLifecycle()
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    val remindersState by vm.remindersState.collectAsStateWithLifecycle()
    val notesState by vm.notesState.collectAsStateWithLifecycle()
    val conversationsState by vm.conversationsState.collectAsStateWithLifecycle()
    val messagesState by vm.activeMessagesState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val circlesState by vm.circlesState.collectAsStateWithLifecycle()
    val selectedCircleId by vm.selectedCircleId.collectAsStateWithLifecycle()
    val circleItemsState by vm.circleItemsState.collectAsStateWithLifecycle()
    val captureState by vm.captureState.collectAsStateWithLifecycle()
    val chatState by vm.chatState.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()
    val exportedJson by vm.exportedJson.collectAsStateWithLifecycle()
    val deleteAccountState by vm.deleteAccountState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val docs = (docsState as? UiState.Success)?.data.orEmpty()
    val suggestions = (suggestionsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val circles = (circlesState as? UiState.Success)?.data.orEmpty()
    val circleItems = (circleItemsState as? UiState.Success)?.data.orEmpty()
    val activeTimeZone = profile?.timeZone ?: localPrefs.timeZone

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val isOnline by rememberIsOnline()
    var pendingAiPrompt by rememberSaveable { mutableStateOf<String?>(null) }
    var showOnboardingPermissions by rememberSaveable { mutableStateOf(false) }

    val isMainShellReady = profileState is UiState.Success && (profile?.onboardingDone == true)

    LaunchedEffect(reminders, profile?.notifyTaskReminders, isMainShellReady) {
        if (isMainShellReady) {
            vm.reconcileDeviceReminders(context)
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.consumeSnackbar()
        }
    }

    LaunchedEffect(sharedIntentText, sharedIntentUriString, isMainShellReady) {
        if (!isMainShellReady) return@LaunchedEffect
        if (!sharedIntentText.isNullOrBlank()) {
            vm.stageManualOrUrlCapture("Shared Item", sharedIntentText, "", "text")
            onConsumeSharedIntent()
            navController.navigate(OrivelleRoutes.CAPTURE) {
                launchSingleTop = true
            }
        } else if (!sharedIntentUriString.isNullOrBlank()) {
            val uri = sharedIntentUriString.toUri()
            val res = PdfAndFileExtractor.readUriMetadataAndExtract(context, uri)
            if (res.isSuccess) {
                vm.stageExtractedPayload(res.getOrThrow(), sharedIntentUriString)
                navController.navigate(OrivelleRoutes.CAPTURE) {
                    launchSingleTop = true
                }
            } else {
                vm.showMessage(res.exceptionOrNull()?.localizedMessage ?: "Unsupported shared file")
            }
            onConsumeSharedIntent()
        }
    }

    LaunchedEffect(notificationTargetRoute, isMainShellReady) {
        if (!isMainShellReady) return@LaunchedEffect
        val target = notificationTargetRoute
        if (!target.isNullOrBlank()) {
            onConsumeNotificationRoute()
            navController.navigate(target) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    when (profileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize()) {
                OrivelleLoadingState("Preparing your ORIVELLE workspace...")
            }
            return
        }
        is UiState.Error -> {
            val errMsg = (profileState as UiState.Error).message
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                OrivelleCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OrivelleEmptyState(
                            icon = Icons.Filled.CloudOff,
                            title = "Workspace Sync Unavailable",
                            subtitle = errMsg
                        )
                        Button(
                            onClick = { vm.retryEnsureProfile() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Retry Sync") }
                        OutlinedButton(
                            onClick = { signOutUser(context, credentialManager, scope) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Sign Out") }
                    }
                }
            }
            return
        }
        is UiState.Success -> {
            if (profile != null && !profile.onboardingDone) {
                if (showOnboardingPermissions) {
                    BackHandler { showOnboardingPermissions = false }
                    PermissionsScreen(onBack = { showOnboardingPermissions = false })
                } else {
                    OnboardingScreen(
                        profile = profile,
                        initialName = userDisplayName,
                        onComplete = { name, phone, lang, tz ->
                            vm.completeOnboarding(name, phone, lang, tz)
                        },
                        onOpenPermissions = { showOnboardingPermissions = true }
                    )
                }
                return
            }
        }
    }

    val isTopLevelRoute = topNavItems.any { it.route == currentRoute }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && isTopLevelRoute) {
                    NavigationBar {
                        topNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) }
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
                if (useRail && isTopLevelRoute) {
                    NavigationRail {
                        topNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (!isOnline) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_status_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = "Offline status",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Offline mode • Saved Vault items remain available; AI & cloud sync resume online.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = OrivelleRoutes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                    composable(OrivelleRoutes.HOME) {
                        HomeDashboardScreen(
                            profile = profile,
                            localPrefs = localPrefs,
                            documents = docs,
                            tasks = tasks,
                            reminders = reminders,
                            notes = notes,
                            suggestions = suggestions,
                            notifications = notifications,
                            onOpenCapture = {
                                vm.resetCapture()
                                navController.navigate(OrivelleRoutes.CAPTURE)
                            },
                            onOpenAssistant = {
                                navController.navigate(OrivelleRoutes.ASSISTANT)
                            },
                            onOpenSearch = { navController.navigate(OrivelleRoutes.SEARCH) },
                            onOpenNotifications = { navController.navigate(OrivelleRoutes.NOTIFICATIONS) },
                            onOpenProfile = { navController.navigate(OrivelleRoutes.PROFILE_SETTINGS) },
                            onOpenActionsDashboard = { navController.navigate(OrivelleRoutes.ACTIONS_DASHBOARD) },
                            onOpenDocument = { docId -> navController.navigate(OrivelleRoutes.documentDetail(docId)) },
                            onOpenTask = { taskId ->
                                if (taskId == "all") navController.navigate(OrivelleRoutes.PLANNER)
                                else navController.navigate(OrivelleRoutes.taskDetail(taskId))
                            },
                            onToggleTaskDone = { t ->
                                val next = if (t.status == "completed") "pending" else "completed"
                                vm.updateTaskStatus(t, next)
                            },
                            onOpenNotes = { navController.navigate(OrivelleRoutes.NOTES) },
                            onOpenNoteEditor = { noteId -> navController.navigate(OrivelleRoutes.noteEditor(noteId)) },
                            onSaveDashboardLayout = { qn, wk, rv -> vm.updateDashboardWidgets(qn, wk, rv) }
                        )
                    }

                    composable(OrivelleRoutes.VAULT) {
                        VaultHomeScreen(
                            documents = docs,
                            timeZoneId = activeTimeZone,
                            onOpenCapture = {
                                vm.resetCapture()
                                navController.navigate(OrivelleRoutes.CAPTURE)
                            },
                            onOpenDocument = { id -> navController.navigate(OrivelleRoutes.documentDetail(id)) },
                            onToggleFavorite = { vm.toggleDocumentFavorite(it) },
                            onToggleArchive = { vm.toggleDocumentArchive(it) }
                        )
                    }

                    composable(OrivelleRoutes.PLANNER) {
                        PlannerScreen(
                            tasks = tasks,
                            reminders = reminders,
                            timeZoneId = activeTimeZone,
                            onCreateTask = { navController.navigate(OrivelleRoutes.TASK_CREATE) },
                            onCreateReminder = { navController.navigate(OrivelleRoutes.REMINDER_CREATE) },
                            onOpenTask = { id -> navController.navigate(OrivelleRoutes.taskDetail(id)) },
                            onToggleTaskStatus = { t, st -> vm.updateTaskStatus(t, st) },
                            onUpdateReminder = { id, t, m, trig, cat -> vm.updateReminder(context, id, t, m, trig, cat) },
                            onToggleReminder = { vm.toggleReminder(context, it) },
                            onDeleteReminder = { vm.deleteReminder(context, it) },
                            onOpenNotes = { navController.navigate(OrivelleRoutes.NOTES) }
                        )
                    }

                    composable(OrivelleRoutes.ASSISTANT) {
                        AssistantScreen(
                            chatState = chatState,
                            messages = messages,
                            conversations = conversations,
                            initialPrompt = pendingAiPrompt,
                            onClearInitialPrompt = { pendingAiPrompt = null },
                            onSendMessage = { vm.sendAssistantMessage(it, isOnline = isOnline) },
                            onSelectConversation = { vm.selectConversation(it) },
                            onNewConversation = { vm.startNewConversation() },
                            onDeleteConversation = { vm.deleteConversation(it) }
                        )
                    }

                    composable(OrivelleRoutes.CIRCLES) {
                        CirclesScreen(
                            currentUserId = currentUserId,
                            circles = circles,
                            selectedCircleId = selectedCircleId,
                            circleItems = circleItems,
                            onSelectCircle = { vm.selectCircle(it) },
                            onCreateCircle = { name, desc -> vm.createCircle(name, desc) },
                            onAddMember = { c, uid, lbl -> vm.addMemberToCircle(c, uid, lbl) },
                            onRevokeMember = { c, idx -> vm.revokeCircleMember(c, idx) },
                            onLeaveCircle = { c -> vm.leaveCircle(c) },
                            onAddCircleItem = { c, title, assignee -> vm.addCircleItem(c, title, assignee) },
                            onToggleCircleItem = { cid, item -> vm.toggleCircleItem(cid, item) }
                        )
                    }

                    composable(OrivelleRoutes.CAPTURE) {
                        CaptureAndProcessingScreen(
                            captureState = captureState,
                            suggestions = suggestions,
                            onFileExtracted = { payload, uriStr -> vm.stageExtractedPayload(payload, uriStr) },
                            onStageManual = { title, text, url, type -> vm.stageManualOrUrlCapture(title, text, url, type) },
                            onProcessWithAi = { title, cat -> vm.processStagedCaptureWithAi(context, title, cat) },
                            onResetCapture = { vm.resetCapture() },
                            onApproveSuggestion = { s, t, d, dl, p -> vm.approveSuggestion(context, s, t, d, dl, p) },
                            onRejectSuggestion = { vm.rejectSuggestion(it) },
                            onSaveSuggestionForLater = { vm.saveSuggestionForLater(it) },
                            onOpenDocument = { id -> navController.navigate(OrivelleRoutes.documentDetail(id)) },
                            onShowError = { vm.showMessage(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.ACTIONS_DASHBOARD) {
                        ActionsDashboardScreen(
                            suggestions = suggestions,
                            onApprove = { s, t, d, dl, p -> vm.approveSuggestion(context, s, t, d, dl, p) },
                            onReject = { vm.rejectSuggestion(it) },
                            onSaveForLater = { vm.saveSuggestionForLater(it) },
                            onOpenDocument = { id -> navController.navigate(OrivelleRoutes.documentDetail(id)) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = OrivelleRoutes.DOCUMENT_DETAIL,
                        arguments = listOf(navArgument("docId") { type = NavType.StringType })
                    ) { backStack ->
                        val docId = backStack.arguments?.getString("docId").orEmpty()
                        val doc = docs.firstOrNull { it.id == docId }
                        DocumentDetailScreen(
                            document = doc,
                            timeZoneId = activeTimeZone,
                            onToggleFavorite = { vm.toggleDocumentFavorite(it) },
                            onToggleArchive = { vm.toggleDocumentArchive(it) },
                            onEditDocument = { id, title, cat, summary, tags ->
                                vm.updateDocumentDetails(id, title, cat, summary, tags)
                            },
                            onExportMessage = { vm.showMessage(it) },
                            onDelete = { vm.deleteDocument(it) },
                            onAskAiAboutDoc = { prompt ->
                                pendingAiPrompt = prompt
                                navController.navigate(OrivelleRoutes.ASSISTANT) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.TASK_CREATE) {
                        TaskCreateScreen(
                            timeZoneId = activeTimeZone,
                            onSave = { t, d, c, p, dm, dl, r, chk -> vm.createTask(t, d, c, p, dm, dl, r, chk) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = OrivelleRoutes.TASK_DETAIL,
                        arguments = listOf(navArgument("taskId") { type = NavType.StringType })
                    ) { backStack ->
                        val taskId = backStack.arguments?.getString("taskId").orEmpty()
                        val task = tasks.firstOrNull { it.id == taskId }
                        TaskDetailScreen(
                            task = task,
                            onUpdateStatus = { t, st -> vm.updateTaskStatus(t, st) },
                            onToggleChecklist = { t, idx -> vm.toggleTaskChecklistItem(t, idx) },
                            onAddChecklist = { t, lbl -> vm.addChecklistItem(t, lbl) },
                            onDelete = { vm.deleteTask(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.REMINDER_CREATE) {
                        ReminderCreateScreen(
                            onSave = { t, m, trig, cat -> vm.createReminder(context, t, m, trig, cat) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.NOTES) {
                        NotesListScreen(
                            notes = notes,
                            onOpenNote = { id -> navController.navigate(OrivelleRoutes.noteEditor(id)) },
                            onDeleteNote = { vm.deleteNote(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = OrivelleRoutes.NOTE_EDITOR,
                        arguments = listOf(navArgument("noteId") { type = NavType.StringType })
                    ) { backStack ->
                        val noteId = backStack.arguments?.getString("noteId").orEmpty()
                        val existing = if (noteId == "new") null else notes.firstOrNull { it.id == noteId }
                        NoteEditorScreen(
                            existingNote = existing,
                            onSave = { id, t, c, cat, pin -> vm.saveNote(id, t, c, cat, pin) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.SEARCH) {
                        PersonalSearchScreen(
                            documents = docs,
                            tasks = tasks,
                            notes = notes,
                            reminders = reminders,
                            onHitClick = { hit ->
                                when (hit.kind) {
                                    "Document" -> navController.navigate(OrivelleRoutes.documentDetail(hit.id))
                                    "Task" -> navController.navigate(OrivelleRoutes.taskDetail(hit.id))
                                    "Note" -> navController.navigate(OrivelleRoutes.noteEditor(hit.id))
                                    else -> navController.navigate(OrivelleRoutes.PLANNER)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notifications = notifications,
                            timeZoneId = activeTimeZone,
                            onMarkRead = { vm.markNotificationRead(it) },
                            onMarkAllRead = { vm.markAllNotificationsRead(notifications) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.PROFILE_SETTINGS) {
                        ProfileAndSettingsScreen(
                            currentUserId = currentUserId,
                            profile = profile,
                            localPrefs = localPrefs,
                            onUpdateSettings = { n, p, l, tz, th, nr, nd, np ->
                                vm.updateSettings(n, p, l, tz, th, nr, nd, np)
                            },
                            onOpenPrivacyStorage = { navController.navigate(OrivelleRoutes.PRIVACY_STORAGE) },
                            onOpenPermissions = { navController.navigate(OrivelleRoutes.PERMISSIONS) },
                            onOpenHelp = { navController.navigate(OrivelleRoutes.HELP_CENTER) },
                            onOpenDeleteAccount = {
                                vm.resetDeleteAccountState()
                                navController.navigate(OrivelleRoutes.ACCOUNT_DELETE)
                            },
                            onSignOut = {
                                signOutUser(context, credentialManager, scope)
                            },
                            onCopyMessage = { vm.showMessage(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.PRIVACY_STORAGE) {
                        PrivacyAndStorageScreen(
                            profile = profile,
                            documentsCount = docs.size,
                            exportedJson = exportedJson,
                            onExportData = { vm.exportDataJson() },
                            onClearExport = { vm.clearExportedJson() },
                            onCopyMessage = { vm.showMessage(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(OrivelleRoutes.PERMISSIONS) {
                        PermissionsScreen(onBack = { navController.popBackStack() })
                    }

                    composable(OrivelleRoutes.HELP_CENTER) {
                        HelpCenterScreen(onBack = { navController.popBackStack() })
                    }

                    composable(OrivelleRoutes.ACCOUNT_DELETE) {
                        AccountDeleteScreen(
                            deleteState = deleteAccountState,
                            onConfirmDelete = {
                                vm.deleteAccount(context) {}
                            },
                            onReauthAndDelete = {
                                vm.reauthenticateAndDeleteAccount(context, credentialManager) {}
                            },
                            onBack = {
                                vm.resetDeleteAccountState()
                                navController.popBackStack()
                            }
                        )
                    }
                }
                }
            }
        }
    }
}
