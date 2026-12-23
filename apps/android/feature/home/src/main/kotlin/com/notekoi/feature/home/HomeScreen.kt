package com.notekoi.feature.home

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.notekoi.core.auth.SessionManager
import com.notekoi.core.auth.SessionState
import com.notekoi.core.database.DownloadedFileDao
import com.notekoi.core.database.ReadingProgressDao
import com.notekoi.core.database.ReadingProgressEntity
import com.notekoi.core.model.AccountStatus
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.MeResponse
import com.notekoi.core.model.ProfileVerificationStatus
import com.notekoi.core.model.PublicRole
import com.notekoi.core.model.RoleScope
import com.notekoi.core.model.SemesterCourseItem
import com.notekoi.core.model.UserProfileView
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.model.UserType
import com.notekoi.core.network.ApiErrorMapper
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.ui.components.BookHeader
import com.notekoi.core.ui.components.ContinueCard
import com.notekoi.core.ui.components.ContinueCardData
import com.notekoi.core.ui.components.NoteKoiCompactRetryRow
import com.notekoi.core.ui.components.NoteKoiContinueReadingCard
import com.notekoi.core.ui.components.NoteKoiCourseCard
import com.notekoi.core.ui.components.NoteKoiInlineStateCard
import com.notekoi.core.ui.components.NoteKoiSectionState
import com.notekoi.core.ui.components.SegmentedSummaryCard
import com.notekoi.core.ui.components.SegmentedSummaryData
import com.notekoi.core.ui.theme.LocalNoteKoiColors
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.core.ui.theme.NoteKoiTokens
import com.notekoi.feature.upload.UploadWorker
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

internal const val STUDENT_COURSE_PREVIEW_LIMIT = 6

data class FailedUploadBanner(
    val title: String,
    val errorMessage: String,
    val retryData: androidx.work.Data,
)

data class ActiveUploadBanner(
    val id: java.util.UUID,
    val title: String,
    val fileName: String,
    val progress: Int,
    val stage: String,
    val isIndeterminate: Boolean,
)

data class HomeCourseItem(
    val id: String,
    val code: String,
    val name: String,
    val teacherOrDept: String,
    val fileCount: Int,
    val rawCourse: SemesterCourseItem? = null,
)

data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val semesterTitle: String = "Current semester courses",
    val semesterName: String = "This semester",
    val courses: List<HomeCourseItem> = emptyList(),
    val coursesState: NoteKoiSectionState<List<HomeCourseItem>> = NoteKoiSectionState.Loading,
    /** Set only when a network request fails; cleared automatically after a successful call. */
    val hasNetworkFailure: Boolean = false,
)

// =============================================================================
// Typed Section Model (scalable for new sections and roles)
// =============================================================================

sealed interface HomeSection {
    val key: String

    data class ActiveUpload(val banner: ActiveUploadBanner) : HomeSection {
        override val key: String = "active_upload_${banner.id}"
    }

    data object NetworkOfflineBanner : HomeSection {
        override val key: String = "status_network_offline"
    }

    data class FailedUpload(val banner: FailedUploadBanner) : HomeSection {
        override val key: String = "status_failed_upload"
    }

    data class VerificationRejected(val reason: String) : HomeSection {
        override val key: String = "status_verification_rejected"
    }

    data class VerificationPending(val isTeacher: Boolean) : HomeSection {
        override val key: String = "status_verification_pending"
    }

    data class HeroHeader(
        val greeting: String,
        val subtitle: String,
        val isAdminTone: Boolean,
        val primaryTabLabel: String,
        val primaryCount: Int?,
        val primaryDescription: String,
        val savedOfflineCount: Int,
        val showPrimaryCount: Boolean,
        val isCoursesLoading: Boolean,
        val coursesError: NoteKoiSectionState.Error?,
    ) : HomeSection {
        override val key: String = "hero_header"
    }

    /** At most one compact urgent-count row on Home linking directly to Console. */
    data class UrgentConsoleRow(
        val pendingCount: Int,
        val scopeLabel: String,
    ) : HomeSection {
        override val key: String = "urgent_console_row"
    }

    data class ContinueReading(
        val items: List<ReadingProgressEntity>,
    ) : HomeSection {
        override val key: String = "continue_reading"
    }

    data class CoursesPreview(
        val title: String,
        val state: NoteKoiSectionState<List<HomeCourseItem>>,
        val totalCount: Int,
        val hasMore: Boolean,
    ) : HomeSection {
        override val key: String = "courses_preview"
    }
}

fun hasAuthorityRole(user: MeResponse?): Boolean {
    if (user == null) return false
    val roleTypes = user.roles.map { it.role }
    return user.type == UserType.PLATFORM_ADMIN ||
        UserRoleType.PLATFORM_ADMIN in roleTypes ||
        UserRoleType.SUB_ADMIN in roleTypes ||
        UserRoleType.CR in roleTypes ||
        UserRoleType.CO_CR in roleTypes
}

fun isStudentOnlyUser(user: MeResponse?): Boolean {
    if (user == null) return false
    return user.type == UserType.STUDENT && !hasAuthorityRole(user)
}

internal fun shouldLoadCoursesFor(user: MeResponse): Boolean {
    val roles = user.roles.map { it.role }
    val isPlatformAdmin = user.type == UserType.PLATFORM_ADMIN || UserRoleType.PLATFORM_ADMIN in roles
    val isSubAdmin = UserRoleType.SUB_ADMIN in roles
    val isTeacher = user.type == UserType.TEACHER
    val isCr = UserRoleType.CR in roles || UserRoleType.CO_CR in roles
    // Load linked courses for any Teacher (including Teacher + Sub-Admin),
    // and semester courses for Students and CRs (not pure Platform Admin / non-teacher Sub-Admin).
    return isTeacher || isCr || (!isPlatformAdmin && !isSubAdmin)
}

internal fun homeSectionsFor(
    session: SessionState,
    uiState: HomeUiState,
    recent: List<ReadingProgressEntity>,
    savedOfflineCount: Int,
    failedUpload: FailedUploadBanner?,
    activeUploads: List<ActiveUploadBanner>,
    urgentReviewCount: Int = 0,
): List<HomeSection> = buildList {
    val auth = session as? SessionState.Authenticated
    val user = auth?.user
    val roles = user?.roles?.map { it.role }.orEmpty()
    val isPlatformAdmin = user?.type == UserType.PLATFORM_ADMIN || UserRoleType.PLATFORM_ADMIN in roles
    val isSubAdmin = UserRoleType.SUB_ADMIN in roles
    val isTeacher = user?.type == UserType.TEACHER
    val isAuthority = hasAuthorityRole(user)
    val verificationStatus = user?.profile?.verificationStatus
    val isActive = isPlatformAdmin || verificationStatus == null || verificationStatus == ProfileVerificationStatus.ACTIVE
    val loadCourses = user != null && shouldLoadCoursesFor(user) && isActive

    // 1. Unified Hero Header ALWAYS sits first at the top edge behind the status bar.
    val firstName = user?.name?.trim()?.split(" ")?.firstOrNull().orEmpty()
    val greeting = if (firstName.isNotBlank()) "Hi, $firstName" else "Welcome back"
    val profile = user?.profile
    val subtitle = when {
        isPlatformAdmin -> "Platform Admin · Global"
        isSubAdmin && isTeacher -> listOfNotNull("Teacher · Sub Admin", profile?.college?.name).joinToString(" · ")
        isSubAdmin -> listOfNotNull("Sub Admin", profile?.college?.name).joinToString(" · ")
        isTeacher -> listOfNotNull("Teacher", profile?.college?.name).joinToString(" · ")
        else -> listOfNotNull(
            profile?.department?.name?.takeIf { it.isNotBlank() },
            profile?.session?.name?.takeIf { it.isNotBlank() },
            profile?.college?.name?.takeIf { it.isNotBlank() },
        ).joinToString(" · ").ifBlank { "Your courses and saved notes" }
    }

    val readyCourses = (uiState.coursesState as? NoteKoiSectionState.Ready)?.data
    val courseCount = readyCourses?.size
    val primaryTabLabel = when {
        isTeacher -> "My courses"
        loadCourses -> uiState.semesterName
        else -> "Library"
    }
    val primaryDescription = when {
        isTeacher -> {
            val count = courseCount ?: 0
            if (count == 1) "linked course" else "linked courses"
        }
        loadCourses -> {
            val count = courseCount ?: 0
            val word = if (count == 1) "course" else "courses"
            "$word in ${uiState.semesterName}"
        }
        else -> "Browse courses, notes, and slides"
    }

    add(
        HomeSection.HeroHeader(
            greeting = greeting,
            subtitle = subtitle,
            isAdminTone = isPlatformAdmin || isSubAdmin,
            primaryTabLabel = primaryTabLabel,
            primaryCount = courseCount,
            primaryDescription = primaryDescription,
            savedOfflineCount = savedOfflineCount,
            showPrimaryCount = loadCourses,
            isCoursesLoading = loadCourses && uiState.coursesState is NoteKoiSectionState.Loading,
            coursesError = if (loadCourses) uiState.coursesState as? NoteKoiSectionState.Error else null,
        ),
    )

    // 2. At most ONE slim status row directly under the summary card, by strict priority:
    //    Rejected -> Pending -> Offline -> Upload (failed before active).
    when {
        verificationStatus == ProfileVerificationStatus.REJECTED -> add(
            HomeSection.VerificationRejected(
                user.profile?.rejectedReason?.takeIf { it.isNotBlank() }
                    ?: "Update your details and resubmit.",
            ),
        )
        verificationStatus == ProfileVerificationStatus.PENDING_VERIFICATION -> add(
            HomeSection.VerificationPending(isTeacher = isTeacher),
        )
        uiState.hasNetworkFailure && (!loadCourses || uiState.coursesState !is NoteKoiSectionState.Error) ->
            add(HomeSection.NetworkOfflineBanner)
        failedUpload != null -> add(HomeSection.FailedUpload(failedUpload))
        activeUploads.isNotEmpty() -> add(HomeSection.ActiveUpload(activeUploads.last()))
    }

    // 3. At most ONE urgent-count row linking directly to Console (queues & counts live ONLY in Console)
    if (isAuthority && isActive && !uiState.hasNetworkFailure &&
        failedUpload == null &&
        verificationStatus != ProfileVerificationStatus.REJECTED &&
        verificationStatus != ProfileVerificationStatus.PENDING_VERIFICATION
    ) {
        val scopeLabel = when {
            isPlatformAdmin -> "Platform Admin"
            isSubAdmin -> "Sub Admin Console"
            else -> "CR Controls"
        }
        add(
            HomeSection.UrgentConsoleRow(
                pendingCount = urgentReviewCount.coerceAtLeast(0),
                scopeLabel = scopeLabel,
            ),
        )
    }

    // 4. Continue reading
    add(HomeSection.ContinueReading(items = recent))

    // 5. Courses preview (for Students, CRs, and Teachers including Teacher + Sub-Admin)
    if (loadCourses) {
        val previewState = when (val cs = uiState.coursesState) {
            is NoteKoiSectionState.Ready -> NoteKoiSectionState.Ready(cs.data.take(STUDENT_COURSE_PREVIEW_LIMIT))
            else -> cs
        }
        val totalCourses = readyCourses?.size ?: uiState.courses.size
        val sectionTitle = if (isTeacher) "My linked courses" else uiState.semesterTitle
        add(
            HomeSection.CoursesPreview(
                title = sectionTitle,
                state = previewState,
                totalCount = totalCourses,
                hasMore = totalCourses > STUDENT_COURSE_PREVIEW_LIMIT,
            ),
        )
    }
}

// =============================================================================
// ViewModel
// =============================================================================

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val sessionManager: SessionManager,
    private val api: NoteKoiApi,
    readingProgressDao: ReadingProgressDao,
    downloadedFileDao: DownloadedFileDao,
) : ViewModel() {
    private val workManager by lazy { WorkManager.getInstance(context) }
    private val uploadWorkInfos = flow {
        emitAll(workManager.getWorkInfosByTagFlow(UploadWorker.TAG_UPLOAD))
    }.flowOn(Dispatchers.IO)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    val session: StateFlow<SessionState> = sessionManager.state

    @OptIn(ExperimentalCoroutinesApi::class)
    val recentReading: StateFlow<List<ReadingProgressEntity>> = sessionManager.state
        .map { (it as? SessionState.Authenticated)?.user?.id }
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            if (userId == null) flowOf(emptyList())
            else readingProgressDao.observeRecent(userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedOfflineCount: StateFlow<Int> = downloadedFileDao.observeAll()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val failedUpload: StateFlow<FailedUploadBanner?> = uploadWorkInfos
        .map { infos ->
            val failed = infos.lastOrNull { it.state == WorkInfo.State.FAILED } ?: return@map null
            val data = failed.outputData
            val title = data.getString(UploadWorker.KEY_TITLE) ?: "Upload"
            val error = data.getString(UploadWorker.KEY_ERROR) ?: "Upload failed"
            FailedUploadBanner(title = title, errorMessage = error, retryData = data)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeUploads: StateFlow<List<ActiveUploadBanner>> = uploadWorkInfos
        .map { infos ->
            infos
                .filter { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
                .map { info ->
                    val p = info.progress
                    val title = p.getString(UploadWorker.KEY_TITLE) ?: "Uploading file"
                    val fileName = p.getString(UploadWorker.KEY_FILE_NAME) ?: ""
                    val progress = p.getInt(UploadWorker.KEY_PROGRESS, 0)
                    val stage = p.getString(UploadWorker.KEY_STAGE)
                        ?: if (info.state == WorkInfo.State.ENQUEUED) "Queued..." else "Uploading..."
                    ActiveUploadBanner(
                        id = info.id,
                        title = title,
                        fileName = fileName,
                        progress = progress,
                        stage = stage,
                        isIndeterminate = info.state == WorkInfo.State.ENQUEUED || progress <= 0,
                    )
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun retryCourses() {
        val currentSession = sessionManager.state.value as? SessionState.Authenticated ?: return
        loadCoursesIndependently(currentSession.user)
    }

    private fun loadCoursesIndependently(user: MeResponse) {
        val roles = user.roles.map { it.role }
        val isPlatformAdmin = user.type == UserType.PLATFORM_ADMIN || UserRoleType.PLATFORM_ADMIN in roles
        val isTeacher = user.type == UserType.TEACHER
        val isActive = isPlatformAdmin || user.profile?.verificationStatus == null ||
            user.profile?.verificationStatus == ProfileVerificationStatus.ACTIVE

        if (!shouldLoadCoursesFor(user)) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    courses = emptyList(),
                    coursesState = NoteKoiSectionState.Empty(
                        title = "No courses pinned",
                        message = "Browse all courses from Library.",
                        actionLabel = "Library",
                    ),
                )
            }
            return
        }

        if (!isActive) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    courses = emptyList(),
                    coursesState = NoteKoiSectionState.Empty(
                        title = "Verification required",
                        message = "Courses unlock once your account is verified.",
                    ),
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(coursesState = NoteKoiSectionState.Loading) }
            val result = runCatching {
                if (isTeacher) {
                    "My linked courses" to api.listTeacherCourses().data
                } else {
                    val semesters = api.listSemesters().data
                    val firstSem = semesters.firstOrNull()
                    if (firstSem != null) {
                        val detail = api.getSemesterDetail(firstSem.id).data
                        firstSem.name to detail.courses
                    } else {
                        "This semester" to emptyList()
                    }
                }
            }
            result.onSuccess { (semesterName, rawCourses) ->
                val mapped = rawCourses.map { c ->
                    HomeCourseItem(
                        id = c.id,
                        code = c.department ?: "COURSE",
                        name = c.displayName(),
                        teacherOrDept = if (isTeacher) {
                            c.semesterName ?: c.departmentName ?: "Linked course"
                        } else {
                            c.teacherNames.joinToString(", ")
                                .ifBlank { c.departmentName ?: "Catalog course" }
                        },
                        fileCount = c.fileCount,
                        rawCourse = c,
                    )
                }
                val title = if (isTeacher || semesterName.endsWith("courses", ignoreCase = true)) {
                    semesterName
                } else {
                    "$semesterName courses"
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        hasNetworkFailure = false,
                        semesterName = semesterName,
                        semesterTitle = title,
                        courses = mapped,
                        coursesState = if (mapped.isEmpty()) {
                            NoteKoiSectionState.Empty(
                                title = "No courses yet",
                                message = if (isTeacher) {
                                    "Link the courses you teach from Library."
                                } else {
                                    "Courses for $semesterName will appear here once added."
                                },
                                actionLabel = "Library",
                            )
                        } else {
                            NoteKoiSectionState.Ready(mapped)
                        },
                    )
                }
            }.onFailure { err ->
                val mappedErr = ApiErrorMapper.fromThrowable(err)
                val isNetwork = err is IOException
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        hasNetworkFailure = isNetwork,
                        coursesState = NoteKoiSectionState.Error(
                            title = if (isNetwork) "No connection" else "Couldn't load courses",
                            message = mappedErr.message,
                            retryLabel = "Retry",
                        ),
                    )
                }
            }
        }
    }

    fun loadDashboard(isRefresh: Boolean = false) {
        val currentSession = sessionManager.state.value as? SessionState.Authenticated ?: return

        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true) else it.copy(isLoading = true)
            }

            if (isRefresh) {
                runCatching { api.me().data }
                    .onSuccess { freshUser ->
                        sessionManager.updateUser(freshUser)
                        _uiState.update { it.copy(hasNetworkFailure = false) }
                    }
                    .onFailure { err ->
                        if (err is IOException) {
                            _uiState.update { it.copy(hasNetworkFailure = true) }
                        }
                    }
            }

            val latestUser = (sessionManager.state.value as? SessionState.Authenticated)?.user ?: currentSession.user
            loadCoursesIndependently(latestUser)
        }
    }

    fun retryUpload(banner: FailedUploadBanner) {
        workManager.pruneWork()
        val request = OneTimeWorkRequestBuilder<UploadWorker>()
            .addTag(UploadWorker.TAG_UPLOAD)
            .setInputData(banner.retryData)
            .build()
        workManager.enqueue(request)
    }

    fun dismissFailedUpload() {
        workManager.pruneWork()
    }

    fun cancelUpload(id: java.util.UUID) {
        workManager.cancelWorkById(id)
    }
}

// =============================================================================
// Screen & Section-Driven Renderer
// =============================================================================

@Composable
fun HomeScreen(
    onOpenSavedOffline: () -> Unit,
    onOpenResubmit: () -> Unit,
    onOpenResource: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenCourse: (SemesterCourseItem) -> Unit = { onOpenLibrary() },
    onOpenInbox: () -> Unit = {},
    unreadNotificationCount: Int = 0,
    urgentReviewCount: Int = 0,
    onOpenConsole: () -> Unit = {},
    onOpenReview: () -> Unit = onOpenConsole,
    onOpenAdmin: () -> Unit = onOpenConsole,
    onRefreshBadges: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val recent by viewModel.recentReading.collectAsStateWithLifecycle()
    val savedOfflineCount by viewModel.savedOfflineCount.collectAsStateWithLifecycle()
    val failedUpload by viewModel.failedUpload.collectAsStateWithLifecycle()
    val activeUploads by viewModel.activeUploads.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val authUser = (session as? SessionState.Authenticated)?.user

    LaunchedEffect(authUser?.id, authUser?.profile?.verificationStatus, authUser?.roles) {
        viewModel.loadDashboard(isRefresh = false)
    }

    HomeContent(
        session = session,
        uiState = uiState,
        recent = recent,
        savedOfflineCount = savedOfflineCount,
        failedUpload = failedUpload,
        unreadNotificationCount = unreadNotificationCount,
        urgentReviewCount = urgentReviewCount,
        onRefresh = {
            viewModel.loadDashboard(isRefresh = true)
            onRefreshBadges()
        },
        onRetryCourses = { viewModel.retryCourses() },
        onOpenSavedOffline = onOpenSavedOffline,
        onOpenResubmit = onOpenResubmit,
        onOpenResource = onOpenResource,
        onOpenLibrary = onOpenLibrary,
        onOpenCourse = onOpenCourse,
        onOpenInbox = onOpenInbox,
        onOpenConsole = onOpenConsole,
        onOpenReview = onOpenReview,
        onOpenAdmin = onOpenAdmin,
        onRetryUpload = { viewModel.retryUpload(it) },
        onDismissFailedUpload = viewModel::dismissFailedUpload,
        activeUploads = activeUploads,
        onCancelUpload = viewModel::cancelUpload,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    session: SessionState,
    uiState: HomeUiState,
    recent: List<ReadingProgressEntity>,
    failedUpload: FailedUploadBanner?,
    onRefresh: () -> Unit,
    onOpenSavedOffline: () -> Unit,
    onOpenResubmit: () -> Unit,
    onOpenResource: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenAdmin: () -> Unit,
    onRetryUpload: (FailedUploadBanner) -> Unit,
    onDismissFailedUpload: () -> Unit,
    modifier: Modifier = Modifier,
    savedOfflineCount: Int = 0,
    unreadNotificationCount: Int = 0,
    urgentReviewCount: Int = 0,
    onOpenConsole: () -> Unit = onOpenReview,
    onRetryCourses: () -> Unit = onRefresh,
    onOpenCourse: (SemesterCourseItem) -> Unit = { onOpenLibrary() },
    onOpenInbox: () -> Unit = {},
    activeUploads: List<ActiveUploadBanner> = emptyList(),
    onCancelUpload: (java.util.UUID) -> Unit = {},
) {
    val sections = remember(
        session,
        uiState,
        recent,
        savedOfflineCount,
        failedUpload,
        activeUploads,
        urgentReviewCount,
    ) {
        homeSectionsFor(
            session = session,
            uiState = uiState,
            recent = recent,
            savedOfflineCount = savedOfflineCount,
            failedUpload = failedUpload,
            activeUploads = activeUploads,
            urgentReviewCount = urgentReviewCount,
        )
    }
    var selectedSummaryTab by remember { mutableIntStateOf(0) }
    val spacing = NoteKoiTokens.spacing
    val listState = rememberLazyListState()

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 172.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            itemsIndexed(
                items = sections,
                key = { _, item -> item.key },
                contentType = { _, item -> item::class.simpleName },
            ) { index, section ->
                val padded = if (section is HomeSection.HeroHeader) {
                    Modifier
                } else {
                    Modifier.padding(horizontal = spacing.lg)
                }

                when (section) {
                    is HomeSection.ActiveUpload -> Box(modifier = padded) {
                        val ext = NoteKoiTokens.colors
                        val upload = section.banner
                        val message = if (upload.isIndeterminate) {
                            "Queued: ${upload.title}"
                        } else {
                            "Uploading ${upload.title} · ${upload.progress}%"
                        }
                        HomeStatusStrip(
                            icon = Icons.Outlined.CloudUpload,
                            text = message,
                            containerColor = ext.warningContainer,
                            contentColor = ext.onWarningContainer,
                            actionLabel = "Cancel",
                            onClick = { onCancelUpload(upload.id) },
                            progressFraction = if (upload.isIndeterminate) -1f else upload.progress / 100f,
                        )
                    }

                    HomeSection.NetworkOfflineBanner -> Box(modifier = padded) {
                        val ext = NoteKoiTokens.colors
                        HomeStatusStrip(
                            icon = Icons.Outlined.CloudOff,
                            text = "Offline. Showing saved files.",
                            containerColor = ext.warningContainer,
                            contentColor = ext.onWarningContainer,
                            actionLabel = "Open",
                            onClick = onOpenSavedOffline,
                        )
                    }

                    is HomeSection.FailedUpload -> Box(modifier = padded) {
                        HomeStatusStrip(
                            icon = Icons.Outlined.SyncProblem,
                            text = "Upload failed: ${section.banner.title}",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            actionLabel = "Retry",
                            onClick = { onRetryUpload(section.banner) },
                        )
                    }

                    is HomeSection.VerificationRejected -> Box(modifier = padded) {
                        HomeStatusStrip(
                            icon = Icons.Outlined.ErrorOutline,
                            text = section.reason,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            actionLabel = "Edit and resubmit",
                            onClick = onOpenResubmit,
                            maxLinesLargeFont = 2,
                        )
                    }

                    is HomeSection.VerificationPending -> Box(modifier = padded) {
                        val ext = NoteKoiTokens.colors
                        HomeStatusStrip(
                            icon = Icons.Outlined.HourglassTop,
                            text = if (section.isTeacher) {
                                "Verification pending. Your Sub Admin is reviewing your account."
                            } else {
                                "Verification pending. Your CR is reviewing your account."
                            },
                            containerColor = ext.warningContainer,
                            contentColor = ext.onWarningContainer,
                            actionLabel = null,
                            onClick = null,
                        )
                    }

                    is HomeSection.HeroHeader -> {
                        val headerTopColor = if (section.isAdminTone) {
                            NoteKoiTokens.colors.adminHeader
                        } else {
                            NoteKoiTokens.colors.headerGradientStart
                        }
                        val view = LocalView.current
                        androidx.compose.runtime.DisposableEffect(view, headerTopColor) {
                            val window = (view.context as? android.app.Activity)?.window
                            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
                            val previousLight = controller?.isAppearanceLightStatusBars
                            @Suppress("DEPRECATION")
                            val previousStatusColor = window?.statusBarColor
                            @Suppress("DEPRECATION")
                            window?.statusBarColor = headerTopColor.toArgb()
                            controller?.isAppearanceLightStatusBars = false
                            onDispose {
                                if (previousLight != null) {
                                    controller.isAppearanceLightStatusBars = previousLight
                                }
                                if (previousStatusColor != null) {
                                    @Suppress("DEPRECATION")
                                    window.statusBarColor = previousStatusColor
                                }
                            }
                        }

                        val fileWord = if (section.savedOfflineCount == 1) "file" else "files"
                        val summaryState: NoteKoiSectionState<SegmentedSummaryData> = when {
                            selectedSummaryTab == 1 -> NoteKoiSectionState.Ready(
                                SegmentedSummaryData(
                                    leftTabLabel = section.primaryTabLabel,
                                    rightTabLabel = "Saved offline",
                                    valueText = section.savedOfflineCount.toString(),
                                    description = "$fileWord saved on this device for offline reading",
                                    actionLabel = "Open",
                                ),
                            )
                            !section.showPrimaryCount -> NoteKoiSectionState.Ready(
                                SegmentedSummaryData(
                                    leftTabLabel = section.primaryTabLabel,
                                    rightTabLabel = "Saved offline",
                                    valueText = "",
                                    description = section.primaryDescription,
                                    actionLabel = "Browse",
                                ),
                            )
                            section.isCoursesLoading -> NoteKoiSectionState.Loading
                            section.coursesError != null && uiState.hasNetworkFailure -> NoteKoiSectionState.Ready(
                                SegmentedSummaryData(
                                    leftTabLabel = section.primaryTabLabel,
                                    rightTabLabel = "Saved offline",
                                    valueText = "",
                                    description = "Courses are unavailable. Saved files are ready to read.",
                                    actionLabel = "Open saved",
                                ),
                            )
                            section.coursesError != null -> section.coursesError
                            else -> NoteKoiSectionState.Ready(
                                SegmentedSummaryData(
                                    leftTabLabel = section.primaryTabLabel,
                                    rightTabLabel = "Saved offline",
                                    valueText = (section.primaryCount ?: 0).toString(),
                                    description = section.primaryDescription,
                                    actionLabel = "Open",
                                ),
                            )
                        }

                        val summaryHazeState = remember { HazeState() }
                        OverlappingHeaderLayout(
                            overlap = 36.dp,
                            header = {
                                BookHeader(
                                    title = section.greeting,
                                    subtitle = section.subtitle,
                                    isAdminTone = section.isAdminTone,
                                    searchPlaceholder = "Search notes and courses",
                                    onSearchClick = onOpenLibrary,
                                    onNotificationClick = onOpenInbox,
                                    unreadNotificationCount = unreadNotificationCount,
                                    bottomOverlapSpace = 44.dp,
                                    applyStatusBarPadding = index == 0,
                                    modifier = Modifier.haze(state = summaryHazeState),
                                )
                            },
                            card = {
                                SegmentedSummaryCard(
                                    state = summaryState,
                                    selectedIndex = selectedSummaryTab,
                                    onSelectTab = { selectedSummaryTab = it },
                                    onActionClick = {
                                        if (selectedSummaryTab == 1 || uiState.hasNetworkFailure) onOpenSavedOffline()
                                        else onOpenLibrary()
                                    },
                                    hazeState = summaryHazeState,
                                    compactErrorTabs = section.primaryTabLabel to "Saved offline",
                                    onRetry = onRetryCourses,
                                    modifier = Modifier.padding(horizontal = spacing.lg),
                                )
                            },
                        )
                    }

                    is HomeSection.UrgentConsoleRow -> Box(modifier = padded) {
                        val hasUrgent = section.pendingCount > 0
                        val ext = NoteKoiTokens.colors
                        val label = when {
                            section.pendingCount == 1 -> "1 item needs review"
                            section.pendingCount > 1 -> "${section.pendingCount} items need review"
                            else -> "Open Console"
                        }
                        Surface(
                            onClick = onOpenConsole,
                            color = if (hasUrgent) ext.warningContainer else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (hasUrgent) ext.onWarningContainer else MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(NoteKoiTokens.radii.lg),
                            border = BorderStroke(
                                NoteKoiTokens.sizes.hairline,
                                if (hasUrgent) ext.onWarningContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = NoteKoiTokens.sizes.minTouchTarget),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.md, vertical = spacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            ) {
                                Icon(
                                    imageVector = if (hasUrgent) Icons.AutoMirrored.Outlined.FactCheck else Icons.Outlined.AdminPanelSettings,
                                    contentDescription = null,
                                    modifier = Modifier.size(NoteKoiTokens.sizes.iconMd),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = section.scopeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = (if (hasUrgent) ext.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = "Open Console",
                                    modifier = Modifier.size(NoteKoiTokens.sizes.iconMd),
                                )
                            }
                        }
                    }

                    is HomeSection.ContinueReading -> Box(modifier = padded) {
                        val first = section.items.firstOrNull()
                        if (first != null) {
                            val totalPages = first.totalPages
                            val fraction = if (totalPages > 0) {
                                (first.lastPage + 1).toFloat() / totalPages.toFloat()
                            } else {
                                0f
                            }
                            val subtitle = if (totalPages > 0) {
                                "Page ${first.lastPage + 1} of $totalPages"
                            } else {
                                first.courseName
                            }
                            ContinueCard(
                                sectionTitle = "Continue reading",
                                state = NoteKoiSectionState.Ready(
                                    ContinueCardData(
                                        title = first.title,
                                        subtitle = subtitle,
                                        progressFraction = fraction,
                                        isProtected = first.isProtected,
                                    ),
                                ),
                                onClick = { onOpenResource(first.resourceId) },
                            )
                        } else {
                            ContinueCard(
                                sectionTitle = "Continue reading",
                                state = NoteKoiSectionState.Empty(
                                    title = "No recent notes",
                                    message = "Open any lecture slides or notes from the Library to resume reading here.",
                                ),
                                onClick = onOpenLibrary,
                            )
                        }
                    }

                    is HomeSection.CoursesPreview -> Column(
                        modifier = padded.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onOpenLibrary,
                                modifier = Modifier.defaultMinSize(minHeight = NoteKoiTokens.sizes.minTouchTarget),
                            ) {
                                Text(
                                    text = if (section.hasMore) "See all (${section.totalCount})" else "See all",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        when (val cs = section.state) {
                            is NoteKoiSectionState.Loading -> NoteKoiInlineStateCard(
                                title = "Loading courses…",
                                message = "Fetching your current courses.",
                                icon = Icons.Outlined.AutoStories,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                isLoading = true,
                            )
                            is NoteKoiSectionState.Empty -> NoteKoiInlineStateCard(
                                title = cs.title,
                                message = cs.message,
                                icon = Icons.Outlined.AutoStories,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                actionLabel = cs.actionLabel,
                                onAction = onOpenLibrary,
                            )
                            is NoteKoiSectionState.Error -> NoteKoiCompactRetryRow(
                                message = if (uiState.hasNetworkFailure) {
                                    "Couldn't load courses"
                                } else {
                                    cs.message
                                },
                                retryLabel = cs.retryLabel,
                                onRetry = onRetryCourses,
                            )
                            is NoteKoiSectionState.Offline -> NoteKoiInlineStateCard(
                                title = cs.title,
                                message = cs.message,
                                icon = Icons.Outlined.CloudOff,
                                containerColor = NoteKoiTokens.colors.warningContainer,
                                contentColor = NoteKoiTokens.colors.onWarningContainer,
                                actionLabel = cs.actionLabel,
                                onAction = onRetryCourses,
                            )
                            is NoteKoiSectionState.Ready -> Column(
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                cs.data.forEach { course ->
                                    NoteKoiCourseCard(
                                        codeLabel = course.code,
                                        title = course.name,
                                        subtitle = course.teacherOrDept,
                                        fileCount = course.fileCount,
                                        onClick = {
                                            val raw = course.rawCourse
                                            if (raw != null) onOpenCourse(raw) else onOpenLibrary()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlappingHeaderLayout(
    overlap: Dp,
    header: @Composable () -> Unit,
    card: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        contents = listOf(header, card),
        modifier = modifier.fillMaxWidth(),
    ) { (headerMeasurables, cardMeasurables), constraints ->
        val headerPlaceable = headerMeasurables.first().measure(constraints.copy(minHeight = 0))
        val cardPlaceable = cardMeasurables.first().measure(constraints.copy(minHeight = 0))
        val overlapPx = overlap.roundToPx().coerceAtMost(headerPlaceable.height / 2)
        val totalHeight = (headerPlaceable.height + cardPlaceable.height - overlapPx)
            .coerceAtLeast(headerPlaceable.height)
        layout(constraints.maxWidth, totalHeight) {
            headerPlaceable.placeRelative(0, 0)
            cardPlaceable.placeRelative(0, (headerPlaceable.height - overlapPx).coerceAtLeast(0))
        }
    }
}

/**
 * Slim status strip (~48dp) rendered directly beneath the summary card.
 * Stays single-line at normal font size; at large font (>= 1.3x), wraps up to
 * [maxLinesLargeFont] lines and stacks the text action underneath so text isn't cut off.
 * Uses soft theme container tokens with AA+ contrast and zero filled buttons.
 */
@Composable
private fun HomeStatusStrip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
    progressFraction: Float? = null,
    maxLinesLargeFont: Int = 3,
) {
    val spacing = NoteKoiTokens.spacing
    val sizes = NoteKoiTokens.sizes
    val shape = RoundedCornerShape(NoteKoiTokens.radii.md)
    val border = BorderStroke(sizes.hairline, contentColor.copy(alpha = 0.18f))
    val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f

    val innerContent: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isLargeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = contentColor,
                            maxLines = maxLinesLargeFont,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (!actionLabel.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!actionLabel.isNullOrBlank()) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            if (progressFraction != null) {
                val ext = NoteKoiTokens.colors
                if (progressFraction < 0f) {
                    LinearProgressIndicator(
                        color = ext.progress,
                        trackColor = ext.progressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.md),
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { progressFraction.coerceIn(0f, 1f) },
                        color = ext.progress,
                        trackColor = ext.progressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.md),
                    )
                }
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
            modifier = modifier.fillMaxWidth(),
            content = innerContent,
        )
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
            modifier = modifier.fillMaxWidth(),
            content = innerContent,
        )
    }
}

// =============================================================================
// PREVIEWS
// =============================================================================

private fun previewStudentSession(
    status: ProfileVerificationStatus = ProfileVerificationStatus.ACTIVE,
    reason: String? = null,
) = SessionState.Authenticated(
    user = MeResponse(
        id = "preview-s1",
        name = "Nadia Islam",
        email = "nadia@rc.edu.bd",
        type = UserType.STUDENT,
        accountStatus = AccountStatus.ACTIVE,
        roles = emptyList(),
        profile = UserProfileView(
            kind = "student",
            id = "p-s1",
            college = EntityRef("c1", "Rajshahi College"),
            department = EntityRef("d1", "CSE"),
            session = EntityRef("s1", "2023-24"),
            verificationStatus = status,
            rejectedReason = reason,
        ),
    ),
    isOffline = false,
)

private fun previewCourses(count: Int = 3): List<HomeCourseItem> = (1..count).map { i ->
    HomeCourseItem(
        id = "c$i",
        code = "CSE-310$i",
        name = if (i == 1) "Data Structures & Algorithms" else "Course $i — Systems & Architecture",
        teacherOrDept = "Dr. Mahmudul Hasan",
        fileCount = 8 + i,
    )
}

@Preview(name = "Home - Student (Light)", showBackground = true, widthDp = 390, heightDp = 920)
@Composable
fun HomeStudentLightPreview() {
    val list = previewCourses(7)
    NoteKoiTheme(darkTheme = false) {
        HomeContent(
            session = previewStudentSession(),
            uiState = HomeUiState(
                semesterName = "Semester 4",
                semesterTitle = "Semester 4 courses",
                courses = list,
                coursesState = NoteKoiSectionState.Ready(list),
            ),
            recent = listOf(
                ReadingProgressEntity("u1", "r1", "Data Structures: Trees", "CSE-3101", "application/pdf", false, 11, 30, 100L),
            ),
            savedOfflineCount = 5,
            unreadNotificationCount = 3,
            failedUpload = null,
            onRefresh = {},
            onOpenSavedOffline = {},
            onOpenResubmit = {},
            onOpenResource = {},
            onOpenLibrary = {},
            onOpenReview = {},
            onOpenAdmin = {},
            onRetryUpload = {},
            onDismissFailedUpload = {},
        )
    }
}

@Preview(name = "Home - Student (Dark)", showBackground = true, widthDp = 390, heightDp = 920)
@Composable
fun HomeStudentDarkPreview() {
    val list = previewCourses(3)
    NoteKoiTheme(darkTheme = true) {
        HomeContent(
            session = previewStudentSession(),
            uiState = HomeUiState(
                semesterName = "Semester 4",
                semesterTitle = "Semester 4 courses",
                courses = list,
                coursesState = NoteKoiSectionState.Ready(list),
            ),
            recent = listOf(
                ReadingProgressEntity("u1", "r1", "Data Structures: Trees", "CSE-3101", "application/pdf", true, 11, 30, 100L),
            ),
            savedOfflineCount = 2,
            failedUpload = null,
            onRefresh = {},
            onOpenSavedOffline = {},
            onOpenResubmit = {},
            onOpenResource = {},
            onOpenLibrary = {},
            onOpenReview = {},
            onOpenAdmin = {},
            onRetryUpload = {},
            onDismissFailedUpload = {},
        )
    }
}

@Preview(name = "Home - Student Error & Offline (Light)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun HomeStudentErrorPreview() {
    NoteKoiTheme(darkTheme = false) {
        HomeContent(
            session = previewStudentSession(),
            uiState = HomeUiState(
                hasNetworkFailure = true,
                coursesState = NoteKoiSectionState.Error(
                    title = "No connection",
                    message = "Unable to reach the server.",
                ),
            ),
            recent = emptyList(),
            savedOfflineCount = 4,
            failedUpload = null,
            onRefresh = {},
            onOpenSavedOffline = {},
            onOpenResubmit = {},
            onOpenResource = {},
            onOpenLibrary = {},
            onOpenReview = {},
            onOpenAdmin = {},
            onRetryUpload = {},
            onDismissFailedUpload = {},
        )
    }
}

@Preview(name = "Home - CR Moderator (Dark)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun HomeCrDarkPreview() {
    val crSession = SessionState.Authenticated(
        user = MeResponse(
            id = "u1",
            name = "Arafat Rahman",
            email = "arafat.cse23@rc.edu.bd",
            type = UserType.STUDENT,
            accountStatus = AccountStatus.ACTIVE,
            roles = listOf(PublicRole(id = "r1", role = UserRoleType.CR, scope = RoleScope.DEPARTMENT_SESSION)),
            profile = null,
        ),
        isOffline = false,
    )
    NoteKoiTheme(darkTheme = true) {
        HomeContent(
            session = crSession,
            uiState = HomeUiState(),
            urgentReviewCount = 10,
            recent = emptyList(),
            failedUpload = null,
            onRefresh = {},
            onOpenSavedOffline = {},
            onOpenResubmit = {},
            onOpenResource = {},
            onOpenLibrary = {},
            onOpenReview = {},
            onOpenAdmin = {},
            onRetryUpload = {},
            onDismissFailedUpload = {},
        )
    }
}
