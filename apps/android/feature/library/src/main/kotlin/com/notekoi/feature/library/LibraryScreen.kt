package com.notekoi.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notekoi.core.auth.SessionState
import com.notekoi.core.model.AccountStatus
import com.notekoi.core.model.AudienceType
import com.notekoi.core.model.CategoryItem
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.MeResponse
import com.notekoi.core.model.ProfileVerificationStatus
import com.notekoi.core.model.ResourceListItem
import com.notekoi.core.model.ResourceState
import com.notekoi.core.model.ResourceType
import com.notekoi.core.model.SemesterCourseItem
import com.notekoi.core.model.SemesterDetailResponse
import com.notekoi.core.model.UploaderType
import com.notekoi.core.model.UserProfileView
import com.notekoi.core.model.UserType
import com.notekoi.core.ui.components.FileRowAction
import com.notekoi.core.ui.components.NoteKoiCourseCard
import com.notekoi.core.ui.components.NoteKoiEmptyState
import com.notekoi.core.ui.components.NoteKoiErrorState
import com.notekoi.core.ui.components.NoteKoiFileActionsSheet
import com.notekoi.core.ui.components.NoteKoiFileRow
import com.notekoi.core.ui.components.NoteKoiLoadingState
import com.notekoi.core.ui.components.NoteKoiModalBottomSheet
import com.notekoi.core.ui.components.NoteKoiSelectorField
import com.notekoi.core.ui.components.NoteKoiSubScreenTopBar
import com.notekoi.core.ui.components.NoteKoiTopAppBar
import com.notekoi.core.ui.components.PaginatedFooter
import com.notekoi.core.ui.components.PickerGroup
import com.notekoi.core.ui.components.PickerOption
import com.notekoi.core.ui.components.ResourceInfoBottomSheet
import com.notekoi.core.ui.components.SearchableSingleSelectSheet
import com.notekoi.core.ui.components.buildFileActionSubtitle
import com.notekoi.core.ui.components.fileTypeBadgeFor
import com.notekoi.core.ui.theme.NoteKoiTheme

@Composable
fun LibraryScreen(
    onOpenResource: (String) -> Unit,
    onViewNow: (String) -> Unit = onOpenResource,
    onProfileClick: () -> Unit = {},
    showTopBar: Boolean = false,
    onCourseDetailVisibilityChanged: (Boolean) -> Unit = {},
    pendingOpenCourse: SemesterCourseItem? = null,
    onPendingCourseConsumed: () -> Unit = {},
    onBackFromCourse: (() -> Unit)? = null,
    onShowSnackbar: ((String) -> Unit)? = null,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val user = (session as? SessionState.Authenticated)?.user
    val currentCollegeId = user?.profile?.college?.id
    val isGuest = state.roleMode == LibraryRoleMode.GUEST
    val isCourseDetailOpen = state.selectedCourse != null

    LaunchedEffect(pendingOpenCourse) {
        if (pendingOpenCourse != null) {
            viewModel.selectCourse(pendingOpenCourse)
            onPendingCourseConsumed()
        }
    }

    LaunchedEffect(isCourseDetailOpen) {
        onCourseDetailVisibilityChanged(isCourseDetailOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onCourseDetailVisibilityChanged(false) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.actionMessage) {
        state.actionMessage?.let {
            if (onShowSnackbar != null) {
                onShowSnackbar(it)
            } else {
                snackbarHostState.showSnackbar(it)
            }
            viewModel.clearActionMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (showTopBar) {
                NoteKoiTopAppBar(
                    title = "Library",
                    isGuest = isGuest,
                    userInitials = user?.name?.take(2)?.uppercase() ?: "NK",
                    onProfileOrSignInClick = onProfileClick,
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (state.selectedCourse != null) {
                val handleCourseBack: () -> Unit = {
                    viewModel.backToCourses()
                    onBackFromCourse?.invoke()
                }
                BackHandler { handleCourseBack() }
                CourseDetailContent(
                    course = state.selectedCourse!!,
                    selectedCategory = state.selectedCategory,
                    resources = state.items,
                    currentCollegeId = currentCollegeId,
                    isLoading = state.isLoading,
                    isRefreshing = state.isRefreshing,
                    isLoadingMore = state.isLoadingMore,
                    hasMore = state.hasMore,
                    paginationError = state.paginationError,
                    errorMessage = state.errorMessage,
                    isCr = state.isCr,
                    isGuest = isGuest,
                    onBack = handleCourseBack,
                    onSelectCategory = viewModel::selectCategory,
                    onOpenManageCategories = { viewModel.setManageCategoriesVisible(true) },
                    onOpenResource = onOpenResource,
                    onViewNow = onViewNow,
                    onRefresh = viewModel::refreshActiveMode,
                    onLoadMore = viewModel::loadNextPage,
                    onRetry = viewModel::loadActiveMode,
                )
            } else {
                LibraryContent(
                    state = state,
                    user = user,
                    onKeywordChange = viewModel::onKeywordChange,
                    onSelectStudentScope = viewModel::setStudentScope,
                    onSelectSemester = viewModel::selectSemester,
                    onSelectTeacherTab = viewModel::setTeacherSubTab,
                    onSelectCourse = viewModel::selectCourse,
                    onSelectResourceType = viewModel::setFilterType,
                    onSelectSession = viewModel::selectFilterSession,
                    onSelectCollege = viewModel::selectFilterCollege,
                    onOpenFilterSheet = { viewModel.setFilterSheetVisible(true) },
                    onOpenTeacherCourseLinker = { viewModel.setTeacherCourseLinkerVisible(true) },
                    onProfileClick = onProfileClick,
                    onOpenResource = onOpenResource,
                    onViewNow = onViewNow,
                    onRefresh = viewModel::refreshActiveMode,
                    onLoadMore = viewModel::loadNextPage,
                    onRetry = viewModel::loadActiveMode,
                )
            }

            // Bottom Sheets
            if (state.isFilterSheetVisible) {
                FilterBottomSheet(
                    state = state,
                    onSelectCollege = viewModel::selectFilterCollege,
                    onSelectDepartment = viewModel::selectFilterDepartment,
                    onSelectSession = viewModel::selectFilterSession,
                    onSelectCourse = viewModel::selectFilterCourse,
                    onSelectType = viewModel::setFilterType,
                    onSelectSort = viewModel::setFilterSort,
                    onReset = viewModel::resetFilters,
                    onApply = viewModel::applyFilters,
                    onDismiss = { viewModel.setFilterSheetVisible(false) },
                )
            }

            if (state.isManageCategoriesVisible && state.selectedCourse != null) {
                ManageCategoriesBottomSheet(
                    course = state.selectedCourse!!,
                    isActionLoading = state.isActionLoading,
                    onCreateCategory = viewModel::createCategory,
                    onRenameCategory = viewModel::renameCategory,
                    onDeleteCategory = viewModel::deleteCategory,
                    onDismiss = { viewModel.setManageCategoriesVisible(false) },
                )
            }

            if (state.isTeacherCourseLinkerVisible) {
                TeacherCourseLinkerBottomSheet(
                    catalogCourses = state.catalogCoursesForTeacher,
                    linkedCourses = state.teacherCourses,
                    isActionLoading = state.isActionLoading,
                    onToggleLink = viewModel::toggleTeacherCourseLink,
                    onDismiss = { viewModel.setTeacherCourseLinkerVisible(false) },
                )
            }
            }
        }
        if (onShowSnackbar == null) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryContent(
    state: LibraryUiState,
    user: MeResponse?,
    onKeywordChange: (String) -> Unit,
    onSelectSemester: (Int) -> Unit,
    onSelectTeacherTab: (TeacherLibrarySubTab) -> Unit,
    onSelectCourse: (SemesterCourseItem) -> Unit,
    onSelectResourceType: (ResourceType?) -> Unit = {},
    onSelectStudentScope: (LibraryScope) -> Unit = {},
    onSelectSession: (EntityRef?) -> Unit = {},
    onSelectCollege: (EntityRef?) -> Unit = {},
    onOpenFilterSheet: () -> Unit,
    onOpenTeacherCourseLinker: () -> Unit,
    onProfileClick: () -> Unit,
    onOpenResource: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onViewNow: (String) -> Unit = onOpenResource,
    onRefresh: () -> Unit = onRetry,
    onLoadMore: () -> Unit = {},
    showTopBar: Boolean = false,
) {
    val isGuest = state.roleMode == LibraryRoleMode.GUEST
    val isStudent = state.roleMode == LibraryRoleMode.STUDENT
    val isTeacher = state.roleMode == LibraryRoleMode.TEACHER
    val isAdmin = state.roleMode == LibraryRoleMode.ADMIN
    val currentCollegeId = user?.profile?.college?.id
    var quickPicker by remember { mutableStateOf<String?>(null) } // "session" | "college"

    val activeFilterCount = listOfNotNull(
        state.selectedCollege,
        state.selectedDepartment,
        state.selectedSessionFilter,
        state.selectedCourseFilter,
        state.selectedType,
    ).size + if (state.sort != "newest") 1 else 0

    Column(modifier = modifier.fillMaxSize()) {
        if (showTopBar) {
            NoteKoiTopAppBar(
                title = "Library",
                isGuest = isGuest,
                userInitials = user?.name?.take(2)?.uppercase() ?: "NK",
                onProfileOrSignInClick = onProfileClick,
            )
        }

        // Teacher Sub Tabs (M3 SecondaryTabRow: My courses | Platform)
        if (isTeacher) {
            SecondaryTabRow(
                selectedTabIndex = if (state.teacherSubTab == TeacherLibrarySubTab.MY_COURSES) 0 else 1,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Tab(
                    selected = state.teacherSubTab == TeacherLibrarySubTab.MY_COURSES,
                    onClick = { onSelectTeacherTab(TeacherLibrarySubTab.MY_COURSES) },
                    text = {
                        Text(
                            "My courses",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (state.teacherSubTab == TeacherLibrarySubTab.MY_COURSES) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    },
                    modifier = Modifier.height(40.dp),
                )
                Tab(
                    selected = state.teacherSubTab == TeacherLibrarySubTab.PLATFORM,
                    onClick = { onSelectTeacherTab(TeacherLibrarySubTab.PLATFORM) },
                    text = {
                        Text(
                            "Platform",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (state.teacherSubTab == TeacherLibrarySubTab.PLATFORM) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    },
                    modifier = Modifier.height(40.dp),
                )
            }
        }

        // Student / CR Flush Underline Scope Bar (My Session | My College | Platform)
        if (isStudent) {
            SecondaryTabRow(
                selectedTabIndex = LibraryScope.entries.indexOf(state.studentScope).coerceAtLeast(0),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                LibraryScope.entries.forEach { scope ->
                    val selected = state.studentScope == scope
                    Tab(
                        selected = selected,
                        onClick = { onSelectStudentScope(scope) },
                        text = {
                            Text(
                                text = scope.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.height(40.dp),
                    )
                }
            }
        }

        val headerControls: @Composable () -> Unit = {
            LibraryHeaderControls(
                state = state,
                isGuest = isGuest,
                isStudent = isStudent,
                isTeacher = isTeacher,
                isAdmin = isAdmin,
                activeFilterCount = activeFilterCount,
                onKeywordChange = onKeywordChange,
                onOpenFilterSheet = onOpenFilterSheet,
                onOpenSessionPicker = { quickPicker = "session" },
                onClearSessionFilter = { onSelectSession(null) },
                onOpenCollegePicker = { quickPicker = "college" },
                onClearCollegeFilter = { onSelectCollege(null) },
                onSelectResourceType = onSelectResourceType,
                onSelectSemester = onSelectSemester,
                onOpenTeacherCourseLinker = onOpenTeacherCourseLinker,
            )
        }

        // Main Feed / List content wrapped in PullToRefreshBox
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isLoading -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        headerControls()
                        NoteKoiLoadingState("Loading library...")
                    }
                }
                state.errorMessage != null && state.items.isEmpty() && state.selectedSemesterDetail == null && state.teacherCourses.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        headerControls()
                        NoteKoiErrorState(message = state.errorMessage, onRetry = onRetry)
                    }
                }
                // Student course list view (My Session + a semester is selected + search is empty)
                isStudent &&
                    state.studentScope == LibraryScope.MY_SESSION &&
                    state.selectedSemesterNumber != 0 &&
                    state.keyword.isEmpty() -> {
                    val courses = state.selectedSemesterDetail?.courses.orEmpty()
                    if (courses.isEmpty() && !state.isLoading) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            headerControls()
                            NoteKoiEmptyState(
                                title = "No catalog courses",
                                description = "No courses configured for Semester ${state.selectedSemesterNumber}.",
                                icon = Icons.Outlined.School,
                                actionLabel = "Refresh",
                                onAction = onRetry,
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 172.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            item(key = "library_header_controls") {
                                headerControls()
                            }
                            items(courses, key = { it.id }) { course ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    NoteKoiCourseCard(
                                        codeLabel = course.department ?: "COURSE",
                                        title = course.displayName(),
                                        subtitle = course.teacherNames.joinToString(", ").ifEmpty {
                                            course.categories.joinToString(" · ") { it.name }
                                        },
                                        fileCount = course.fileCount,
                                        onClick = { onSelectCourse(course) },
                                    )
                                }
                            }
                        }
                    }
                }
                // Teacher My Courses view
                isTeacher && state.teacherSubTab == TeacherLibrarySubTab.MY_COURSES -> {
                    if (state.teacherCourses.isEmpty() && !state.isLoading) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            headerControls()
                            NoteKoiEmptyState(
                                title = "No courses linked",
                                description = "Link catalog courses you teach so your slides stay organized.",
                                icon = Icons.Outlined.School,
                                actionLabel = "Link courses",
                                onAction = onOpenTeacherCourseLinker,
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 172.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            item(key = "library_header_controls") {
                                headerControls()
                            }
                            items(state.teacherCourses, key = { it.id }) { course ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    NoteKoiCourseCard(
                                        codeLabel = course.department ?: "COURSE",
                                        title = course.displayName(),
                                        subtitle = course.teacherNames.joinToString(", ").ifEmpty {
                                            course.categories.joinToString(" · ") { it.name }
                                        },
                                        fileCount = course.fileCount,
                                        onClick = { onSelectCourse(course) },
                                    )
                                }
                            }
                        }
                    }
                }
                // Global / Search / Platform / All Files paginated resource list
                state.items.isEmpty() && !state.isLoading -> {
                    val emptyCopy = libraryEmptyStateCopy(
                        isGuest = state.roleMode == LibraryRoleMode.GUEST,
                        hasQueryOrFilters = state.keyword.isNotBlank() ||
                            state.selectedType != null ||
                            state.selectedCollege != null ||
                            state.selectedDepartment != null ||
                            state.selectedSessionFilter != null ||
                            state.selectedCourseFilter != null,
                    )
                    Column(modifier = Modifier.fillMaxSize()) {
                        headerControls()
                        NoteKoiEmptyState(
                            title = emptyCopy.first,
                            description = emptyCopy.second,
                            icon = Icons.Outlined.Description,
                            actionLabel = "Refresh",
                            onAction = onRetry,
                        )
                    }
                }
                else -> {
                    var detailsItem by remember { mutableStateOf<ResourceListItem?>(null) }
                    var actionSheetItem by remember { mutableStateOf<ResourceListItem?>(null) }
                    val listState = rememberLazyListState()
                    val shouldLoadMore by remember {
                        derivedStateOf {
                            val info = listState.layoutInfo
                            val total = info.totalItemsCount
                            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                            total > 0 && lastVisible >= total - 3
                        }
                    }

                    LaunchedEffect(shouldLoadMore, state.hasMore, state.isLoadingMore, state.isLoading, state.paginationError) {
                        if (shouldLoadMore && state.hasMore && !state.isLoadingMore && !state.isLoading && state.paginationError == null) {
                            onLoadMore()
                        }
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 0.dp, bottom = 172.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "library_header_controls") {
                            headerControls()
                        }
                        items(state.items, key = { it.id }) { item ->
                            LibraryResourceItemCard(
                                item = item,
                                currentCollegeId = currentCollegeId,
                                onClick = { onOpenResource(item.id) },
                                onMoreClick = { actionSheetItem = item },
                            )
                        }
                        item(key = "library_paginated_footer") {
                            PaginatedFooter(
                                isLoading = state.isLoadingMore,
                                error = state.paginationError,
                                hasMore = state.hasMore,
                                onRetry = onLoadMore,
                                endOfListText = "End of resources",
                            )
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
    }

    if (quickPicker == "session") {
        val options = listOf(PickerOption("__ALL__", "All Sessions", subtitle = "Show resources from every batch/session")) +
            state.sessions.map { PickerOption(it.id, it.name, badge = it.code) }
        SearchableSingleSelectSheet(
            title = "Session",
            groups = listOf(PickerGroup("Batches & Sessions", options)),
            selectedId = state.selectedSessionFilter?.id ?: "__ALL__",
            onSelect = { opt ->
                if (opt.id == "__ALL__") onSelectSession(null)
                else state.sessions.find { it.id == opt.id }?.let(onSelectSession)
            },
            onDismiss = { quickPicker = null },
            totalCount = state.sessions.size,
        )
    }

    if (quickPicker == "college") {
        val options = listOf(PickerOption("__ALL__", "All Colleges", subtitle = "Show resources across every college")) +
            state.colleges.map { PickerOption(it.id, it.name, badge = it.code) }
        SearchableSingleSelectSheet(
            title = "College",
            groups = listOf(PickerGroup("Colleges", options)),
            selectedId = state.selectedCollege?.id ?: "__ALL__",
            onSelect = { opt ->
                if (opt.id == "__ALL__") onSelectCollege(null)
                else state.colleges.find { it.id == opt.id }?.let(onSelectCollege)
            },
            onDismiss = { quickPicker = null },
            totalCount = state.colleges.size,
        )
    }
}

@Composable
private fun LibraryHeaderControls(
    state: LibraryUiState,
    isGuest: Boolean,
    isStudent: Boolean,
    isTeacher: Boolean,
    isAdmin: Boolean,
    activeFilterCount: Int,
    onKeywordChange: (String) -> Unit,
    onOpenFilterSheet: () -> Unit,
    onOpenSessionPicker: () -> Unit,
    onClearSessionFilter: () -> Unit,
    onOpenCollegePicker: () -> Unit,
    onClearCollegeFilter: () -> Unit,
    onSelectResourceType: (ResourceType?) -> Unit,
    onSelectSemester: (Int) -> Unit,
    onOpenTeacherCourseLinker: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Compact Search + Tune Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.keyword,
                onValueChange = onKeywordChange,
                placeholder = {
                    Text(
                        when {
                            isGuest -> "Search Platform resources..."
                            isAdmin -> "Search Platform directory..."
                            isTeacher && state.teacherSubTab == TeacherLibrarySubTab.PLATFORM -> "Search Platform resources..."
                            isStudent && state.studentScope == LibraryScope.MY_COLLEGE -> "Search your college notes & slides..."
                            isStudent && state.studentScope == LibraryScope.PLATFORM -> "Search Platform across all colleges..."
                            else -> "Search courses, notes, slides..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (state.keyword.isNotEmpty()) {
                        IconButton(
                            onClick = { onKeywordChange("") },
                            modifier = Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                textStyle = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp),
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp),
            ) {
                OutlinedIconButton(
                    onClick = onOpenFilterSheet,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = IconButtonDefaults.outlinedIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = "Filter options")
                }
                if (activeFilterCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(8.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                    )
                }
            }
        }

        // Student / CR Semester Chips (My Session only)
        if (isStudent && state.studentScope == LibraryScope.MY_SESSION) {
            val semChips = (1..8).map { it } + listOf(0)
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                semChips.forEach { num ->
                    val active = state.selectedSemesterNumber == num
                    val label = if (num == 0) "All batch files" else "Sem $num"
                    CompactLibraryChip(
                        label = label,
                        selected = active,
                        onClick = { onSelectSemester(num) },
                    )
                }
            }
        }

        // Slim Single-Line Quick-Filter + Type Chip Strip (My College, Platform, Guest, Teacher Platform, Admin)
        val showQuickFilters = isGuest ||
            isAdmin ||
            (isTeacher && state.teacherSubTab == TeacherLibrarySubTab.PLATFORM) ||
            (isStudent && state.studentScope != LibraryScope.MY_SESSION)

        if (showQuickFilters) {
            val showSessionChip = isStudent && (state.studentScope == LibraryScope.MY_COLLEGE || state.studentScope == LibraryScope.PLATFORM)
            val showCollegeChip = isStudent && state.studentScope == LibraryScope.PLATFORM
            val resourceTypes = listOf(
                null to "All",
                ResourceType.NOTES to "Notes",
                ResourceType.SLIDES to "Slides",
                ResourceType.ASSIGNMENT to "Assignment",
                ResourceType.QUESTION_BANK to "Question Bank",
                ResourceType.BOOK to "Book",
            )
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showSessionChip) {
                    val activeSession = state.selectedSessionFilter
                    CompactPickerChip(
                        label = if (activeSession != null) "Session: ${activeSession.name}" else "Session: All",
                        isActive = activeSession != null,
                        onClick = onOpenSessionPicker,
                        onClear = if (activeSession != null) onClearSessionFilter else null,
                    )
                }
                if (showCollegeChip) {
                    val activeCollege = state.selectedCollege
                    CompactPickerChip(
                        label = if (activeCollege != null) "College: ${activeCollege.name}" else "College: All",
                        isActive = activeCollege != null,
                        onClick = onOpenCollegePicker,
                        onClear = if (activeCollege != null) onClearCollegeFilter else null,
                    )
                }
                resourceTypes.forEach { (type, label) ->
                    CompactLibraryChip(
                        label = label,
                        selected = state.selectedType == type,
                        onClick = { onSelectResourceType(type) },
                    )
                }
            }
        }

        // Compact role notices only when needed (Admin & Teacher My Courses)
        when {
            isAdmin -> {
                Text(
                    text = if (state.isPlatformAdmin) {
                        "Platform feed across all colleges • Use Authority Sidebar → Resource Overrides for edits"
                    } else {
                        "Platform feed • College files are inspected in Review; Private files stay hidden"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            isTeacher && state.teacherSubTab == TeacherLibrarySubTab.MY_COURSES -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Your own uploads & Platform files",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    TextButton(
                        onClick = onOpenTeacherCourseLinker,
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                    ) {
                        Text(
                            "Manage courses",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactLibraryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.height(32.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (selected) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CompactPickerChip(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    onClear: (() -> Unit)?,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.height(32.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (isActive && onClear != null) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Clear filter",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onClear),
                )
            } else {
                Icon(
                    Icons.Outlined.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

internal fun libraryEmptyStateCopy(
    isGuest: Boolean,
    hasQueryOrFilters: Boolean,
): Pair<String, String> = when {
    hasQueryOrFilters -> "No matching resources" to "Try adjusting your search query or reset your filters."
    isGuest -> "No public Platform resources yet" to "Sign in to access your college and batch notes, or refresh to check for public Platform materials."
    else -> "No resources found" to "Try adjusting your search query or reset your filters."
}

internal fun courseDetailEmptyStateCopy(
    courseName: String,
    selectedCategory: CategoryItem?,
    isGuest: Boolean,
): Pair<String, String> {
    val title = if (selectedCategory != null) {
        "No files in \"${selectedCategory.name}\""
    } else {
        "No files in $courseName"
    }
    val description = if (isGuest) {
        "No public Platform resources are available here right now. Sign in to access your college and batch materials."
    } else {
        "Be the first to share study material for this category or view all files."
    }
    return title to description
}

internal fun customCourseCategories(categories: List<CategoryItem>): List<CategoryItem> =
    categories
        .filter { !it.isSystem && it.id != null }
        .distinctBy { it.id }

internal fun isCustomCategorySelected(
    selectedCategory: CategoryItem?,
    candidate: CategoryItem,
): Boolean =
    selectedCategory != null &&
        !selectedCategory.isSystem &&
        selectedCategory.id != null &&
        selectedCategory.id == candidate.id

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailContent(
    course: SemesterCourseItem,
    selectedCategory: CategoryItem?,
    resources: List<ResourceListItem>,
    isLoading: Boolean,
    errorMessage: String?,
    isCr: Boolean,
    isGuest: Boolean = false,
    onBack: () -> Unit,
    onSelectCategory: (CategoryItem?) -> Unit,
    onOpenManageCategories: () -> Unit,
    onOpenResource: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onViewNow: (String) -> Unit = onOpenResource,
    currentCollegeId: String? = null,
    isRefreshing: Boolean = false,
    isLoadingMore: Boolean = false,
    hasMore: Boolean = false,
    paginationError: String? = null,
    onRefresh: () -> Unit = onRetry,
    onLoadMore: () -> Unit = {},
) {
    val systemSlidesCategory = remember {
        CategoryItem(id = null, name = "Sir's slides", isSystem = true)
    }

    Column(modifier = modifier.fillMaxSize()) {
        NoteKoiSubScreenTopBar(
            title = course.displayName(),
            subtitle = course.departmentName ?: course.department ?: "Course",
            onBack = onBack,
        )

        // Subtitle / Teacher info
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
            val teachers = course.teacherNames.joinToString(", ")
            if (teachers.isNotEmpty()) {
                Text(
                    text = teachers,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Category Filter Chips (48dp height minimum)
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All", style = MaterialTheme.typography.labelLarge) },
                shape = RoundedCornerShape(8.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )

            val isSlidesSelected = selectedCategory?.isSystem == true
            FilterChip(
                selected = isSlidesSelected,
                onClick = { onSelectCategory(systemSlidesCategory) },
                label = { Text("Sir's slides", style = MaterialTheme.typography.labelLarge) },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.School,
                        contentDescription = "System category",
                        modifier = Modifier.size(17.dp),
                    )
                },
                shape = RoundedCornerShape(8.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )

            val customCategories = remember(course.categories) { customCourseCategories(course.categories) }
            customCategories.forEach { cat ->
                val isSelected = isCustomCategorySelected(selectedCategory, cat)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat.name, style = MaterialTheme.typography.labelLarge) },
                    shape = RoundedCornerShape(8.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }

        // CR Manage Category hint bar
        if (isCr) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable(onClick = onOpenManageCategories),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Manage college categories",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Course Resource Feed with PullToRefreshBox & Pagination
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                isLoading -> NoteKoiLoadingState("Loading files in ${course.displayName()}...")
                errorMessage != null && resources.isEmpty() -> NoteKoiErrorState(errorMessage, onRetry = onRetry)
                resources.isEmpty() -> {
                    val emptyCopy = courseDetailEmptyStateCopy(
                        courseName = course.displayName(),
                        selectedCategory = selectedCategory,
                        isGuest = isGuest,
                    )
                    NoteKoiEmptyState(
                        title = emptyCopy.first,
                        description = emptyCopy.second,
                        icon = Icons.Outlined.Description,
                        actionLabel = if (selectedCategory != null) "Show all files" else "Refresh",
                        onAction = {
                            if (selectedCategory != null) onSelectCategory(null) else onRetry()
                        },
                    )
                }
                else -> {
                    var detailsItem by remember { mutableStateOf<ResourceListItem?>(null) }
                    var actionSheetItem by remember { mutableStateOf<ResourceListItem?>(null) }
                    val listState = rememberLazyListState()
                    val shouldLoadMore by remember {
                        derivedStateOf {
                            val info = listState.layoutInfo
                            val total = info.totalItemsCount
                            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                            total > 0 && lastVisible >= total - 3
                        }
                    }

                    LaunchedEffect(shouldLoadMore, hasMore, isLoadingMore, isLoading, paginationError) {
                        if (shouldLoadMore && hasMore && !isLoadingMore && !isLoading && paginationError == null) {
                            onLoadMore()
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(top = 0.dp, bottom = 172.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(resources, key = { it.id }) { item ->
                                LibraryResourceItemCard(
                                    item = item,
                                    currentCollegeId = currentCollegeId,
                                    onClick = { onOpenResource(item.id) },
                                    onMoreClick = { actionSheetItem = item },
                                )
                            }
                            item(key = "course_paginated_footer") {
                                PaginatedFooter(
                                    isLoading = isLoadingMore,
                                    error = paginationError,
                                    hasMore = hasMore,
                                    onRetry = onLoadMore,
                                    endOfListText = "End of course files",
                                )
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
    }
}

@Composable
fun LibraryResourceItemCard(
    item: ResourceListItem,
    onClick: () -> Unit,
    currentCollegeId: String? = null,
    onDetailsClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = onDetailsClick,
) {
    NoteKoiFileRow(
        item = item,
        currentCollegeId = currentCollegeId,
        showStatusTag = false,
        showAudienceTag = true,
        onClick = onClick,
        onMoreClick = { onMoreClick?.invoke() },
    )
}

// ---------------------------------------------------------------------------
// Bottom Sheets
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
    state: LibraryUiState,
    onSelectCollege: (EntityRef?) -> Unit,
    onSelectDepartment: (EntityRef?) -> Unit,
    onSelectSession: (EntityRef?) -> Unit,
    onSelectCourse: (EntityRef?) -> Unit,
    onSelectType: (ResourceType?) -> Unit,
    onSelectSort: (String) -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activePicker by remember { mutableStateOf<String?>(null) } // "college" | "department" | "session" | "course"

    val showCollegePicker = state.roleMode == LibraryRoleMode.GUEST ||
        state.roleMode == LibraryRoleMode.ADMIN ||
        (state.roleMode == LibraryRoleMode.TEACHER && state.teacherSubTab == TeacherLibrarySubTab.PLATFORM) ||
        (state.roleMode == LibraryRoleMode.STUDENT && state.studentScope == LibraryScope.PLATFORM)

    val showInstitutionalPickers = showCollegePicker ||
        (state.roleMode == LibraryRoleMode.STUDENT && state.studentScope == LibraryScope.MY_COLLEGE)

    if (activePicker == "college") {
        val options = listOf(PickerOption("__ALL__", "All Colleges", subtitle = "Show resources from every college")) +
            state.colleges.map { PickerOption(it.id, it.name, badge = it.code) }
        SearchableSingleSelectSheet(
            title = "College",
            groups = listOf(PickerGroup("Institutions", options)),
            selectedId = state.selectedCollege?.id ?: "__ALL__",
            onSelect = { opt ->
                if (opt.id == "__ALL__") onSelectCollege(null)
                else state.colleges.find { it.id == opt.id }?.let(onSelectCollege)
            },
            onDismiss = { activePicker = null },
            totalCount = state.colleges.size,
        )
    }

    if (activePicker == "department") {
        val options = listOf(PickerOption("__ALL__", "All Departments", subtitle = "Show resources from every department")) +
            state.departments.map { PickerOption(it.id, it.name, badge = it.code) }
        SearchableSingleSelectSheet(
            title = "Department",
            groups = listOf(PickerGroup("Departments", options)),
            selectedId = state.selectedDepartment?.id ?: "__ALL__",
            onSelect = { opt ->
                if (opt.id == "__ALL__") onSelectDepartment(null)
                else state.departments.find { it.id == opt.id }?.let(onSelectDepartment)
            },
            onDismiss = { activePicker = null },
            totalCount = state.departments.size,
        )
    }

    if (activePicker == "session") {
        val options = listOf(PickerOption("__ALL__", "All Sessions", subtitle = "Show resources from every batch/session")) +
            state.sessions.map { PickerOption(it.id, it.name, badge = it.code) }
        SearchableSingleSelectSheet(
            title = "Session",
            groups = listOf(PickerGroup("Batches & Sessions", options)),
            selectedId = state.selectedSessionFilter?.id ?: "__ALL__",
            onSelect = { opt ->
                if (opt.id == "__ALL__") onSelectSession(null)
                else state.sessions.find { it.id == opt.id }?.let(onSelectSession)
            },
            onDismiss = { activePicker = null },
            totalCount = state.sessions.size,
        )
    }

    if (activePicker == "course") {
        val options = listOf(PickerOption("__ALL__", "All Courses", subtitle = "Show resources across all courses")) +
            state.filterCourses.map { PickerOption(it.id, it.name, badge = it.code) }
        SearchableSingleSelectSheet(
            title = "Course",
            groups = listOf(PickerGroup("Courses", options)),
            selectedId = state.selectedCourseFilter?.id ?: "__ALL__",
            onSelect = { opt ->
                if (opt.id == "__ALL__") onSelectCourse(null)
                else state.filterCourses.find { it.id == opt.id }?.let(onSelectCourse)
            },
            onDismiss = { activePicker = null },
            totalCount = state.filterCourses.size,
        )
    }

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Filter library",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                TextButton(
                    onClick = {
                        onReset()
                        onDismiss()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }

            if (showInstitutionalPickers) {
                if (state.isLookupLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (showCollegePicker) {
                    NoteKoiSelectorField(
                        label = "College",
                        selectedTitle = state.selectedCollege?.name,
                        placeholder = "All Colleges",
                        onClick = { activePicker = "college" },
                    )
                }
                NoteKoiSelectorField(
                    label = "Department",
                    selectedTitle = state.selectedDepartment?.name,
                    placeholder = "All Departments",
                    onClick = { activePicker = "department" },
                )
                NoteKoiSelectorField(
                    label = "Session",
                    selectedTitle = state.selectedSessionFilter?.name,
                    placeholder = "All Sessions",
                    onClick = { activePicker = "session" },
                )
                NoteKoiSelectorField(
                    label = "Course",
                    selectedTitle = state.selectedCourseFilter?.name,
                    placeholder = "All Courses",
                    onClick = { activePicker = "course" },
                )
            }

            // Resource Type selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Resource type", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.selectedType == null,
                        onClick = { onSelectType(null) },
                        label = { Text("All") },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                    ResourceType.entries.forEach { type ->
                        FilterChip(
                            selected = state.selectedType == type,
                            onClick = { onSelectType(type) },
                            label = { Text(type.label) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
            }

            // Sort options
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sort by", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("newest" to "Newest", "oldest" to "Oldest", "title" to "Title (A–Z)").forEach { (key, label) ->
                        FilterChip(
                            selected = state.sort == key,
                            onClick = { onSelectSort(key) },
                            label = { Text(label) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
            }

            Button(
                onClick = onApply,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Apply filters", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageCategoriesBottomSheet(
    course: SemesterCourseItem,
    isActionLoading: Boolean,
    onCreateCategory: (String) -> Unit,
    onRenameCategory: (String, String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newCatName by remember { mutableStateOf("") }

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text("Manage categories", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    "${course.displayName()} • College-scoped",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newCatName,
                    onValueChange = { newCatName = it },
                    placeholder = { Text("New category (e.g., Final Prep)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                )
                Button(
                    onClick = {
                        onCreateCategory(newCatName)
                        newCatName = ""
                    },
                    enabled = newCatName.isNotBlank() && !isActionLoading,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Add")
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = "System category locked",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                "Sir's slides",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "System",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                items(course.categories, key = { it.id ?: it.name }) { cat ->
                    val catId = cat.id
                    if (catId != null) {
                        var editName by remember(cat.name) { mutableStateOf(cat.name) }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = editName,
                                    onValueChange = {
                                        editName = it
                                        onRenameCategory(catId, it)
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp),
                                )
                                IconButton(
                                    onClick = { onDeleteCategory(catId) },
                                    enabled = !isActionLoading,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete category",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Done")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherCourseLinkerBottomSheet(
    catalogCourses: List<SemesterCourseItem>,
    linkedCourses: List<SemesterCourseItem>,
    isActionLoading: Boolean,
    onToggleLink: (SemesterCourseItem) -> Unit,
    onDismiss: () -> Unit,
) {
    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text("Manage linked courses", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    "Tap a catalog course to link or unlink yourself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
            ) {
                items(catalogCourses, key = { it.id }) { course ->
                    val isLinked = linkedCourses.any { it.id == course.id }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isLinked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    course.department ?: "COURSE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isLinked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    course.displayName(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = { onToggleLink(course) },
                                enabled = !isActionLoading,
                                shape = RoundedCornerShape(10.dp),
                                colors = if (isLinked) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    ButtonDefaults.outlinedButtonColors()
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                            ) {
                                Text(if (isLinked) "Linked" else "Link")
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Done")
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Android Studio Previews
// ---------------------------------------------------------------------------

private val previewSampleCourses = listOf(
    SemesterCourseItem(
        id = "c1",
        courseId = "c1",
        name = "Design & Analysis of Algorithms",
        department = "CSE-3101",
        fileCount = 14,
        teacherNames = listOf("Dr. Mahmudul Hasan"),
        categories = listOf(
            CategoryItem(id = "cat1", name = "Midterm"),
            CategoryItem(id = "cat2", name = "Lab Manuals"),
        ),
    ),
    SemesterCourseItem(
        id = "c2",
        courseId = "c2",
        name = "Operating Systems",
        department = "CSE-3103",
        fileCount = 9,
        teacherNames = listOf("Prof. Tanvir Hossain"),
        categories = listOf(
            CategoryItem(id = "cat3", name = "Midterm"),
        ),
    ),
)

private val previewSampleResources = listOf(
    ResourceListItem(
        id = "r1",
        title = "Graph Algorithms — Sir's Slides",
        resourceType = "SLIDES",
        audience = AudienceType.PLATFORM,
        state = ResourceState.APPROVED,
        uploaderType = UploaderType.TEACHER,
        collegeId = "c1",
        college = EntityRef("c1", "Rajshahi College"),
        createdAt = "2026-11-29T10:00:00Z",
        updatedAt = "2026-11-29T10:00:00Z",
        uploader = EntityRef("u1", "Dr. Mahmudul Hasan"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c1", "CSE-3101"),
        mimeType = "application/pdf",
        sizeBytes = 4404019,
        versionNo = 2,
        isProtected = false,
    ),
    ResourceListItem(
        id = "r2",
        title = "Algorithms Midterm Formula Sheet",
        resourceType = "NOTES",
        audience = AudienceType.COLLEGE,
        state = ResourceState.APPROVED,
        uploaderType = UploaderType.STUDENT,
        collegeId = "c1",
        college = EntityRef("c1", "Rajshahi College"),
        createdAt = "2026-11-29T10:00:00Z",
        updatedAt = "2026-11-29T10:00:00Z",
        uploader = EntityRef("u2", "Tanvir Ahmed"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c1", "CSE-3101"),
        mimeType = "application/pdf",
        sizeBytes = 1887436,
        versionNo = 1,
        isProtected = true,
    ),
)

private val previewCrossCollegeResources = listOf(
    previewSampleResources[0],
    ResourceListItem(
        id = "r3",
        title = "Dynamic Programming Complete Workbook",
        resourceType = "NOTES",
        audience = AudienceType.PLATFORM,
        state = ResourceState.APPROVED,
        uploaderType = UploaderType.STUDENT,
        collegeId = "c2",
        college = EntityRef("c2", "Dhaka College"),
        createdAt = "2026-11-29T11:00:00Z",
        updatedAt = "2026-11-29T11:00:00Z",
        uploader = EntityRef("u3", "Nusrat Jahan"),
        department = EntityRef("d1", "CSE"),
        course = EntityRef("c1", "CSE-3101"),
        mimeType = "application/pdf",
        sizeBytes = 3145728,
        versionNo = 3,
        isProtected = false,
    ),
)

private val previewStudentUser = MeResponse(
    id = "u2",
    name = "Tanvir Ahmed",
    email = "tanvir@notekoi.com",
    type = UserType.STUDENT,
    accountStatus = AccountStatus.ACTIVE,
    profile = UserProfileView(
        kind = "student",
        id = "p2",
        college = EntityRef("c1", "Rajshahi College"),
        department = EntityRef("d1", "Computer Science"),
        verificationStatus = ProfileVerificationStatus.ACTIVE,
    ),
)

private val previewTeacherUser = MeResponse(
    id = "u1",
    name = "Dr. Mahmudul Hasan",
    email = "hasan@notekoi.com",
    type = UserType.TEACHER,
    accountStatus = AccountStatus.ACTIVE,
    profile = UserProfileView(
        kind = "teacher",
        id = "p1",
        college = EntityRef("c1", "Rajshahi College"),
        departments = listOf(EntityRef("d1", "Computer Science")),
        verificationStatus = ProfileVerificationStatus.ACTIVE,
    ),
)

@Preview(name = "Library - Student Light (Warm Paper)", showBackground = true)
@Composable
fun LibraryStudentLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        LibraryContent(
            state = LibraryUiState(
                roleMode = LibraryRoleMode.STUDENT,
                selectedSemesterNumber = 5,
                selectedSemesterDetail = SemesterDetailResponse("s5", 5, "Semester 5", previewSampleCourses),
            ),
            user = previewStudentUser,
            onKeywordChange = {},
            onSelectSemester = {},
            onSelectTeacherTab = {},
            onSelectCourse = {},
            onOpenFilterSheet = {},
            onOpenTeacherCourseLinker = {},
            onProfileClick = {},
            onOpenResource = {},
            onRetry = {},
            showTopBar = true,
        )
    }
}

@Preview(name = "Course Detail - CR Light (With Categories & Manage)", showBackground = true)
@Composable
fun CourseDetailCrLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        CourseDetailContent(
            course = previewSampleCourses[0],
            selectedCategory = null,
            resources = previewSampleResources,
            isLoading = false,
            errorMessage = null,
            isCr = true,
            onBack = {},
            onSelectCategory = {},
            onOpenManageCategories = {},
            onOpenResource = {},
            onRetry = {},
        )
    }
}

@Preview(name = "Library - Teacher Dark (Pine Charcoal)", showBackground = true)
@Composable
fun LibraryTeacherDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        LibraryContent(
            state = LibraryUiState(
                roleMode = LibraryRoleMode.TEACHER,
                teacherSubTab = TeacherLibrarySubTab.MY_COURSES,
                teacherCourses = previewSampleCourses,
            ),
            user = previewTeacherUser,
            onKeywordChange = {},
            onSelectSemester = {},
            onSelectTeacherTab = {},
            onSelectCourse = {},
            onOpenFilterSheet = {},
            onOpenTeacherCourseLinker = {},
            onProfileClick = {},
            onOpenResource = {},
            onRetry = {},
            showTopBar = true,
        )
    }
}

@Preview(name = "Library - Guest Light (Warm Paper)", showBackground = true)
@Composable
fun LibraryGuestLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        LibraryContent(
            state = LibraryUiState(
                roleMode = LibraryRoleMode.GUEST,
                items = previewSampleResources,
            ),
            user = null,
            onKeywordChange = {},
            onSelectSemester = {},
            onSelectTeacherTab = {},
            onSelectCourse = {},
            onOpenFilterSheet = {},
            onOpenTeacherCourseLinker = {},
            onProfileClick = {},
            onOpenResource = {},
            onRetry = {},
            showTopBar = true,
        )
    }
}

@Preview(
    name = "Library - Multi-Scope Platform (Warm Paper Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun LibraryMultiScopePlatformPreview() {
    NoteKoiTheme(darkTheme = false) {
        LibraryContent(
            state = LibraryUiState(
                roleMode = LibraryRoleMode.STUDENT,
                studentScope = LibraryScope.PLATFORM,
                items = previewCrossCollegeResources,
                hasMore = true,
                isLoadingMore = true,
            ),
            user = previewStudentUser,
            onKeywordChange = {},
            onSelectSemester = {},
            onSelectTeacherTab = {},
            onSelectCourse = {},
            onOpenFilterSheet = {},
            onOpenTeacherCourseLinker = {},
            onProfileClick = {},
            onOpenResource = {},
            onRetry = {},
            showTopBar = true,
        )
    }
}

@Preview(name = "Library Compact Header My College", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun LibraryCompactHeaderMyCollegePreview() {
    NoteKoiTheme(darkTheme = false) {
        LibraryContent(
            state = LibraryUiState(
                roleMode = LibraryRoleMode.STUDENT,
                studentScope = LibraryScope.MY_COLLEGE,
                selectedSessionFilter = EntityRef("s-2223", "2022-23"),
                items = previewCrossCollegeResources,
            ),
            user = previewStudentUser,
            onKeywordChange = {},
            onSelectSemester = {},
            onSelectTeacherTab = {},
            onSelectCourse = {},
            onOpenFilterSheet = {},
            onOpenTeacherCourseLinker = {},
            onProfileClick = {},
            onOpenResource = {},
            onRetry = {},
            showTopBar = false,
        )
    }
}
