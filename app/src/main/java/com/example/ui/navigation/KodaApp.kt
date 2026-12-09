package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ai.KodaAiEngine
import com.example.data.local.GuestLocalRepository
import com.example.data.local.LocalProjectStore
import com.example.data.local.SafProjectRepository
import com.example.data.model.UserPersona
import com.example.data.repository.KodaFirestoreRepository
import com.example.data.repository.KodaSessionRepository
import com.example.device.DeviceActionExecutor
import com.example.device.MediaStoreImageSaver
import com.example.device.VoiceConversationManager
import com.example.ui.auth.AuthScreen
import com.example.ui.persona.PersonaScreen
import com.example.ui.projects.ProjectsScreen
import com.example.ui.tools.ToolsScreen
import com.example.ui.tools.ToolsViewModel
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.KodaViewModel
import com.example.ui.workspace.ChatSpaceScreen
import com.example.ui.workspace.CodeSpaceScreen
import com.example.ui.workspace.WorkspaceMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val ROUTE_CHAT = "chat"
private const val ROUTE_CODE = "code"
private const val ROUTE_PROJECTS = "projects"
private const val ROUTE_TOOLS = "tools"
private const val ROUTE_PERSONA = "persona"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val kodaTabs = listOf(
    NavTab(
        route = ROUTE_CHAT,
        label = "Söhbət",
        selectedIcon = Icons.AutoMirrored.Filled.Chat,
        unselectedIcon = Icons.AutoMirrored.Outlined.Chat,
        testTag = "nav_tab_chat"
    ),
    NavTab(
        route = ROUTE_CODE,
        label = "Kod",
        selectedIcon = Icons.Filled.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_tab_code"
    ),
    NavTab(
        route = ROUTE_PROJECTS,
        label = "Layihələr",
        selectedIcon = Icons.Filled.FolderOpen,
        unselectedIcon = Icons.Outlined.FolderOpen,
        testTag = "nav_tab_projects"
    ),
    NavTab(
        route = ROUTE_TOOLS,
        label = "Alətlər",
        selectedIcon = Icons.Filled.Construction,
        unselectedIcon = Icons.Outlined.Construction,
        testTag = "nav_tab_tools"
    ),
    NavTab(
        route = ROUTE_PERSONA,
        label = "AI-m",
        selectedIcon = Icons.Filled.Psychology,
        unselectedIcon = Icons.Outlined.Psychology,
        testTag = "nav_tab_persona"
    )
)

@Composable
fun KodaRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localStore = remember(context) { LocalProjectStore(context.applicationContext) }
    val guestModeState by remember(localStore) {
        localStore.guestModeEnabled.map<Boolean, Boolean?> { it }
    }.collectAsStateWithLifecycle(initialValue = null)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val isGuestResolved = guestModeState
    if (user == null && isGuestResolved == null) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    if (user == null && isGuestResolved == false) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                scope.launch { localStore.setGuestModeEnabled(false) }
            },
            onContinueAsGuest = {
                scope.launch { localStore.setGuestModeEnabled(true) }
            }
        )
    } else {
        val isGuest = user == null
        val uid = user?.uid ?: "guest_local"
        key(uid, isGuest) {
            val kodaViewModel: KodaViewModel = viewModel(
                key = "${uid}_$isGuest",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val sessionRepo: KodaSessionRepository = if (isGuest) {
                            GuestLocalRepository(app)
                        } else {
                            val dbId = app.getString(R.string.firestore_database_id)
                            KodaFirestoreRepository(FirebaseFirestore.getInstance(dbId))
                        }
                        KodaViewModel(
                            currentUserId = uid,
                            isGuestMode = isGuest,
                            firestoreRepo = sessionRepo,
                            localStore = LocalProjectStore(app),
                            safRepo = SafProjectRepository(app),
                            aiEngine = KodaAiEngine(),
                            voiceManager = VoiceConversationManager(app),
                            deviceExecutor = DeviceActionExecutor(app)
                        )
                    }
                }
            )
            val toolsViewModel: ToolsViewModel = viewModel(
                key = "${uid}_${isGuest}_tools",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        ToolsViewModel(
                            aiEngine = KodaAiEngine(),
                            imageSaver = MediaStoreImageSaver(app),
                            deviceExecutor = DeviceActionExecutor(app)
                        )
                    }
                }
            )
            AuthenticatedScaffold(
                viewModel = kodaViewModel,
                toolsViewModel = toolsViewModel,
                onGoogleLinkedFromGuest = {
                    currentUser = Firebase.auth.currentUser
                    scope.launch { localStore.setGuestModeEnabled(false) }
                },
                onExitGuestMode = {
                    scope.launch { localStore.setGuestModeEnabled(false) }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedScaffold(
    viewModel: KodaViewModel,
    toolsViewModel: ToolsViewModel,
    onGoogleLinkedFromGuest: () -> Unit,
    onExitGuestMode: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_CHAT
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val personaState by viewModel.personaState.collectAsStateWithLifecycle()
    val persona = (personaState as? DataUiState.Success)?.data ?: UserPersona()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val navColors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val railColors = NavigationRailItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                if (!useRail) {
                    androidx.compose.foundation.layout.Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            kodaTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    colors = navColors,
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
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
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        kodaTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                colors = railColors,
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_CHAT
                    ) {
                        composable(ROUTE_CHAT) {
                            ChatSpaceScreen(viewModel = viewModel)
                        }
                        composable(ROUTE_CODE) {
                            CodeSpaceScreen(
                                viewModel = viewModel,
                                onNavigateToProjects = { navigateTo(ROUTE_PROJECTS) }
                            )
                        }
                        composable(ROUTE_PROJECTS) {
                            ProjectsScreen(
                                viewModel = viewModel,
                                onOpenWorkspace = { navigateTo(ROUTE_CODE) }
                            )
                        }
                        composable(ROUTE_TOOLS) {
                            ToolsScreen(
                                toolsViewModel = toolsViewModel,
                                persona = persona,
                                onShowSnackbar = { msg ->
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onSendToWorkspace = { draft ->
                                    val looksLikeCode = draft.contains("JSON", ignoreCase = true) ||
                                        draft.contains("Kotlin", ignoreCase = true) ||
                                        draft.contains("TypeScript", ignoreCase = true) ||
                                        draft.contains("```")
                                    val targetMode = if (looksLikeCode) WorkspaceMode.CODE else WorkspaceMode.CHAT
                                    viewModel.setDraftPrompt(draft, targetMode)
                                    navigateTo(if (targetMode == WorkspaceMode.CODE) ROUTE_CODE else ROUTE_CHAT)
                                }
                            )
                        }
                        composable(ROUTE_PERSONA) {
                            PersonaScreen(
                                viewModel = viewModel,
                                onGoogleLinkedFromGuest = onGoogleLinkedFromGuest,
                                onExitGuestMode = onExitGuestMode
                            )
                        }
                    }
                }
            }
        }
    }
}
