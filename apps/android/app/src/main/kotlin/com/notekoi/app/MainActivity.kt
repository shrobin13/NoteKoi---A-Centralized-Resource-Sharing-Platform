package com.notekoi.app

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.notekoi.core.auth.SessionManager
import com.notekoi.core.auth.SessionState
import com.notekoi.core.database.DownloadedFileDao
import com.notekoi.core.database.DownloadedFileEntity
import com.notekoi.core.model.ProfileVerificationStatus
import com.notekoi.core.model.SemesterCourseItem
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.model.UserType
import com.notekoi.core.network.LogoutRequest
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.network.UpdateProfileRequest
import com.notekoi.core.ui.components.BottomBarTabItem
import com.notekoi.core.ui.components.NoteKoiBottomBar
import com.notekoi.core.ui.components.NoteKoiSubScreenTopBar
import com.notekoi.core.ui.components.NoteKoiTopAppBar
import com.notekoi.core.ui.components.NoteKoiUploadFab
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.feature.admin.AdminDestinationHost
import com.notekoi.feature.auth.AuthFlowScreen
import com.notekoi.feature.auth.ResubmitProfileDialog
import com.notekoi.feature.auth.SessionRevokedDialog
import com.notekoi.feature.auth.SignOutConfirmDialog
import com.notekoi.feature.home.HomeScreen
import com.notekoi.feature.inbox.InboxScreen
import com.notekoi.feature.inbox.InboxViewModel
import com.notekoi.feature.inbox.ProfileScreen
import com.notekoi.feature.library.LibraryScreen
import com.notekoi.feature.myspace.MySpaceScreen
import com.notekoi.feature.myspace.SavedOfflineScreen
import com.notekoi.feature.resource.ResourceDetailScreen
import com.notekoi.feature.review.ReviewDestinationHost
import com.notekoi.feature.upload.ProgressiveUploadDialog
import com.notekoi.feature.upload.UploadWorker
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class RootTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    LIBRARY("Library", Icons.AutoMirrored.Outlined.MenuBook),
    MY_SPACE("My Space", Icons.Outlined.FolderOpen),
    CONSOLE("Console", Icons.Outlined.AdminPanelSettings),
    PROFILE("Profile", Icons.Outlined.AccountCircle),
    SAVED_OFFLINE("Saved offline", Icons.Outlined.DownloadDone),
    ACCOUNT("Account", Icons.Outlined.Login),
}

internal fun rootTabsFor(session: SessionState): List<RootTab> = when (session) {
    is SessionState.Guest, is SessionState.Revoked -> listOf(
        RootTab.LIBRARY,
        RootTab.SAVED_OFFLINE,
        RootTab.ACCOUNT,
    )
    is SessionState.Authenticated -> {
        val hasAuthority = authoritySectionsFor(session.user).isNotEmpty()
        if (hasAuthority) {
            listOf(
                RootTab.HOME,
                RootTab.LIBRARY,
                RootTab.MY_SPACE,
                RootTab.CONSOLE,
                RootTab.PROFILE,
            )
        } else {
            listOf(
                RootTab.HOME,
                RootTab.LIBRARY,
                RootTab.MY_SPACE,
                RootTab.PROFILE,
            )
        }
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var sessionManager: SessionManager
    @Inject lateinit var api: NoteKoiApi
    @Inject lateinit var downloadedFileDao: DownloadedFileDao

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sessionManager.setOffline(!isNetworkAvailable())

        setContent {
            NoteKoiTheme {
                val windowSize = calculateWindowSizeClass(this)
                val useRail = windowSize.widthSizeClass != WindowWidthSizeClass.Compact
                val session by sessionManager.state.collectAsStateWithLifecycle()
                val savedFiles by downloadedFileDao.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
                val scope = rememberCoroutineScope()

                NoteKoiAppShell(
                    session = session,
                    useRail = useRail,
                    savedFiles = savedFiles,
                    onAcknowledgeRevocation = { sessionManager.acknowledgeRevocation() },
                    onSignOut = {
                        scope.launch {
                            runCatching { api.logout(LogoutRequest()) }
                            sessionManager.onExplicitSignOut()
                        }
                    },
                    onUpdateDisplayName = { newName ->
                        scope.launch {
                            runCatching {
                                val updated = api.updateProfile(UpdateProfileRequest(name = newName)).data
                                sessionManager.updateUser(updated)
                            }
                        }
                    },
                    onClearPreviewCache = {
                        runCatching {
                            cacheDir.deleteRecursively()
                            cacheDir.mkdirs()
                        }
                    },
                )
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return false
        val network: Network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

@Composable
fun NoteKoiAppShell(
    session: SessionState,
    useRail: Boolean,
    onAcknowledgeRevocation: () -> Unit,
    onSignOut: () -> Unit,
    onUpdateDisplayName: (String) -> Unit = {},
    onClearPreviewCache: () -> Unit = {},
    savedFiles: List<DownloadedFileEntity> = emptyList(),
) {
    var showAuthScreen by remember { mutableStateOf(false) }
    var openResourceId by remember { mutableStateOf<String?>(null) }
    var autoPreviewResource by remember { mutableStateOf(false) }
    var showUploadDialog by remember { mutableStateOf(false) }
    var showResubmitDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showInboxOverlay by remember { mutableStateOf(false) }
    var isLibraryCourseDetailOpen by remember { mutableStateOf(false) }
    var pendingLibraryCourse by remember { mutableStateOf<SemesterCourseItem?>(null) }

    val inboxViewModel: InboxViewModel = hiltViewModel()
    val inboxState by inboxViewModel.uiState.collectAsStateWithLifecycle()
    val unreadCount = inboxState.unreadCount

    val authorityBadgeViewModel: AuthorityBadgeViewModel = hiltViewModel()
    val authorityPendingCounts by authorityBadgeViewModel.pendingCounts.collectAsStateWithLifecycle()
    val authorityHealthState by authorityBadgeViewModel.healthState.collectAsStateWithLifecycle()
    val authorityIsRefreshing by authorityBadgeViewModel.isRefreshing.collectAsStateWithLifecycle()
    val authorityTotalPending = remember(authorityPendingCounts) {
        deduplicatedPendingTotal(authorityPendingCounts)
    }

    val auth = session as? SessionState.Authenticated
    var openedCourseFromHome by remember(auth?.user?.id) { mutableStateOf(false) }
    val isOffline = auth?.isOffline == true
    val authoritySections = remember(auth?.user) { authoritySectionsFor(auth?.user) }
    var activeAuthorityDestination by remember(auth?.user?.id) { mutableStateOf<AuthorityDestination?>(null) }
    val authorityHistory = remember(auth?.user?.id) { mutableStateListOf<AuthorityDestination>() }
    val navigateAuthority: (AuthorityDestination) -> Unit = { target ->
        pushAuthorityHistory(activeAuthorityDestination, target, authorityHistory)
        activeAuthorityDestination = target
    }
    val exitAuthorityConsole: () -> Unit = {
        authorityHistory.clear()
        activeAuthorityDestination = null
    }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val appContext = LocalContext.current.applicationContext

    LaunchedEffect(Unit) {
        val seenSucceededIds = mutableSetOf<java.util.UUID>()
        var initialized = false
        withContext(Dispatchers.IO) { WorkManager.getInstance(appContext) }
            .getWorkInfosByTagFlow(UploadWorker.TAG_UPLOAD)
            .collect { infos ->
                if (!initialized) {
                    infos.filter { it.state == WorkInfo.State.SUCCEEDED }.forEach { seenSucceededIds.add(it.id) }
                    initialized = true
                } else {
                    infos.filter { it.state == WorkInfo.State.SUCCEEDED && seenSucceededIds.add(it.id) }
                        .forEach { info ->
                            val uploadedTitle = info.outputData.getString(UploadWorker.KEY_TITLE) ?: "File"
                            snackbarHostState.showSnackbar("Uploaded \"$uploadedTitle\"")
                        }
                }
            }
    }

    LaunchedEffect(auth?.user?.id) {
        // Clear transient authenticated overlays and nested routes whenever the active account changes or signs out.
        openResourceId = null
        autoPreviewResource = false
        showUploadDialog = false
        showResubmitDialog = false
        showInboxOverlay = false
        showSignOutConfirm = false
        isLibraryCourseDetailOpen = false
        pendingLibraryCourse = null
        openedCourseFromHome = false
        activeAuthorityDestination = null
        authorityHistory.clear()
    }

    LaunchedEffect(auth?.user?.id, auth?.user?.roles, isOffline) {
        if (auth != null && !isOffline) {
            inboxViewModel.load()
        }
        authorityBadgeViewModel.refresh(auth?.user, isOffline)
    }

    if (showAuthScreen && session !is SessionState.Authenticated) {
        BackHandler { showAuthScreen = false }
        AuthFlowScreen(
            onAuthenticated = { showAuthScreen = false },
            onContinueAsGuest = { showAuthScreen = false },
        )
        return
    }

    openResourceId?.let { resourceId ->
        BackHandler {
            openResourceId = null
            autoPreviewResource = false
        }
        ResourceDetailScreen(
            resourceId = resourceId,
            autoPreview = autoPreviewResource,
            onBack = {
                openResourceId = null
                autoPreviewResource = false
            },
        )
        return
    }

    val tabs = remember(session) { rootTabsFor(session) }
    var selectedTab by remember(tabs, auth?.user?.id) { mutableStateOf(tabs.first()) }
    val tabHistory = remember(tabs, auth?.user?.id) { mutableStateListOf<RootTab>() }
    val selectRootTab: (RootTab) -> Unit = { target ->
        if (target != RootTab.LIBRARY) {
            openedCourseFromHome = false
        }
        if (target != RootTab.CONSOLE) {
            exitAuthorityConsole()
        }
        pushTabHistory(selectedTab, target, tabHistory)
        selectedTab = target
    }
    var mySpaceInitialTab by remember(auth?.user?.id) { mutableIntStateOf(0) }
    val isGuest = auth == null
    val isActiveUser = auth != null &&
        (auth.user.type == UserType.PLATFORM_ADMIN ||
            auth.user.profile?.verificationStatus == ProfileVerificationStatus.ACTIVE)

    BackHandler(enabled = selectedTab != tabs.first() || tabHistory.isNotEmpty()) {
        popTabHistory(selectedTab, tabs.first(), tabHistory)?.let { selectedTab = it }
    }

    if (showInboxOverlay) {
        BackHandler { showInboxOverlay = false }
        Scaffold(
            topBar = {
                NoteKoiSubScreenTopBar(
                    title = "Inbox",
                    subtitle = if (unreadCount > 0) "$unreadCount unread" else "Notifications",
                    onBack = { showInboxOverlay = false },
                    applyStatusBarPadding = true,
                )
            },
        ) { innerPad ->
            Box(modifier = Modifier.padding(innerPad)) {
                InboxScreen(
                    onOpenResource = {
                        openResourceId = it
                        showInboxOverlay = false
                    },
                    onOpenMySpace = {
                        activeAuthorityDestination = null
                        mySpaceInitialTab = 0
                        selectRootTab(RootTab.MY_SPACE)
                        showInboxOverlay = false
                    },
                    onOpenReview = {
                        if (RootTab.CONSOLE in tabs) {
                            selectRootTab(RootTab.CONSOLE)
                            defaultAuthorityDestinationFor(auth?.user)?.let(navigateAuthority)
                        }
                        showInboxOverlay = false
                    },
                    onBrowseLibrary = {
                        activeAuthorityDestination = null
                        selectRootTab(RootTab.LIBRARY)
                        showInboxOverlay = false
                    },
                )
            }
        }
        return
    }

    if (activeAuthorityDestination != null) {
        BackHandler {
            activeAuthorityDestination = popAuthorityHistory(authorityHistory)
        }
    }

    if (session is SessionState.Revoked) {
        SessionRevokedDialog(
            reason = session.message,
            onSignInAgain = {
                onAcknowledgeRevocation()
                showAuthScreen = true
            },
            onOpenSavedOffline = {
                onAcknowledgeRevocation()
                selectRootTab(if (RootTab.SAVED_OFFLINE in tabs) RootTab.SAVED_OFFLINE else RootTab.MY_SPACE)
                mySpaceInitialTab = 2
            },
        )
    }

    if (showResubmitDialog && auth != null) {
        ResubmitProfileDialog(
            user = auth.user,
            onDismiss = { showResubmitDialog = false },
        )
    }

    if (showUploadDialog) {
        ProgressiveUploadDialog(
            onDismiss = { showUploadDialog = false },
            onEnqueued = { uploadedTitle ->
                showUploadDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Uploading \"$uploadedTitle\"...")
                }
            },
        )
    }

    if (showSignOutConfirm) {
        SignOutConfirmDialog(
            onConfirmSignOut = {
                showSignOutConfirm = false
                exitAuthorityConsole()
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false },
        )
    }

    val showUploadFab = activeAuthorityDestination == null && isActiveUser && !isOffline &&
        (selectedTab == RootTab.HOME || selectedTab == RootTab.LIBRARY || selectedTab == RootTab.MY_SPACE)

    val userInitials = auth?.user?.name
        ?.split(" ")
        ?.mapNotNull { it.firstOrNull()?.uppercaseChar() }
        ?.take(2)
        ?.joinToString("")
        ?.ifEmpty { "NK" } ?: "NK"

    val topAppBarSubtitle = remember(auth) {
        if (auth == null) {
            "Guest · Public Platform"
        } else {
            val user = auth.user
            val profile = user.profile
            val collegeName = profile?.college?.name ?: "NoteKoi College"
            when {
                user.type == UserType.PLATFORM_ADMIN -> "Platform Admin · Global"
                UserRoleType.SUB_ADMIN in user.roles.map { it.role } -> "Sub Admin · $collegeName"
                user.type == UserType.TEACHER -> "Teacher · $collegeName"
                UserRoleType.CR in user.roles.map { it.role } || UserRoleType.CO_CR in user.roles.map { it.role } -> {
                    val sessionName = profile?.session?.name ?: ""
                    if (sessionName.isNotBlank()) "CR · $collegeName · $sessionName" else "CR · $collegeName"
                }
                else -> {
                    val sessionName = profile?.session?.name ?: ""
                    if (sessionName.isNotBlank()) "$collegeName · $sessionName" else collegeName
                }
            }
        }
    }

    val activeAuthoritySection = remember(activeAuthorityDestination, authoritySections) {
        val dest = activeAuthorityDestination ?: return@remember null
        authoritySections.firstOrNull { it.tier == dest.tier }
    }

    val hideOuterBarForHome =
        activeAuthorityDestination == null && selectedTab == RootTab.HOME
    val hideOuterBarForConsoleHub =
        activeAuthorityDestination == null && selectedTab == RootTab.CONSOLE
    val hideOuterBarForCourseDetail =
        activeAuthorityDestination == null &&
            selectedTab == RootTab.LIBRARY &&
            isLibraryCourseDetailOpen
    val useFloatingGlassBar = !useRail && activeAuthorityDestination == null
    val bottomBarHazeState = remember { HazeState() }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = if (useFloatingGlassBar) {
                    Modifier.navigationBarsPadding().padding(bottom = 84.dp)
                } else {
                    Modifier
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = when {
            hideOuterBarForHome || hideOuterBarForConsoleHub -> WindowInsets(0, 0, 0, 0)
            useFloatingGlassBar -> ScaffoldDefaults.contentWindowInsets.exclude(WindowInsets.navigationBars)
            else -> ScaffoldDefaults.contentWindowInsets
        },
        topBar = {
            if (activeAuthorityDestination != null) {
                NoteKoiSubScreenTopBar(
                    title = activeAuthorityDestination!!.label,
                    subtitle = activeAuthoritySection?.scopeSubtitle,
                    onBack = { activeAuthorityDestination = popAuthorityHistory(authorityHistory) },
                    applyStatusBarPadding = true,
                )
            } else if (!hideOuterBarForCourseDetail && !hideOuterBarForHome && !hideOuterBarForConsoleHub) {
                NoteKoiTopAppBar(
                    title = selectedTab.label,
                    subtitle = topAppBarSubtitle,
                    isOffline = isOffline,
                    isGuest = isGuest,
                    userInitials = userInitials,
                    unreadNotificationCount = unreadCount,
                    onNotificationClick = { showInboxOverlay = true },
                    onSearchClick = null,
                    onProfileOrSignInClick = {
                        if (isGuest) {
                            showAuthScreen = true
                        } else if (RootTab.PROFILE in tabs) {
                            selectRootTab(RootTab.PROFILE)
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (showUploadFab && useRail) {
                NoteKoiUploadFab(
                    onClick = { showUploadDialog = true },
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (useFloatingGlassBar) Modifier.haze(state = bottomBarHazeState) else Modifier),
            ) {
                if (useRail && activeAuthorityDestination == null) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = {
                                    if (tab == RootTab.ACCOUNT) {
                                        showAuthScreen = true
                                    } else {
                                        selectRootTab(tab)
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    val currentAuthorityDest = activeAuthorityDestination
                    if (currentAuthorityDest != null && !useRail) {
                        val adminDest = adminDestinationFor(currentAuthorityDest)
                        val reviewDest = reviewDestinationFor(currentAuthorityDest)
                        if (adminDest != null) {
                            AdminDestinationHost(
                                destination = adminDest,
                                onOpenResource = { openResourceId = it },
                                onDataMutated = { authorityBadgeViewModel.refresh(auth?.user, isOffline) },
                                onNavigate = { targetAdmin ->
                                    navigateAuthority(authorityDestinationFor(targetAdmin))
                                },
                            )
                        } else if (reviewDest != null) {
                            ReviewDestinationHost(
                                destination = reviewDest,
                                onOpenResource = { openResourceId = it },
                                onDataMutated = { authorityBadgeViewModel.refresh(auth?.user, isOffline) },
                            )
                        }
                    } else {
                        when (selectedTab) {
                            RootTab.HOME -> HomeScreen(
                                onOpenSavedOffline = {
                                    mySpaceInitialTab = 2
                                    selectRootTab(RootTab.MY_SPACE)
                                },
                                onOpenResubmit = { showResubmitDialog = true },
                                onOpenResource = { openResourceId = it },
                                onOpenLibrary = { selectRootTab(RootTab.LIBRARY) },
                                onOpenCourse = { course ->
                                    pendingLibraryCourse = course
                                    openedCourseFromHome = true
                                    selectRootTab(RootTab.LIBRARY)
                                },
                                onOpenInbox = { showInboxOverlay = true },
                                unreadNotificationCount = unreadCount,
                                urgentReviewCount = authorityTotalPending,
                                onOpenConsole = {
                                    if (RootTab.CONSOLE in tabs) selectRootTab(RootTab.CONSOLE)
                                },
                                onRefreshBadges = {
                                    authorityBadgeViewModel.refresh(auth?.user, isOffline, isUserRefresh = true)
                                },
                            )
                            RootTab.LIBRARY -> LibraryScreen(
                                onOpenResource = {
                                    autoPreviewResource = false
                                    openResourceId = it
                                },
                                onViewNow = {
                                    autoPreviewResource = true
                                    openResourceId = it
                                },
                                onCourseDetailVisibilityChanged = { isOpen ->
                                    isLibraryCourseDetailOpen = isOpen
                                },
                                pendingOpenCourse = pendingLibraryCourse,
                                onPendingCourseConsumed = { pendingLibraryCourse = null },
                                onBackFromCourse = if (openedCourseFromHome) {
                                    {
                                        openedCourseFromHome = false
                                        tabHistory.removeAll { it == RootTab.LIBRARY }
                                        selectedTab = RootTab.HOME
                                    }
                                } else {
                                    null
                                },
                                onShowSnackbar = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                            )
                            RootTab.MY_SPACE -> MySpaceScreen(
                                initialTab = mySpaceInitialTab,
                                onOpenResource = {
                                    autoPreviewResource = false
                                    openResourceId = it
                                },
                                onViewNow = {
                                    autoPreviewResource = true
                                    openResourceId = it
                                },
                                onOpenOfflineFile = {
                                    autoPreviewResource = false
                                    openResourceId = it.resourceId
                                },
                                onOpenUploadNewVersion = {
                                    autoPreviewResource = false
                                    openResourceId = it
                                },
                                onUploadClick = {
                                    if (auth?.user?.profile?.verificationStatus == ProfileVerificationStatus.REJECTED) {
                                        showResubmitDialog = true
                                    } else if (isActiveUser && !isOffline) {
                                        showUploadDialog = true
                                    }
                                },
                                onShowSnackbar = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                            )
                            RootTab.CONSOLE -> {
                                if (useRail) {
                                    // Tablet split-pane: Console Hub list stays visible alongside active destination
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        ConsoleHubScreen(
                                            sections = authoritySections,
                                            activeDestination = activeAuthorityDestination,
                                            pendingCounts = authorityPendingCounts,
                                            healthState = authorityHealthState,
                                            unreadNotificationCount = unreadCount,
                                            isRefreshing = authorityIsRefreshing,
                                            onRefresh = {
                                                authorityBadgeViewModel.refresh(auth?.user, isOffline, isUserRefresh = true)
                                            },
                                            onNotificationClick = { showInboxOverlay = true },
                                            onSelectDestination = { dest -> navigateAuthority(dest) },
                                            bottomPadding = 24.dp,
                                            modifier = Modifier.width(340.dp),
                                        )
                                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            val dest = activeAuthorityDestination ?: defaultAuthorityDestinationFor(auth?.user)
                                            if (dest != null) {
                                                val adminDest = adminDestinationFor(dest)
                                                val reviewDest = reviewDestinationFor(dest)
                                                if (adminDest != null) {
                                                    AdminDestinationHost(
                                                        destination = adminDest,
                                                        onOpenResource = { openResourceId = it },
                                                        onDataMutated = { authorityBadgeViewModel.refresh(auth?.user, isOffline) },
                                                        onNavigate = { targetAdmin ->
                                                            navigateAuthority(authorityDestinationFor(targetAdmin))
                                                        },
                                                    )
                                                } else if (reviewDest != null) {
                                                    ReviewDestinationHost(
                                                        destination = reviewDest,
                                                        onOpenResource = { openResourceId = it },
                                                        onDataMutated = { authorityBadgeViewModel.refresh(auth?.user, isOffline) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    ConsoleHubScreen(
                                        sections = authoritySections,
                                        activeDestination = activeAuthorityDestination,
                                        pendingCounts = authorityPendingCounts,
                                        healthState = authorityHealthState,
                                        unreadNotificationCount = unreadCount,
                                        isRefreshing = authorityIsRefreshing,
                                        onRefresh = {
                                            authorityBadgeViewModel.refresh(auth?.user, isOffline, isUserRefresh = true)
                                        },
                                        onNotificationClick = { showInboxOverlay = true },
                                        onSelectDestination = { dest -> navigateAuthority(dest) },
                                    )
                                }
                            }
                            RootTab.PROFILE -> {
                                if (auth != null) {
                                    ProfileScreen(
                                        user = auth.user,
                                        savedFiles = savedFiles,
                                        onUpdateDisplayName = onUpdateDisplayName,
                                        onClearPreviewCache = onClearPreviewCache,
                                        onSignOutClick = { showSignOutConfirm = true },
                                        onOpenResubmitDialog = { showResubmitDialog = true },
                                    )
                                }
                            }
                            RootTab.SAVED_OFFLINE, RootTab.ACCOUNT -> SavedOfflineScreen(
                                onOpenOfflineFile = { openResourceId = it.resourceId },
                                onUpdateOfflineCopy = { openResourceId = it },
                            )
                        }
                    }
                }
            }
            if (useFloatingGlassBar) {
                if (showUploadFab) {
                    NoteKoiUploadFab(
                        onClick = { showUploadDialog = true },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 16.dp, bottom = 84.dp),
                    )
                }
                NoteKoiBottomBar(
                    tabs = remember(tabs, authorityTotalPending) {
                        tabs.map {
                            BottomBarTabItem(
                                id = it.name,
                                label = it.label,
                                icon = it.icon,
                                selectedIcon = it.icon,
                                hasDot = it == RootTab.CONSOLE && authorityTotalPending > 0,
                            )
                        }
                    },
                    selectedTabId = selectedTab.name,
                    onSelectTab = { id ->
                        tabs.firstOrNull { it.name == id }?.let { tab ->
                            if (tab == RootTab.ACCOUNT) {
                                showAuthScreen = true
                            } else {
                                selectRootTab(tab)
                            }
                        }
                    },
                    hazeState = bottomBarHazeState,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

internal fun pushTabHistory(
    currentTab: RootTab,
    targetTab: RootTab,
    history: MutableList<RootTab>,
) {
    if (targetTab != currentTab && history.lastOrNull() != currentTab) {
        history.add(currentTab)
    }
}

internal fun popTabHistory(
    currentTab: RootTab,
    startTab: RootTab,
    history: MutableList<RootTab>,
): RootTab? {
    while (history.isNotEmpty()) {
        val prev = history.removeAt(history.lastIndex)
        if (prev != currentTab) return prev
    }
    return if (currentTab != startTab) startTab else null
}

internal fun pushAuthorityHistory(
    current: AuthorityDestination?,
    target: AuthorityDestination,
    history: MutableList<AuthorityDestination>,
) {
    if (current != null && target != current && history.lastOrNull() != current) {
        history.add(current)
    }
}

internal fun popAuthorityHistory(
    history: MutableList<AuthorityDestination>,
): AuthorityDestination? = if (history.isNotEmpty()) history.removeAt(history.lastIndex) else null
