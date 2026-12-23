package com.notekoi.feature.myspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notekoi.core.database.DownloadedFileEntity
import com.notekoi.core.model.AudienceType
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.FolderItem
import com.notekoi.core.model.PromotionRequestItem
import com.notekoi.core.model.ResourceListItem
import com.notekoi.core.model.ResourceState
import com.notekoi.core.model.ResourceType
import com.notekoi.core.model.UploaderType
import com.notekoi.core.ui.components.*
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.core.ui.theme.noteKoiCardContainerColor

private const val UNASSIGNED_FOLDER_ID = "__UNASSIGNED__"

enum class MySpaceTab(val label: String) {
    UPLOADS("Uploads"),
    FOLDERS("Folders"),
    SAVED_OFFLINE("Saved offline"),
}

private fun initialMySpaceTab(initialTab: Int, canUsePersonalFolders: Boolean): MySpaceTab = when {
    initialTab >= 2 -> MySpaceTab.SAVED_OFFLINE
    initialTab == 1 && canUsePersonalFolders -> MySpaceTab.FOLDERS
    else -> MySpaceTab.UPLOADS
}

// ---------------------------------------------------------------------------
// Stateful My Space Screen
// ---------------------------------------------------------------------------

@Composable
fun MySpaceScreen(
    initialTab: Int = 0,
    onOpenResource: (String) -> Unit,
    onViewNow: (String) -> Unit = onOpenResource,
    onOpenOfflineFile: (DownloadedFileEntity) -> Unit,
    onUploadClick: () -> Unit,
    onOpenUploadNewVersion: (String) -> Unit = onOpenResource,
    viewModel: MySpaceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedOffline by viewModel.savedOffline.collectAsStateWithLifecycle()
    var selectedTab by remember(initialTab) {
        mutableStateOf(initialMySpaceTab(initialTab, state.canUsePersonalFolders))
    }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(initialTab, state.canUsePersonalFolders) {
        if (initialTab == 1 && state.canUsePersonalFolders) {
            selectedTab = MySpaceTab.FOLDERS
        } else if (selectedTab == MySpaceTab.FOLDERS && !state.canUsePersonalFolders) {
            selectedTab = MySpaceTab.UPLOADS
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadAll()
    }

    LaunchedEffect(state.errorMessage, state.successMessage) {
        val message = state.successMessage ?: state.errorMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearMessages()
        }
    }

    val allFolders = remember(state.folders, state.flatFolders) {
        if (state.flatFolders.isNotEmpty()) state.flatFolders else flattenFolderTree(state.folders)
    }
    val folderPaths = remember(state.folderPaths, allFolders) {
        if (state.folderPaths.isNotEmpty()) state.folderPaths else buildFolderPathMap(allFolders)
    }

    // Dialogs & Sheets
    if (state.isNewFolderDialogOpen) {
        var folderName by remember { mutableStateOf("") }
        val isSubfolder = state.activeFolderId != null
        AlertDialog(
            onDismissRequest = { viewModel.openNewFolderDialog(false) },
            title = {
                Text(
                    text = if (isSubfolder) "New Subfolder" else "New Personal Folder",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text(if (isSubfolder) "Subfolder name" else "Folder name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.createFolder(folderName) },
                    enabled = folderName.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.openNewFolderDialog(false) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (state.editingFolder != null) {
        val folder = state.editingFolder!!
        var renameText by remember(folder) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { viewModel.openEditFolder(null) },
            title = { Text("Rename Folder", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New folder name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.updateFolder(folder.id, renameText) },
                    enabled = renameText.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.openEditFolder(null) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (state.deletingFolderId != null) {
        val folderId = state.deletingFolderId!!
        val folder = allFolders.find { it.id == folderId }
        AlertDialog(
            onDismissRequest = { viewModel.openDeleteFolderDialog(null) },
            title = { Text("Delete Folder", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Are you sure you want to delete '${folder?.name ?: "this folder"}'? Uploads in this folder will not be deleted; they will simply become unassigned.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteFolder(folderId) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.openDeleteFolderDialog(null) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (state.isFilterSheetOpen) {
        UploadsFilterSortSheet(
            currentSort = state.sortOption,
            currentStatus = state.selectedStatusFilter,
            currentAudience = state.selectedAudienceFilter,
            currentResourceType = state.selectedResourceTypeFilter,
            onApply = { sort, status, audience, resourceType ->
                viewModel.applyUploadFilters(sort, status, audience, resourceType)
            },
            onReset = viewModel::resetUploadFilters,
            onDismiss = { viewModel.openFilterSheet(false) },
        )
    }

    if (state.isFolderPickerOpen && state.movingResourceId != null && state.canUsePersonalFolders) {
        val movingResource = state.uploads.find { it.id == state.movingResourceId }
            ?: state.activeFolderResources.find { it.id == state.movingResourceId }
        FolderPickerBottomSheet(
            folders = allFolders,
            folderPaths = folderPaths,
            selectedFolderId = movingResource?.folderId,
            onSelectFolder = { targetFolderId ->
                viewModel.moveResourceToFolder(state.movingResourceId!!, targetFolderId)
            },
            onDismiss = { viewModel.openMoveFolder(null) },
        )
    }

    if (state.isBulkShareSheetOpen && state.isTeacher) {
        BulkShareBottomSheet(
            availableSessions = state.availableSessions,
            selectedCount = state.selectedUploadIds.size,
            onShare = { sessionIds -> viewModel.bulkShare(sessionIds) },
            onDismiss = viewModel::closeBulkShareSheet,
        )
    }

    if (state.isPromotionSheetOpen && state.isTeacher) {
        TeacherPromotionRequestsSheet(
            requests = state.pendingPromotionRequests,
            onApprove = { reqId -> viewModel.approvePromotionRequest(reqId) },
            onDismissRequest = { reqId, reason -> viewModel.dismissPromotionRequest(reqId, reason) },
            onDismiss = viewModel::closePromotionSheet,
        )
    }

    val activeFolder = if (state.canUsePersonalFolders) {
        allFolders.find { it.id == state.activeFolderId }
    } else null

    Box(modifier = Modifier.fillMaxSize()) {
        if (activeFolder != null) {
            BackHandler {
                viewModel.openFolder(activeFolder.parentId)
            }

            val breadcrumb = remember(activeFolder.id, allFolders) {
                folderBreadcrumbTrail(activeFolder.id, allFolders)
            }
            val childFolders = remember(activeFolder.id, allFolders) {
                val fromFlat = allFolders.filter { it.parentId == activeFolder.id }
                if (fromFlat.isNotEmpty()) fromFlat else activeFolder.children
            }

            FolderDetailContent(
                folder = activeFolder,
                breadcrumb = breadcrumb,
                childFolders = childFolders,
                linkedUploads = state.activeFolderResources,
                currentCollegeId = state.currentCollegeId,
                isLoading = state.isLoadingFolderResources,
                isRefreshing = state.isRefreshing,
                errorMessage = state.folderResourcesError,
                onBack = { viewModel.openFolder(activeFolder.parentId) },
                onSelectBreadcrumbFolder = { folderId -> viewModel.openFolder(folderId) },
                onOpenSubfolder = { folderId -> viewModel.openFolder(folderId) },
                onCreateSubfolder = { viewModel.openNewFolderDialog(true) },
                onEditFolder = viewModel::openEditFolder,
                onDeleteFolder = viewModel::openDeleteFolderDialog,
                onRefresh = viewModel::refreshActiveFolder,
                onOpenResource = onOpenResource,
                onViewNow = onViewNow,
                onUnlinkResource = { resId -> viewModel.moveResourceToFolder(resId, null) },
                onUploadToFolder = onUploadClick,
            )
        } else {
            MySpaceContent(
                state = state,
                savedOffline = savedOffline,
                selectedTab = selectedTab,
                onTabSelect = { selectedTab = it },
                onSearchQueryChange = viewModel::setSearchQuery,
                onOpenFilterSheet = { viewModel.openFilterSheet(true) },
                onResetFilters = viewModel::resetUploadFilters,
                onToggleTeacherBulkMode = viewModel::toggleTeacherBulkMode,
                onToggleUploadSelect = viewModel::toggleUploadSelection,
                onOpenBulkShare = viewModel::openBulkShareSheet,
                onOpenShareForResource = viewModel::openShareSheetForResource,
                onOpenResource = onOpenResource,
                onViewNow = onViewNow,
                onOpenUploadNewVersion = onOpenUploadNewVersion,
                onOpenMoveFolder = viewModel::openMoveFolder,
                onOpenFolder = viewModel::openFolder,
                onOpenNewFolder = { viewModel.openNewFolderDialog(true) },
                onOpenEditFolder = viewModel::openEditFolder,
                onOpenDeleteFolder = viewModel::openDeleteFolderDialog,
                onOpenOfflineFile = onOpenOfflineFile,
                onUpdateOfflineCopy = onOpenResource,
                onRemoveOffline = viewModel::removeOffline,
                onUploadClick = onUploadClick,
                onBrowseLibraryClick = { selectedTab = MySpaceTab.UPLOADS },
                onOpenPromotionSheet = viewModel::openPromotionSheet,
                onRefresh = viewModel::refreshAll,
                onLoadMoreUploads = viewModel::loadNextUploadsPage,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Stateless My Space Content
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MySpaceContent(
    state: MySpaceUiState,
    savedOffline: List<DownloadedFileEntity>,
    selectedTab: MySpaceTab,
    onTabSelect: (MySpaceTab) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onOpenFilterSheet: () -> Unit = {},
    onResetFilters: () -> Unit = {},
    onToggleTeacherBulkMode: () -> Unit,
    onToggleUploadSelect: (String) -> Unit,
    onOpenBulkShare: () -> Unit,
    onOpenShareForResource: (String) -> Unit = {},
    onOpenResource: (String) -> Unit,
    onViewNow: (String) -> Unit = onOpenResource,
    onOpenUploadNewVersion: (String) -> Unit,
    onOpenMoveFolder: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenNewFolder: () -> Unit,
    onOpenEditFolder: (FolderItem) -> Unit,
    onOpenDeleteFolder: (String) -> Unit,
    onOpenOfflineFile: (DownloadedFileEntity) -> Unit,
    onUpdateOfflineCopy: (String) -> Unit = {},
    onRemoveOffline: (String) -> Unit,
    onUploadClick: () -> Unit,
    onBrowseLibraryClick: () -> Unit,
    onOpenPromotionSheet: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onLoadMoreUploads: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val canUsePersonalFolders = state.canUsePersonalFolders
    val visibleTabs = remember(canUsePersonalFolders) {
        if (canUsePersonalFolders) {
            listOf(MySpaceTab.UPLOADS, MySpaceTab.FOLDERS, MySpaceTab.SAVED_OFFLINE)
        } else {
            listOf(MySpaceTab.UPLOADS, MySpaceTab.SAVED_OFFLINE)
        }
    }
    val resolvedTab = if (selectedTab == MySpaceTab.FOLDERS && !canUsePersonalFolders) {
        MySpaceTab.UPLOADS
    } else {
        selectedTab
    }
    val selectedTabIndex = visibleTabs.indexOf(resolvedTab).coerceAtLeast(0)

    val allFolders = remember(state.folders, state.flatFolders) {
        if (state.flatFolders.isNotEmpty()) state.flatFolders else flattenFolderTree(state.folders)
    }
    val folderPaths = remember(state.folderPaths, allFolders) {
        if (state.folderPaths.isNotEmpty()) state.folderPaths else buildFolderPathMap(allFolders)
    }
    val rootFolders = remember(state.folders) {
        state.folders.filter { it.parentId == null }.ifEmpty { state.folders }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (state.isTeacher && state.teacherBulkMode && resolvedTab == MySpaceTab.UPLOADS) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${state.selectedUploadIds.size} selected",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Button(
                            onClick = onOpenBulkShare,
                            enabled = state.selectedUploadIds.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(
                                text = "Share to batches",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // M3 Primary Tab Row:
            // Students & CRs: Uploads | Saved offline (2 tabs)
            // Teachers & Platform Admins: Uploads | Folders | Saved offline (3 tabs)
            PrimaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
            ) {
                visibleTabs.forEach { tab ->
                    val isSelected = resolvedTab == tab
                    Tab(
                        selected = isSelected,
                        onClick = { onTabSelect(tab) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        text = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                        },
                    )
                }
            }

            // Tab Content
            when (resolvedTab) {
                MySpaceTab.UPLOADS -> UploadsTabContent(
                    uploads = state.uploads,
                    allFolders = allFolders,
                    folderPaths = folderPaths,
                    canUsePersonalFolders = canUsePersonalFolders,
                    currentCollegeId = state.currentCollegeId,
                    searchQuery = state.searchQuery,
                    sortOption = state.sortOption,
                    selectedStatus = state.selectedStatusFilter,
                    selectedAudience = state.selectedAudienceFilter,
                    selectedResourceType = state.selectedResourceTypeFilter,
                    isTeacher = state.isTeacher,
                    teacherBulkMode = state.teacherBulkMode,
                    selectedUploadIds = state.selectedUploadIds,
                    pendingPromotionRequests = state.pendingPromotionRequests,
                    onOpenPromotionSheet = onOpenPromotionSheet,
                    isLoading = state.isLoading,
                    isRefreshing = state.isRefreshing,
                    isLoadingMore = state.isLoadingMoreUploads,
                    hasMore = state.uploadsHasMore,
                    paginationError = state.uploadsPaginationError,
                    errorMessage = state.errorMessage,
                    onSearchQueryChange = onSearchQueryChange,
                    onOpenFilterSheet = onOpenFilterSheet,
                    onResetFilters = onResetFilters,
                    onViewNow = onViewNow,
                    onToggleTeacherBulkMode = onToggleTeacherBulkMode,
                    onToggleUploadSelect = onToggleUploadSelect,
                    onOpenShareForResource = onOpenShareForResource,
                    onOpenResource = onOpenResource,
                    onOpenUploadNewVersion = onOpenUploadNewVersion,
                    onOpenMoveFolder = onOpenMoveFolder,
                    onUploadClick = onUploadClick,
                    onRefresh = onRefresh,
                    onLoadMore = onLoadMoreUploads,
                )
                MySpaceTab.FOLDERS -> FoldersTabContent(
                    folders = rootFolders,
                    isRefreshing = state.isRefreshing,
                    onRefresh = onRefresh,
                    onOpenFolder = onOpenFolder,
                    onOpenNewFolder = onOpenNewFolder,
                    onOpenEditFolder = onOpenEditFolder,
                    onOpenDeleteFolder = onOpenDeleteFolder,
                )
                MySpaceTab.SAVED_OFFLINE -> SavedOfflineTabContent(
                    files = savedOffline,
                    onOpenOfflineFile = onOpenOfflineFile,
                    onUpdateOfflineCopy = onUpdateOfflineCopy,
                    onRemoveOffline = onRemoveOffline,
                    onBrowseLibraryClick = onBrowseLibraryClick,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tab 1: Uploads Content (Drive-Style Compact List + Search/Sort/Filter)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UploadsTabContent(
    uploads: List<ResourceListItem>,
    allFolders: List<FolderItem>,
    folderPaths: Map<String, String>,
    canUsePersonalFolders: Boolean,
    currentCollegeId: String?,
    searchQuery: String,
    sortOption: String,
    selectedStatus: String,
    selectedAudience: String?,
    selectedResourceType: String?,
    isTeacher: Boolean,
    teacherBulkMode: Boolean,
    selectedUploadIds: Set<String>,
    pendingPromotionRequests: List<PromotionRequestItem>,
    onOpenPromotionSheet: () -> Unit,
    isLoading: Boolean,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    paginationError: String?,
    errorMessage: String?,
    onSearchQueryChange: (String) -> Unit,
    onOpenFilterSheet: () -> Unit,
    onResetFilters: () -> Unit,
    onViewNow: (String) -> Unit = {},
    onToggleTeacherBulkMode: () -> Unit,
    onToggleUploadSelect: (String) -> Unit,
    onOpenShareForResource: (String) -> Unit,
    onOpenResource: (String) -> Unit,
    onOpenUploadNewVersion: (String) -> Unit,
    onOpenMoveFolder: (String) -> Unit,
    onUploadClick: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
) {
    var detailsItem by remember { mutableStateOf<ResourceListItem?>(null) }
    var actionSheetItem by remember { mutableStateOf<ResourceListItem?>(null) }
    val listState = rememberLazyListState()

    val activeFilterSummary = remember(sortOption, selectedStatus, selectedAudience, selectedResourceType) {
        buildList {
            if (sortOption != "newest") {
                add("Sort: ${if (sortOption == "oldest") "Oldest" else "Title"}")
            }
            if (selectedStatus != "All") {
                val label = when (selectedStatus) {
                    "APPROVED" -> "Approved"
                    "PENDING" -> "Pending"
                    "IN_REVIEW" -> "In review"
                    "REJECTED" -> "Rejected"
                    else -> selectedStatus
                }
                add("Status: $label")
            }
            if (selectedAudience != null) {
                val label = AudienceType.entries.find { it.name == selectedAudience }?.label ?: selectedAudience
                add("Audience: $label")
            }
            if (selectedResourceType != null) {
                val label = ResourceType.entries.find { it.name == selectedResourceType }?.label ?: selectedResourceType
                add("Type: $label")
            }
        }
    }
    val activeFilterCount = activeFilterSummary.size

    val shouldLoadMore by remember(listState, uploads.size, hasMore, isLoadingMore, isLoading) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            hasMore && !isLoadingMore && !isLoading && totalItems > 0 && lastVisible >= totalItems - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isTeacher && pendingPromotionRequests.isNotEmpty()) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    NoteKoiActionStatusCard(
                        title = "${pendingPromotionRequests.size} platform share request${if (pendingPromotionRequests.size > 1) "s" else ""} from CRs",
                        subtitle = "Review student representative requests to publish your lecture materials platform-wide.",
                        actionLabel = "Review requests",
                        icon = Icons.Outlined.Upgrade,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onAction = onOpenPromotionSheet,
                    )
                }
            }

            // Sleek single-row toolbar: Search field + Tune button (+ Bulk select toggle for Teachers)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            "Search uploads...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search uploads",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                )

                // Sort & Filter button (48.dp) with active count badge
                BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ) {
                                Text(
                                    text = "$activeFilterCount",
                                    style = NoteKoiMonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    },
                ) {
                    OutlinedIconButton(
                        onClick = onOpenFilterSheet,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        colors = IconButtonDefaults.outlinedIconButtonColors(
                            containerColor = if (activeFilterCount > 0) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (activeFilterCount > 0) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Sort and filter uploads",
                        )
                    }
                }

                if (isTeacher) {
                    OutlinedIconButton(
                        onClick = onToggleTeacherBulkMode,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (teacherBulkMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        colors = IconButtonDefaults.outlinedIconButtonColors(
                            containerColor = if (teacherBulkMode) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (teacherBulkMode) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = if (teacherBulkMode) Icons.Outlined.Close else Icons.Outlined.Checklist,
                            contentDescription = if (teacherBulkMode) "Exit bulk select" else "Bulk select uploads",
                        )
                    }
                }
            }

            // Slim active filter summary row
            if (activeFilterSummary.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = activeFilterSummary.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onResetFilters,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 36.dp),
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }

            if (isTeacher && teacherBulkMode) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "Tap rows to select multiple uploads for batch sharing.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            when {
                isLoading && uploads.isEmpty() -> NoteKoiLoadingState("Loading your uploads...")
                errorMessage != null && uploads.isEmpty() -> NoteKoiErrorState(
                    message = errorMessage,
                    onRetry = onRefresh,
                )
                uploads.isEmpty() -> {
                    val hasCriteria = searchQuery.isNotBlank() || activeFilterSummary.isNotEmpty()
                    NoteKoiEmptyState(
                        title = if (hasCriteria) "No matching uploads" else "No uploads yet",
                        description = if (hasCriteria) {
                            "Try clearing your search query or adjusting filters."
                        } else {
                            "Share notes, slides, or assignments with your class."
                        },
                        icon = if (hasCriteria) Icons.Outlined.SearchOff else Icons.Outlined.CloudUpload,
                        actionLabel = if (hasCriteria) "Reset filters" else "Upload",
                        onAction = if (hasCriteria) onResetFilters else onUploadClick,
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 0.dp, bottom = 172.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(uploads, key = { it.id }) { item ->
                            val isSelected = item.id in selectedUploadIds
                            val linkedFolder = allFolders.find { it.id == item.folderId }
                            val linkedFolderPath = item.folderId?.let { folderPaths[it] } ?: linkedFolder?.name

                            NoteKoiFileRow(
                                item = item,
                                currentCollegeId = currentCollegeId,
                                showStatusTag = true,
                                showAudienceTag = true,
                                folderName = if (canUsePersonalFolders) linkedFolderPath else null,
                                selectionMode = teacherBulkMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (teacherBulkMode) {
                                        onToggleUploadSelect(item.id)
                                    } else {
                                        onOpenResource(item.id)
                                    }
                                },
                                onMoreClick = { actionSheetItem = item },
                            )
                        }

                        item(key = "uploads_paginated_footer") {
                            PaginatedFooter(
                                isLoading = isLoadingMore,
                                error = paginationError,
                                hasMore = hasMore,
                                onRetry = onLoadMore,
                                endOfListText = "End of your uploads",
                            )
                        }
                    }
                }
            }

            actionSheetItem?.let { item ->
                val linkedFolder = allFolders.find { it.id == item.folderId }
                val linkedFolderPath = item.folderId?.let { folderPaths[it] } ?: linkedFolder?.name
                val actions = buildList {
                    add(
                        FileRowAction(
                            id = "view_now",
                            label = "View now",
                            icon = Icons.Outlined.Visibility,
                            onClick = { onViewNow(item.id) },
                        ),
                    )
                    add(
                        FileRowAction(
                            id = "open",
                            label = "Open details",
                            icon = Icons.Outlined.Description,
                            onClick = { onOpenResource(item.id) },
                        ),
                    )
                    add(
                        FileRowAction(
                            id = "details",
                            label = "Details & provenance",
                            icon = Icons.Outlined.Info,
                            onClick = { detailsItem = item },
                        ),
                    )
                    if (canUsePersonalFolders) {
                        add(
                            FileRowAction(
                                id = "move_folder",
                                label = "Assign / Move folder",
                                icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                                subtitle = linkedFolderPath ?: "Currently unassigned",
                                onClick = { onOpenMoveFolder(item.id) },
                            ),
                        )
                    }
                    add(
                        FileRowAction(
                            id = "upload_version",
                            label = "Upload new version",
                            icon = Icons.Outlined.UploadFile,
                            subtitle = if (item.state == ResourceState.REJECTED) {
                                "Fix rejection issue and resubmit"
                            } else {
                                "Current: v${item.versionNo ?: 1}"
                            },
                            onClick = { onOpenUploadNewVersion(item.id) },
                        ),
                    )
                    if (isTeacher) {
                        add(
                            FileRowAction(
                                id = "share_sessions",
                                label = "Share to sessions",
                                icon = Icons.Outlined.Share,
                                subtitle = "Pick target batches",
                                onClick = { onOpenShareForResource(item.id) },
                            ),
                        )
                    }
                }

                NoteKoiFileActionsSheet(
                    title = item.title,
                    subtitle = buildFileActionSubtitle(item),
                    fileTypeBadge = fileTypeBadgeFor(item.mimeType, item.resourceType),
                    isProtected = item.isProtected,
                    actions = actions,
                    onDismiss = { actionSheetItem = null },
                )
            }

            detailsItem?.let { item ->
                ResourceInfoBottomSheet(
                    item = item,
                    onOpenResource = {
                        onOpenResource(it)
                        detailsItem = null
                    },
                    onDismiss = { detailsItem = null },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Uploads Filter & Sort Bottom Sheet
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun UploadsFilterSortSheet(
    currentSort: String,
    currentStatus: String,
    currentAudience: String?,
    currentResourceType: String?,
    onApply: (sort: String, status: String, audience: String?, resourceType: String?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var draftSort by remember(currentSort) { mutableStateOf(currentSort) }
    var draftStatus by remember(currentStatus) { mutableStateOf(currentStatus) }
    var draftAudience by remember(currentAudience) { mutableStateOf(currentAudience) }
    var draftResourceType by remember(currentResourceType) { mutableStateOf(currentResourceType) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Sort & Filter Uploads",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Sort by
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sort by",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "newest" to "Newest first",
                            "oldest" to "Oldest first",
                            "title" to "Title (A–Z)",
                        ).forEach { (key, label) ->
                            val selected = draftSort == key
                            FilterChip(
                                selected = selected,
                                onClick = { draftSort = key },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            )
                        }
                    }
                }

                // Status
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Status",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "All" to "All",
                            "APPROVED" to "Approved",
                            "PENDING" to "Pending",
                            "IN_REVIEW" to "In review",
                            "REJECTED" to "Rejected",
                        ).forEach { (key, label) ->
                            val selected = draftStatus == key
                            FilterChip(
                                selected = selected,
                                onClick = { draftStatus = key },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            )
                        }
                    }
                }

                // Audience
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Audience",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val options = listOf<Pair<String?, String>>(null to "All") +
                            AudienceType.entries.map { it.name to it.label }
                        options.forEach { (key, label) ->
                            val selected = draftAudience == key
                            FilterChip(
                                selected = selected,
                                onClick = { draftAudience = key },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            )
                        }
                    }
                }

                // Resource Type
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Resource Type",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val options = listOf<Pair<String?, String>>(null to "All") +
                            ResourceType.entries.map { it.name to it.label }
                        options.forEach { (key, label) ->
                            val selected = draftResourceType == key
                            FilterChip(
                                selected = selected,
                                onClick = { draftResourceType = key },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            )
                        }
                    }
                }
            }

            // Sticky Bottom Reset / Apply Bar
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
                Button(
                    onClick = { onApply(draftSort, draftStatus, draftAudience, draftResourceType) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.6f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Apply", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tab 2: Folders Content (Root List)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoldersTabContent(
    folders: List<FolderItem>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenNewFolder: () -> Unit,
    onOpenEditFolder: (FolderItem) -> Unit,
    onOpenDeleteFolder: (String) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Organize your uploads",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onOpenNewFolder,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New folder", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
            }

            if (folders.isEmpty()) {
                NoteKoiEmptyState(
                    title = "No personal folders",
                    description = "Create folders to group your notes and files by course, exam, or topic.",
                    icon = Icons.Outlined.FolderOpen,
                    actionLabel = "Create folder",
                    onAction = onOpenNewFolder,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 172.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(folders, key = { it.id }) { folder ->
                        FolderRowCard(
                            folder = folder,
                            onOpen = { onOpenFolder(folder.id) },
                            onEdit = { onOpenEditFolder(folder) },
                            onDelete = { onOpenDeleteFolder(folder.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderRowCard(
    folder: FolderItem,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val subfolderCount = maxOf(folder.childCount, folder.children.size)
    val metaText = if (subfolderCount > 0) {
        "$subfolderCount subfolder${if (subfolderCount > 1) "s" else ""} · ${folder.resourceCount} uploads"
    } else {
        "${folder.resourceCount} linked uploads"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = noteKoiCardContainerColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = metaText,
                    style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box {
                IconButton(
                    onClick = { isMenuOpen = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Folder options")
                }
                DropdownMenu(
                    expanded = isMenuOpen,
                    onDismissRequest = { isMenuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            isMenuOpen = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = {
                            isMenuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Folder Detail Screen (Hierarchical Drill-Down with Breadcrumbs)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailContent(
    folder: FolderItem,
    breadcrumb: List<FolderItem>,
    childFolders: List<FolderItem>,
    linkedUploads: List<ResourceListItem>,
    currentCollegeId: String?,
    isLoading: Boolean,
    isRefreshing: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSelectBreadcrumbFolder: (String?) -> Unit,
    onOpenSubfolder: (String) -> Unit,
    onCreateSubfolder: () -> Unit,
    onEditFolder: (FolderItem) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenResource: (String) -> Unit,
    onViewNow: (String) -> Unit = onOpenResource,
    onUnlinkResource: (String) -> Unit,
    onUploadToFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var detailsItem by remember { mutableStateOf<ResourceListItem?>(null) }
    var actionSheetItem by remember { mutableStateOf<ResourceListItem?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onCreateSubfolder,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New subfolder")
                    }
                    Button(
                        onClick = onUploadToFolder,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload")
                    }
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Clickable Breadcrumb Trail: All Folders > CSE > Midterm
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clickable { onSelectBreadcrumbFolder(null) },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "All Folders",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    breadcrumb.forEachIndexed { index, crumb ->
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val isCurrent = index == breadcrumb.lastIndex
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .clickable(enabled = !isCurrent) { onSelectBreadcrumbFolder(crumb.id) },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = crumb.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                when {
                    isLoading && childFolders.isEmpty() && linkedUploads.isEmpty() -> {
                        NoteKoiLoadingState("Loading folder contents...")
                    }
                    errorMessage != null && childFolders.isEmpty() && linkedUploads.isEmpty() -> {
                        NoteKoiErrorState(message = errorMessage, onRetry = onRefresh)
                    }
                    childFolders.isEmpty() && linkedUploads.isEmpty() -> {
                        NoteKoiEmptyState(
                            title = "Folder is empty",
                            description = "Create a subfolder or assign uploads to keep this folder organized.",
                            icon = Icons.Outlined.FolderOpen,
                            actionLabel = "New subfolder",
                            onAction = onCreateSubfolder,
                        )
                    }
                    else -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                            contentPadding = PaddingValues(bottom = 172.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (childFolders.isNotEmpty()) {
                                item(key = "subfolders_header") {
                                    Text(
                                        text = "Subfolders (${childFolders.size})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                                items(childFolders, key = { "sub_${it.id}" }) { sub ->
                                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                        FolderRowCard(
                                            folder = sub,
                                            onOpen = { onOpenSubfolder(sub.id) },
                                            onEdit = { onEditFolder(sub) },
                                            onDelete = { onDeleteFolder(sub.id) },
                                        )
                                    }
                                }
                            }

                            if (linkedUploads.isNotEmpty()) {
                                item(key = "linked_uploads_header") {
                                    Column {
                                        Text(
                                            text = "Files (${linkedUploads.size})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = if (childFolders.isNotEmpty()) 12.dp else 4.dp,
                                                bottom = 6.dp,
                                            ),
                                        )
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                        )
                                    }
                                }
                                items(linkedUploads, key = { "file_${it.id}" }) { item ->
                                    NoteKoiFileRow(
                                        item = item,
                                        currentCollegeId = currentCollegeId,
                                        showStatusTag = true,
                                        showAudienceTag = true,
                                        onClick = { onOpenResource(item.id) },
                                        onMoreClick = { actionSheetItem = item },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            actionSheetItem?.let { item ->
                NoteKoiFileActionsSheet(
                    title = item.title,
                    subtitle = buildFileActionSubtitle(item),
                    fileTypeBadge = fileTypeBadgeFor(item.mimeType, item.resourceType),
                    isProtected = item.isProtected,
                    actions = listOf(
                        FileRowAction(
                            id = "view_now",
                            label = "View now",
                            icon = Icons.Outlined.Visibility,
                            onClick = { onViewNow(item.id) },
                        ),
                        FileRowAction(
                            id = "open",
                            label = "Open details",
                            icon = Icons.Outlined.Description,
                            onClick = { onOpenResource(item.id) },
                        ),
                        FileRowAction(
                            id = "details",
                            label = "Details & provenance",
                            icon = Icons.Outlined.Info,
                            onClick = { detailsItem = item },
                        ),
                        FileRowAction(
                            id = "remove_from_folder",
                            label = "Remove from folder",
                            icon = Icons.Outlined.FolderOff,
                            subtitle = "Unlinks from '${folder.name}' without deleting upload",
                            isDestructive = true,
                            onClick = { onUnlinkResource(item.id) },
                        ),
                    ),
                    onDismiss = { actionSheetItem = null },
                )
            }

            detailsItem?.let { item ->
                ResourceInfoBottomSheet(
                    item = item,
                    onOpenResource = {
                        onOpenResource(it)
                        detailsItem = null
                    },
                    onDismiss = { detailsItem = null },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tab 3: Saved Offline Content (Zero Network Resilience)
// ---------------------------------------------------------------------------

@Composable
fun SavedOfflineScreen(
    onOpenOfflineFile: (DownloadedFileEntity) -> Unit,
    onUpdateOfflineCopy: (String) -> Unit = {},
    viewModel: MySpaceViewModel = hiltViewModel(),
) {
    val files by viewModel.savedOffline.collectAsStateWithLifecycle()
    SavedOfflineTabContent(
        files = files,
        onOpenOfflineFile = onOpenOfflineFile,
        onUpdateOfflineCopy = onUpdateOfflineCopy,
        onRemoveOffline = viewModel::removeOffline,
        onBrowseLibraryClick = {},
    )
}

@Composable
private fun SavedOfflineTabContent(
    files: List<DownloadedFileEntity>,
    onOpenOfflineFile: (DownloadedFileEntity) -> Unit,
    onUpdateOfflineCopy: (String) -> Unit,
    onRemoveOffline: (String) -> Unit,
    onBrowseLibraryClick: () -> Unit,
) {
    var removingFile by remember { mutableStateOf<DownloadedFileEntity?>(null) }
    var actionSheetFile by remember { mutableStateOf<DownloadedFileEntity?>(null) }

    if (removingFile != null) {
        val target = removingFile!!
        AlertDialog(
            onDismissRequest = { removingFile = null },
            title = { Text("Remove Offline Copy", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Are you sure you want to remove '${target.title}' from this device? You can download it again anytime online.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveOffline(target.resourceId)
                        removingFile = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { removingFile = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Shield Info Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Protected files stay encrypted inside NoteKoi and remain readable offline until explicit sign out.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    lineHeight = 18.sp,
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        if (files.isEmpty()) {
            NoteKoiEmptyState(
                title = "No files saved offline",
                description = "Save any approved study material to read without internet — including encrypted Protected notes.",
                icon = Icons.Outlined.DownloadDone,
                actionLabel = "Browse Library",
                onAction = onBrowseLibraryClick,
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(top = 0.dp, bottom = 172.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(files, key = { it.resourceId }) { file ->
                    val fileBadge = fileTypeBadgeFor(file.mimeType)
                    val isOutdated = file.latestKnownVersionNo > file.versionNo

                    NoteKoiFileRow(
                        title = file.title,
                        courseName = file.courseName,
                        fileTypeBadge = fileBadge,
                        versionLabel = "v${file.versionNo}",
                        sizeLabel = formatFileSize(file.sizeBytes),
                        isProtected = file.isProtected,
                        extraBadgeLabel = if (isOutdated) "Update v${file.latestKnownVersionNo}" else null,
                        extraBadgeTone = FileRowTagTone.WARNING,
                        onClick = { onOpenOfflineFile(file) },
                        onMoreClick = { actionSheetFile = file },
                    )
                }
            }
        }

        actionSheetFile?.let { file ->
            val fileBadge = fileTypeBadgeFor(file.mimeType)
            val isOutdated = file.latestKnownVersionNo > file.versionNo
            val subtitle = listOfNotNull(
                file.courseName.takeIf { it.isNotBlank() },
                "v${file.versionNo}",
                formatFileSize(file.sizeBytes).takeIf { it.isNotBlank() },
            ).joinToString(" · ")

            val actions = buildList {
                add(
                    FileRowAction(
                        id = "open_offline",
                        label = "Open offline",
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        onClick = { onOpenOfflineFile(file) },
                    ),
                )
                if (isOutdated) {
                    add(
                        FileRowAction(
                            id = "update_offline",
                            label = "Update offline copy",
                            icon = Icons.Outlined.Sync,
                            subtitle = "New version v${file.latestKnownVersionNo} available online",
                            onClick = { onUpdateOfflineCopy(file.resourceId) },
                        ),
                    )
                }
                add(
                    FileRowAction(
                        id = "remove_offline",
                        label = "Remove offline copy",
                        icon = Icons.Outlined.DeleteOutline,
                        isDestructive = true,
                        onClick = { removingFile = file },
                    ),
                )
            }

            NoteKoiFileActionsSheet(
                title = file.title,
                subtitle = subtitle,
                fileTypeBadge = fileBadge,
                isProtected = file.isProtected,
                actions = actions,
                onDismiss = { actionSheetFile = null },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Bottom Sheets: Searchable Folder Picker & Teacher Bulk Share
// ---------------------------------------------------------------------------

@Composable
private fun FolderPickerBottomSheet(
    folders: List<FolderItem>,
    folderPaths: Map<String, String>,
    selectedFolderId: String?,
    onSelectFolder: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember(folders, folderPaths) {
        val unassigned = PickerOption(
            id = UNASSIGNED_FOLDER_ID,
            title = "None (Unassigned)",
            subtitle = "Keep upload outside personal folders",
        )
        val folderItems = folders.map { folder ->
            val path = folderPaths[folder.id]
            PickerOption(
                id = folder.id,
                title = folder.name,
                subtitle = if (!path.isNullOrBlank() && path != folder.name) path else "Top-level folder",
                badge = "${folder.resourceCount} items",
            )
        }
        listOf(unassigned) + folderItems
    }

    SearchableSingleSelectSheet(
        title = "Move to folder",
        groups = listOf(PickerGroup(title = "", items = options)),
        selectedId = selectedFolderId ?: UNASSIGNED_FOLDER_ID,
        totalCount = folders.size,
        onSelect = { option ->
            onSelectFolder(if (option.id == UNASSIGNED_FOLDER_ID) null else option.id)
        },
        onDismiss = onDismiss,
    )
}

@Composable
private fun BulkShareBottomSheet(
    availableSessions: List<EntityRef>,
    selectedCount: Int,
    onShare: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedSessionIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val groupedSessions = remember(availableSessions) {
        val groups = availableSessions.groupBy { it.code ?: "Sessions" }
        groups.map { (deptName, items) ->
            PickerGroup(deptName, items.map { PickerOption(it.id, it.name) })
        }
    }

    SearchableMultiSelectSheet(
        title = "Share $selectedCount uploads to batches",
        groups = groupedSessions,
        selectedIds = selectedSessionIds,
        onSelectionChanged = { selectedSessionIds = it },
        onApply = { onShare(it.toList()) },
        onDismiss = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeacherPromotionRequestsSheet(
    requests: List<PromotionRequestItem>,
    onApprove: (String) -> Unit,
    onDismissRequest: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var dismissingRequestId by remember { mutableStateOf<String?>(null) }
    var dismissReason by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Platform Share Requests",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "${requests.size}",
                            style = NoteKoiMonoStyle.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            if (requests.isEmpty()) {
                NoteKoiEmptyState(
                    title = "No pending requests",
                    description = "When Class Representatives request platform-wide publishing for your lecture materials, they will appear here.",
                    icon = Icons.Outlined.Upgrade,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(requests, key = { it.id }) { req ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = noteKoiCardContainerColor(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = req.resource?.title ?: "Lecture Resource",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                    ) {
                                        Text(
                                            text = "Requested by ${req.requestedBy?.name ?: "CR"} · ${req.session?.name ?: "Batch"}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }

                                if (!req.note.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "Note: \"${req.note}\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onApprove(req.id) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Approve & Promote", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            dismissingRequestId = req.id
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Dismiss", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    dismissingRequestId?.let { reqId ->
        AlertDialog(
            onDismissRequest = { dismissingRequestId = null },
            title = { Text("Dismiss Promotion Request", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Provide an optional reason for dismissing this request:", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = dismissReason,
                        onValueChange = { dismissReason = it },
                        placeholder = { Text("Reason (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissRequest(reqId, dismissReason.takeIf { it.isNotBlank() })
                        dismissingRequestId = null
                        dismissReason = ""
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Confirm Dismiss")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { dismissingRequestId = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Previews (Warm Paper Light & Pine Charcoal Dark)
// ---------------------------------------------------------------------------

private val previewUploads = listOf(
    ResourceListItem(
        id = "r1",
        title = "Operating Systems Virtual Memory & Demand Paging",
        resourceType = "NOTES",
        audience = AudienceType.COLLEGE,
        isProtected = false,
        folderId = "f1",
        state = ResourceState.APPROVED,
        uploaderType = UploaderType.STUDENT,
        collegeId = "col1",
        createdAt = "2026-11-20T00:00:00Z",
        updatedAt = "2026-11-20T00:00:00Z",
        uploader = EntityRef("u1", "Arafat Rahman"),
        college = EntityRef("col1", "Rajshahi College"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c1", "CSE-301 Operating Systems"),
        versionNo = 1,
        mimeType = "application/pdf",
        sizeBytes = 4_200_000L,
    ),
    ResourceListItem(
        id = "r2",
        title = "DBMS Normalization 1NF to BCNF Handwritten Notes",
        resourceType = "NOTES",
        audience = AudienceType.COLLEGE,
        isProtected = true,
        folderId = null,
        state = ResourceState.REJECTED,
        rejectionReason = "Pages 4 and 5 are cut off and unreadable. Please rescan clearly.",
        uploaderType = UploaderType.STUDENT,
        collegeId = "col1",
        createdAt = "2026-11-21T00:00:00Z",
        updatedAt = "2026-11-21T00:00:00Z",
        uploader = EntityRef("u1", "Arafat Rahman"),
        college = EntityRef("col1", "Rajshahi College"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c2", "CSE-302 Database Management Systems"),
        versionNo = 1,
        mimeType = "application/pdf",
        sizeBytes = 8_100_000L,
    ),
    ResourceListItem(
        id = "r3",
        title = "Data Structures: Balanced AVL & Red-Black Trees",
        resourceType = "SLIDES",
        audience = AudienceType.PLATFORM,
        isProtected = false,
        folderId = "f1",
        state = ResourceState.APPROVED,
        uploaderType = UploaderType.STUDENT,
        collegeId = "col1",
        createdAt = "2026-11-22T00:00:00Z",
        updatedAt = "2026-11-22T00:00:00Z",
        uploader = EntityRef("u1", "Arafat Rahman"),
        college = EntityRef("col1", "Rajshahi College"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c3", "Data Structures"),
        versionNo = 2,
        mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        sizeBytes = 2_400_000L,
    ),
    ResourceListItem(
        id = "r4",
        title = "Computer Networks TCP Congestion Control Assignment",
        resourceType = "ASSIGNMENT",
        audience = AudienceType.PRIVATE,
        isProtected = false,
        folderId = "f2",
        state = ResourceState.PENDING,
        uploaderType = UploaderType.STUDENT,
        collegeId = "col1",
        createdAt = "2026-11-23T00:00:00Z",
        updatedAt = "2026-11-23T00:00:00Z",
        uploader = EntityRef("u1", "Arafat Rahman"),
        college = EntityRef("col1", "Rajshahi College"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c4", "Computer Networks"),
        versionNo = 1,
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        sizeBytes = 940_000L,
    ),
    ResourceListItem(
        id = "r5",
        title = "Compiler Design Lexical Analysis & Finite Automata",
        resourceType = "NOTES",
        audience = AudienceType.PERMITTED,
        isProtected = true,
        folderId = null,
        state = ResourceState.IN_REVIEW,
        uploaderType = UploaderType.STUDENT,
        collegeId = "col1",
        createdAt = "2026-11-24T00:00:00Z",
        updatedAt = "2026-11-24T00:00:00Z",
        uploader = EntityRef("u1", "Arafat Rahman"),
        college = EntityRef("col1", "Rajshahi College"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c5", "Compiler Design"),
        versionNo = 1,
        mimeType = "application/pdf",
        sizeBytes = 3_100_000L,
    ),
    ResourceListItem(
        id = "r6",
        title = "Algorithms Graph Shortest Paths Question Bank 2021–2025",
        resourceType = "QUESTION_BANK",
        audience = AudienceType.COLLEGE,
        isProtected = false,
        folderId = "f1",
        state = ResourceState.APPROVED,
        uploaderType = UploaderType.STUDENT,
        collegeId = "col1",
        createdAt = "2026-11-25T00:00:00Z",
        updatedAt = "2026-11-25T00:00:00Z",
        uploader = EntityRef("u1", "Arafat Rahman"),
        college = EntityRef("col1", "Rajshahi College"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c6", "Algorithms"),
        versionNo = 3,
        mimeType = "application/pdf",
        sizeBytes = 5_700_000L,
    ),
    ResourceListItem(
        id = "r7",
        title = "Microprocessor 8086 Pin Diagram & Timing Reference",
        resourceType = "NOTES",
        audience = AudienceType.COLLEGE,
        isProtected = false,
        folderId = null,
        state = ResourceState.APPROVED,
        uploaderType = UploaderType.STUDENT,
        collegeId = "col1",
        createdAt = "2026-11-26T00:00:00Z",
        updatedAt = "2026-11-26T00:00:00Z",
        uploader = EntityRef("u1", "Arafat Rahman"),
        college = EntityRef("col1", "Rajshahi College"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c7", "Microprocessors"),
        versionNo = 1,
        mimeType = "image/png",
        sizeBytes = 680_000L,
    ),
    ResourceListItem(
        id = "r8",
        title = "Software Engineering UML Sequence Diagram Guide",
        resourceType = "BOOK",
        audience = AudienceType.PLATFORM,
        isProtected = false,
        folderId = "f2",
        state = ResourceState.APPROVED,
        uploaderType = UploaderType.STUDENT,
        collegeId = "col1",
        createdAt = "2026-11-27T00:00:00Z",
        updatedAt = "2026-11-27T00:00:00Z",
        uploader = EntityRef("u1", "Arafat Rahman"),
        college = EntityRef("col1", "Rajshahi College"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c8", "Software Engineering"),
        versionNo = 1,
        mimeType = "application/pdf",
        sizeBytes = 1_850_000L,
    ),
)

private val previewFolders = listOf(
    FolderItem(id = "f1", name = "Midterm Notes", resourceCount = 4, childCount = 1, createdAt = "2026-11-20T00:00:00Z", updatedAt = "2026-11-20T00:00:00Z"),
    FolderItem(id = "f2", name = "Lab Reports", resourceCount = 2, childCount = 0, createdAt = "2026-11-20T00:00:00Z", updatedAt = "2026-11-20T00:00:00Z"),
)

private val previewOffline = listOf(
    DownloadedFileEntity(
        resourceId = "r1",
        title = "Operating Systems Virtual Memory & Demand Paging",
        courseName = "CSE-301 Operating Systems",
        versionNo = 1,
        isProtected = false,
        mimeType = "application/pdf",
        sizeBytes = 4_200_000L,
        encryptedPath = null,
        mediaStoreUri = "content://downloads/r1.pdf",
        savedAtEpochMs = 1732900000000L,
        latestKnownVersionNo = 1,
    ),
    DownloadedFileEntity(
        resourceId = "r2",
        title = "Computer Networks Routing Algorithms Summary",
        courseName = "CSE-303 Computer Networks",
        versionNo = 1,
        isProtected = true,
        mimeType = "application/pdf",
        sizeBytes = 6_500_000L,
        encryptedPath = "r2.enc",
        mediaStoreUri = null,
        savedAtEpochMs = 1732900000000L,
        latestKnownVersionNo = 2, // Outdated: v2 available
    ),
)

@Preview(
    name = "My Space - Uploads Drive List Light (Warm Paper)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun MySpaceUploadsDriveListLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        MySpaceContent(
            state = MySpaceUiState(
                uploads = previewUploads,
                folders = previewFolders,
                currentCollegeId = "col1",
                sortOption = "title",
                selectedStatusFilter = "All",
            ),
            savedOffline = previewOffline,
            selectedTab = MySpaceTab.UPLOADS,
            onTabSelect = {},
            onToggleTeacherBulkMode = {},
            onToggleUploadSelect = {},
            onOpenBulkShare = {},
            onOpenResource = {},
            onOpenUploadNewVersion = {},
            onOpenMoveFolder = {},
            onOpenFolder = {},
            onOpenNewFolder = {},
            onOpenEditFolder = {},
            onOpenDeleteFolder = {},
            onOpenOfflineFile = {},
            onRemoveOffline = {},
            onUploadClick = {},
            onBrowseLibraryClick = {},
        )
    }
}

@Preview(name = "My Space - Teacher Bulk Share Light (Warm Paper)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MySpaceUploadsTeacherBulkSharePreview() {
    NoteKoiTheme(darkTheme = false) {
        MySpaceContent(
            state = MySpaceUiState(
                uploads = previewUploads.take(4),
                folders = previewFolders,
                isTeacher = true,
                teacherBulkMode = true,
                selectedUploadIds = setOf("r1", "r2"),
            ),
            savedOffline = previewOffline,
            selectedTab = MySpaceTab.UPLOADS,
            onTabSelect = {},
            onToggleTeacherBulkMode = {},
            onToggleUploadSelect = {},
            onOpenBulkShare = {},
            onOpenResource = {},
            onOpenUploadNewVersion = {},
            onOpenMoveFolder = {},
            onOpenFolder = {},
            onOpenNewFolder = {},
            onOpenEditFolder = {},
            onOpenDeleteFolder = {},
            onOpenOfflineFile = {},
            onRemoveOffline = {},
            onUploadClick = {},
            onBrowseLibraryClick = {},
        )
    }
}

@Preview(name = "My Space - Folders Light (Warm Paper)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MySpaceFoldersLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        MySpaceContent(
            state = MySpaceUiState(uploads = previewUploads, folders = previewFolders, isTeacher = true),
            savedOffline = previewOffline,
            selectedTab = MySpaceTab.FOLDERS,
            onTabSelect = {},
            onToggleTeacherBulkMode = {},
            onToggleUploadSelect = {},
            onOpenBulkShare = {},
            onOpenResource = {},
            onOpenUploadNewVersion = {},
            onOpenMoveFolder = {},
            onOpenFolder = {},
            onOpenNewFolder = {},
            onOpenEditFolder = {},
            onOpenDeleteFolder = {},
            onOpenOfflineFile = {},
            onRemoveOffline = {},
            onUploadClick = {},
            onBrowseLibraryClick = {},
        )
    }
}

@Preview(name = "My Space - Saved Offline Dark (Pine Charcoal)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MySpaceSavedOfflineDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        MySpaceContent(
            state = MySpaceUiState(uploads = previewUploads, folders = previewFolders),
            savedOffline = previewOffline,
            selectedTab = MySpaceTab.SAVED_OFFLINE,
            onTabSelect = {},
            onToggleTeacherBulkMode = {},
            onToggleUploadSelect = {},
            onOpenBulkShare = {},
            onOpenResource = {},
            onOpenUploadNewVersion = {},
            onOpenMoveFolder = {},
            onOpenFolder = {},
            onOpenNewFolder = {},
            onOpenEditFolder = {},
            onOpenDeleteFolder = {},
            onOpenOfflineFile = {},
            onRemoveOffline = {},
            onUploadClick = {},
            onBrowseLibraryClick = {},
        )
    }
}
