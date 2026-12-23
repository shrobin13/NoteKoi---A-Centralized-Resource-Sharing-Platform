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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.Lock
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
import com.notekoi.core.ui.components.NoteKoiActionStatusCard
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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

data class HomeActivityItem(
    val title: String,
    val meta: String,
)

data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val semesterTitle: String = "Current semester courses",
    val semesterName: String = "This semester",
    val courses: List<HomeCourseItem> = emptyList(),
    val coursesState: NoteKoiSectionState<List<HomeCourseItem>> = NoteKoiSectionState.Loading,
    val activities: List<HomeActivityItem> = emptyList(),
    val crPendingUploadsCount: Int = 0,
    val crPendingStudentsCount: Int = 0,
    val subAdminPendingTeachersCount: Int = 0,
    val subAdminPendingReportsCount: Int = 0,
    val subAdminPendingDeletionsCount: Int = 0,
    val isSystemHealthy: Boolean? = null,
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

    data class StudentHeroHeader(
        val greeting: String,
        val subtitle: String,
        val semesterName: String,
        val courseCount: Int?,
        val savedOfflineCount: Int,
        val isCoursesLoading: Boolean,
        val coursesError: NoteKoiSectionState.Error?,
    ) : HomeSection {
        override val key: String = "student_hero_header"
    }

    data class StudentContinueReading(
        val items: List<ReadingProgressEntity>,
    ) : HomeSection {
        override val key: String = "student_continue_reading"
    }

    data class StudentCoursesPreview(
        val title: String,
        val state: NoteKoiSectionState<List<HomeCourseItem>>,
        val totalCount: Int,
        val hasMore: Boolean,
    ) : HomeSection {
        override val key: String = "student_courses_preview"
    }

    // Preserved legacy sections for non-Student roles until their Step 6 rollout.
    data class LegacyPlatformAdminCard(val isHealthy: Boolean?) : HomeSection {
        override val key: String = "legacy_admin_card"
    }

    data class LegacySubAdminCard(
        val pendingTeachers: Int,
        val pendingReports: Int,
        val pendingDeletions: Int,
    ) : HomeSection {
        override val key: String = "legacy_subadmin_card"
    }

    data class LegacyCrCard(
        val pendingUploads: Int,
        val pendingStudents: Int,
    ) : HomeSection {
        override val key: String = "legacy_cr_card"
    }

    data class LegacyContinueReading(
        val isTeacher: Boolean,
        val items: List<ReadingProgressEntity>,
    ) : HomeSection {
        override val key: String = "legacy_continue_reading"
    }

    data class LegacyActivityFeed(
        val isPlatformAdmin: Boolean,
        val isLoading: Boolean,
        val activities: List<HomeActivityItem>,
    ) : HomeSection {
        override val key: String = "legacy_activity_feed"
    }

    data class LegacyCoursesList(
        val isTeacher: Boolean,
        val isOffline: Boolean,
        val title: String,
        val isLoading: Boolean,
        val courses: List<HomeCourseItem>,
    ) : HomeSection {
        override val key: String = "legacy_courses_list"
    }
}

fun isStudentOnlyUser(user: MeResponse?): Boolean {
    if (user == null) return false
    val roleTypes = user.roles.map { it.role }
    return user.type == UserType.STUDENT &&
        UserRoleType.CR !in roleTypes &&
        UserRoleType.CO_CR !in roleTypes &&
        UserRoleType.SUB_ADMIN !in roleTypes &&
        UserRoleType.PLATFORM_ADMIN !in roleTypes
}

internal fun homeSectionsFor(
    session: SessionState,
    uiState: HomeUiState,
    recent: List<ReadingProgressEntity>,
    savedOfflineCount: Int,
    failedUpload: FailedUploadBanner?,
    activeUploads: List<ActiveUploadBanner>,
): List<HomeSection> = buildList {
    val auth = session as? SessionState.Authenticated
    val user = auth?.user
    val roles = user?.roles?.map { it.role }.orEmpty()
    val isPlatformAdmin = user?.type == UserType.PLATFORM_ADMIN || UserRoleType.PLATFORM_ADMIN in roles
    val isSubAdmin = UserRoleType.SUB_ADMIN in roles
    val isCr = UserRoleType.CR in roles || UserRoleType.CO_CR in roles
    val isTeacher = user?.type == UserType.TEACHER
    val studentOnly = isStudentOnlyUser(user)
    val verificationStatus = user?.profile?.verificationStatus

    // 1. Status section (active uploads, request-driven offline, failed upload, verification gate)
    activeUploads.forEach { add(HomeSection.ActiveUpload(it)) }

    if (uiState.hasNetworkFailure) {
        add(HomeSection.NetworkOfflineBanner)
    } else if (failedUpload != null) {
        add(HomeSection.FailedUpload(failedUpload))
    } else if (verificationStatus == ProfileVerificationStatus.REJECTED) {
        add(
            HomeSection.VerificationRejected(
                user.profile?.rejectedReason ?: "Update your registration details and resubmit.",
            ),
        )
    } else if (verificationStatus == ProfileVerificationStatus.PENDING_VERIFICATION) {
        add(HomeSection.VerificationPending(isTeacher = isTeacher))
    }

    if (studentOnly) {
        // Approved Student order: Status -> Header & Search (+ summary) -> Continue reading -> Courses (NO shortcut grid)
        val firstName = user?.name?.trim()?.split(" ")?.firstOrNull().orEmpty()
        val greeting = if (firstName.isNotBlank()) "Hi, $firstName" else "Welcome back"
        val profile = user?.profile
        val subtitle = listOfNotNull(
            profile?.department?.name?.takeIf { it.isNotBlank() },
            profile?.session?.name?.takeIf { it.isNotBlank() },
            profile?.college?.name?.takeIf { it.isNotBlank() },
        ).joinToString(" · ").ifBlank { "Your courses and saved notes" }

        val readyCourses = (uiState.coursesState as? NoteKoiSectionState.Ready)?.data
        add(
            HomeSection.StudentHeroHeader(
                greeting = greeting,
                subtitle = subtitle,
                semesterName = uiState.semesterName,
                courseCount = readyCourses?.size,
                savedOfflineCount = savedOfflineCount,
                isCoursesLoading = uiState.coursesState is NoteKoiSectionState.Loading &&
                    verificationStatus == ProfileVerificationStatus.ACTIVE,
                coursesError = uiState.coursesState as? NoteKoiSectionState.Error,
            ),
        )

        add(HomeSection.StudentContinueReading(items = recent))

        if (verificationStatus == null || verificationStatus == ProfileVerificationStatus.ACTIVE) {
            val previewState = when (val cs = uiState.coursesState) {
                is NoteKoiSectionState.Ready -> NoteKoiSectionState.Ready(cs.data.take(STUDENT_COURSE_PREVIEW_LIMIT))
                else -> cs
            }
            val totalCourses = readyCourses?.size ?: uiState.courses.size
            add(
                HomeSection.StudentCoursesPreview(
                    title = uiState.semesterTitle,
                    state = previewState,
                    totalCount = totalCourses,
                    hasMore = totalCourses > STUDENT_COURSE_PREVIEW_LIMIT,
                ),
            )
        }
        return@buildList
    }

    // Legacy layout for CR / Teacher / Sub-Admin / Platform Admin until their Step 6 rollout.
    if (!uiState.hasNetworkFailure && failedUpload == null &&
        verificationStatus != ProfileVerificationStatus.REJECTED &&
        verificationStatus != ProfileVerificationStatus.PENDING_VERIFICATION
    ) {
        when {
            isPlatformAdmin -> add(HomeSection.LegacyPlatformAdminCard(uiState.isSystemHealthy))
            isSubAdmin -> add(
                HomeSection.LegacySubAdminCard(
                    pendingTeachers = uiState.subAdminPendingTeachersCount,
                    pendingReports = uiState.subAdminPendingReportsCount,
                    pendingDeletions = uiState.subAdminPendingDeletionsCount,
                ),
            )
            isCr -> add(
                HomeSection.LegacyCrCard(
                    pendingUploads = uiState.crPendingUploadsCount,
                    pendingStudents = uiState.crPendingStudentsCount,
                ),
            )
        }
    }

    add(HomeSection.LegacyContinueReading(isTeacher = isTeacher, items = recent))

    if (isPlatformAdmin || isSubAdmin) {
        add(
            HomeSection.LegacyActivityFeed(
                isPlatformAdmin = isPlatformAdmin,
                isLoading = uiState.isLoading,
                activities = uiState.activities,
            ),
        )
    } else {
        add(
            HomeSection.LegacyCoursesList(
                isTeacher = isTeacher,
                isOffline = uiState.hasNetworkFailure,
                title = if (isTeacher) "My linked courses" else uiState.semesterTitle,
                isLoading = uiState.isLoading,
                courses = uiState.courses,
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
    private val workManager = WorkManager.getInstance(context)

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

    val failedUpload: StateFlow<FailedUploadBanner?> = workManager
        .getWorkInfosByTagFlow(UploadWorker.TAG_UPLOAD)
        .map { infos ->
            val failed = infos.lastOrNull { it.state == WorkInfo.State.FAILED } ?: return@map null
            val data = failed.outputData
            val title = data.getString(UploadWorker.KEY_TITLE) ?: "Upload"
            val error = data.getString(UploadWorker.KEY_ERROR) ?: "Upload failed"
            FailedUploadBanner(title = title, errorMessage = error, retryData = data)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeUploads: StateFlow<List<ActiveUploadBanner>> = workManager
        .getWorkInfosByTagFlow(UploadWorker.TAG_UPLOAD)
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

    fun retryStudentCourses() {
        val currentSession = sessionManager.state.value as? SessionState.Authenticated ?: return
        loadStudentCoursesIndependently(currentSession.user)
    }

    private fun loadStudentCoursesIndependently(user: MeResponse) {
        val isActive = user.profile?.verificationStatus == ProfileVerificationStatus.ACTIVE
        if (!isActive) {
            _uiState.update {
                it.copy(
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
                val semesters = api.listSemesters().data
                val firstSem = semesters.firstOrNull()
                if (firstSem != null) {
                    val detail = api.getSemesterDetail(firstSem.id).data
                    firstSem.name to detail.courses
                } else {
                    "This semester" to emptyList()
                }
            }
            result.onSuccess { (semesterName, rawCourses) ->
                val mapped = rawCourses.map { c ->
                    HomeCourseItem(
                        id = c.id,
                        code = c.department ?: "COURSE",
                        name = c.displayName(),
                        teacherOrDept = c.teacherNames.joinToString(", ")
                            .ifBlank { c.departmentName ?: "Catalog course" },
                        fileCount = c.fileCount,
                        rawCourse = c,
                    )
                }
                val title = if (semesterName.endsWith("courses", ignoreCase = true)) {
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
                                message = "Courses for $semesterName will appear here once added.",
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

            if (isStudentOnlyUser(latestUser)) {
                loadStudentCoursesIndependently(latestUser)
                return@launch
            }

            val roles = latestUser.roles.map { it.role }
            val isPlatformAdmin = latestUser.type == UserType.PLATFORM_ADMIN
            val isSubAdmin = UserRoleType.SUB_ADMIN in roles
            val isCr = UserRoleType.CR in roles || UserRoleType.CO_CR in roles
            val isTeacher = latestUser.type == UserType.TEACHER
            val isActive = isPlatformAdmin || latestUser.profile?.verificationStatus == ProfileVerificationStatus.ACTIVE
            var anySuccess = false
            var sawNetworkFailure = false

            coroutineScope {
                val crUploadsDeferred = if (isCr && isActive) {
                    async {
                        runCatching { api.listModerationQueue(pageSize = 1) }
                            .onSuccess { anySuccess = true }
                            .onFailure { if (it is IOException) sawNetworkFailure = true }
                            .getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0
                    }
                } else null
                val crStudentsDeferred = if (isCr && isActive) {
                    async {
                        runCatching { api.listPendingStudents(limit = 50) }
                            .onSuccess { anySuccess = true }
                            .onFailure { if (it is IOException) sawNetworkFailure = true }
                            .getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0
                    }
                } else null

                val subTeachersDeferred = if (isSubAdmin && isActive) {
                    async {
                        runCatching { api.listPendingTeachers() }
                            .onSuccess { anySuccess = true }
                            .onFailure { if (it is IOException) sawNetworkFailure = true }
                            .getOrNull()
                    }
                } else null
                val subReportsDeferred = if (isSubAdmin && isActive) {
                    async {
                        runCatching { api.listReports(pageSize = 1) }
                            .onSuccess { anySuccess = true }
                            .onFailure { if (it is IOException) sawNetworkFailure = true }
                            .getOrNull()
                    }
                } else null
                val subDeletionsDeferred = if (isSubAdmin && isActive) {
                    async {
                        runCatching { api.listDeletionRequests(pageSize = 1) }
                            .onSuccess { anySuccess = true }
                            .onFailure { if (it is IOException) sawNetworkFailure = true }
                            .getOrNull()
                    }
                } else null
                val subRolesDeferred: kotlinx.coroutines.Deferred<List<com.notekoi.core.network.RoleAssignmentItem>>? =
                    if (isSubAdmin && isActive) {
                        async {
                            runCatching { api.listRoles().data }
                                .onSuccess { anySuccess = true }
                                .onFailure { if (it is IOException) sawNetworkFailure = true }
                                .getOrDefault(emptyList())
                        }
                    } else null

                val healthDeferred = if (isPlatformAdmin) {
                    async {
                        runCatching {
                            val body = api.health().string()
                            body.contains("OK", ignoreCase = true) || body.contains("true", ignoreCase = true)
                        }
                            .onSuccess { anySuccess = true }
                            .onFailure { if (it is IOException) sawNetworkFailure = true }
                            .getOrNull()
                    }
                } else null
                val auditLogsDeferred: kotlinx.coroutines.Deferred<List<com.notekoi.core.network.AuditLogItem>>? =
                    if (isPlatformAdmin) {
                        async {
                            runCatching { api.listAuditLogs(page = 1, pageSize = 5).data }
                                .onSuccess { anySuccess = true }
                                .onFailure { if (it is IOException) sawNetworkFailure = true }
                                .getOrDefault(emptyList())
                        }
                    } else null

                val teacherCoursesDeferred: kotlinx.coroutines.Deferred<List<SemesterCourseItem>>? =
                    if (isTeacher && isActive && !isSubAdmin) {
                        async {
                            runCatching { api.listTeacherCourses().data }
                                .onSuccess { anySuccess = true }
                                .onFailure { if (it is IOException) sawNetworkFailure = true }
                                .getOrDefault(emptyList())
                        }
                    } else null
                val studentCoursesDeferred: kotlinx.coroutines.Deferred<Pair<String, List<SemesterCourseItem>>>? =
                    if (!isTeacher && !isSubAdmin && !isPlatformAdmin && isActive) {
                        async {
                            runCatching {
                                val semesters = api.listSemesters().data
                                val firstSem = semesters.firstOrNull()
                                if (firstSem != null) {
                                    val detail = api.getSemesterDetail(firstSem.id).data
                                    firstSem.name to detail.courses
                                } else {
                                    "Semester courses" to emptyList()
                                }
                            }
                                .onSuccess { anySuccess = true }
                                .onFailure { if (it is IOException) sawNetworkFailure = true }
                                .getOrDefault("Semester courses" to emptyList())
                        }
                    } else null

                val crUploads = crUploadsDeferred?.await() ?: 0
                val crStudents = crStudentsDeferred?.await() ?: 0

                val subTeachersEnv = subTeachersDeferred?.await()
                val subReportsEnv = subReportsDeferred?.await()
                val subDeletionsEnv = subDeletionsDeferred?.await()
                val subRoles = subRolesDeferred?.await().orEmpty()

                val isHealthy = healthDeferred?.await()
                val auditLogs = auditLogsDeferred?.await().orEmpty()

                val teacherCourses = teacherCoursesDeferred?.await().orEmpty()
                val studentCoursesPair = studentCoursesDeferred?.await()

                val mappedCourses = when {
                    isTeacher -> teacherCourses.map { c ->
                        HomeCourseItem(
                            id = c.id,
                            code = c.department ?: "COURSE",
                            name = c.displayName(),
                            teacherOrDept = c.semesterName ?: c.departmentName ?: "Linked course",
                            fileCount = c.fileCount,
                            rawCourse = c,
                        )
                    }
                    studentCoursesPair != null -> studentCoursesPair.second.map { c ->
                        HomeCourseItem(
                            id = c.id,
                            code = c.department ?: "COURSE",
                            name = c.displayName(),
                            teacherOrDept = c.teacherNames.joinToString(", ")
                                .ifBlank { c.departmentName ?: "Catalog course" },
                            fileCount = c.fileCount,
                            rawCourse = c,
                        )
                    }
                    else -> emptyList()
                }

                val mappedActivities = when {
                    isPlatformAdmin -> auditLogs.map { log ->
                        HomeActivityItem(
                            title = log.action.replace("_", " "),
                            meta = listOfNotNull(
                                log.targetType ?: log.entityType,
                                log.justification,
                                log.createdAt.take(10),
                            ).filter { it.isNotBlank() }.joinToString(" • "),
                        )
                    }
                    isSubAdmin -> buildList {
                        subTeachersEnv?.data?.take(2)?.forEach { t ->
                            add(
                                HomeActivityItem(
                                    title = "Teacher pending: ${t.name}",
                                    meta = "${t.email} • Awaiting verification",
                                ),
                            )
                        }
                        subReportsEnv?.data?.take(2)?.forEach { r ->
                            add(
                                HomeActivityItem(
                                    title = "Report: ${r.resource?.title ?: "Resource"}",
                                    meta = r.reason,
                                ),
                            )
                        }
                        subRoles.take(2).forEach { role ->
                            add(
                                HomeActivityItem(
                                    title = "${role.role.name}: ${role.name}",
                                    meta = listOfNotNull(role.department?.name, role.session?.name)
                                        .joinToString(" · ")
                                        .ifBlank { role.scope },
                                ),
                            )
                        }
                    }
                    else -> emptyList()
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        hasNetworkFailure = !anySuccess && sawNetworkFailure,
                        semesterTitle = studentCoursesPair?.first?.let { name ->
                            if (name.endsWith("courses", ignoreCase = true)) name else "$name courses"
                        } ?: it.semesterTitle,
                        courses = mappedCourses,
                        coursesState = if (mappedCourses.isEmpty()) {
                            NoteKoiSectionState.Empty("No courses yet", "Open Library to browse resources.")
                        } else {
                            NoteKoiSectionState.Ready(mappedCourses)
                        },
                        activities = mappedActivities,
                        crPendingUploadsCount = crUploads,
                        crPendingStudentsCount = crStudents,
                        subAdminPendingTeachersCount = subTeachersEnv?.let { env -> env.meta?.total ?: env.data.size } ?: 0,
                        subAdminPendingReportsCount = subReportsEnv?.let { env -> env.meta?.total ?: env.data.size } ?: 0,
                        subAdminPendingDeletionsCount = subDeletionsEnv?.let { env -> env.meta?.total ?: env.data.size } ?: 0,
                        isSystemHealthy = isHealthy,
                    )
                }
            }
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
    onOpenReview: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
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
        onRefresh = { viewModel.loadDashboard(isRefresh = true) },
        onRetryCourses = { viewModel.retryStudentCourses() },
        onOpenSavedOffline = onOpenSavedOffline,
        onOpenResubmit = onOpenResubmit,
        onOpenResource = onOpenResource,
        onOpenLibrary = onOpenLibrary,
        onOpenCourse = onOpenCourse,
        onOpenInbox = onOpenInbox,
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
    onRetryCourses: () -> Unit = onRefresh,
    onOpenCourse: (SemesterCourseItem) -> Unit = { onOpenLibrary() },
    onOpenInbox: () -> Unit = {},
    activeUploads: List<ActiveUploadBanner> = emptyList(),
    onCancelUpload: (java.util.UUID) -> Unit = {},
) {
    val auth = session as? SessionState.Authenticated
    val studentOnly = isStudentOnlyUser(auth?.user)
    val sections = remember(session, uiState, recent, savedOfflineCount, failedUpload, activeUploads) {
        homeSectionsFor(
            session = session,
            uiState = uiState,
            recent = recent,
            savedOfflineCount = savedOfflineCount,
            failedUpload = failedUpload,
            activeUploads = activeUploads,
        )
    }
    var selectedSummaryTab by remember { mutableIntStateOf(0) }
    val spacing = NoteKoiTokens.spacing
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.hasNetworkFailure, studentOnly) {
        if (studentOnly && uiState.hasNetworkFailure) {
            listState.scrollToItem(0)
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = if (studentOnly) {
                PaddingValues(bottom = 172.dp)
            } else {
                PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp)
            },
            verticalArrangement = Arrangement.spacedBy(if (studentOnly) spacing.lg else 18.dp),
        ) {
            itemsIndexed(
                items = sections,
                key = { _, item -> item.key },
                contentType = { _, item -> item::class.simpleName },
            ) { index, section ->
                val padded = when {
                    !studentOnly || section is HomeSection.StudentHeroHeader -> Modifier
                    index == 0 -> Modifier
                        .statusBarsPadding()
                        .padding(start = spacing.lg, end = spacing.lg, top = spacing.sm)
                    else -> Modifier.padding(horizontal = spacing.lg)
                }

                when (section) {
                    is HomeSection.ActiveUpload -> Box(modifier = padded) {
                        ActiveUploadCard(upload = section.banner, onCancel = { onCancelUpload(section.banner.id) })
                    }

                    HomeSection.NetworkOfflineBanner -> Box(modifier = padded) {
                        NoteKoiActionStatusCard(
                            title = "You are offline",
                            subtitle = "Saved files — including encrypted Protected notes — remain readable offline.",
                            actionLabel = "Open Saved offline",
                            icon = Icons.Outlined.CloudOff,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onAction = onOpenSavedOffline,
                        )
                    }

                    is HomeSection.FailedUpload -> Box(modifier = padded) {
                        NoteKoiActionStatusCard(
                            title = "Upload failed: ${section.banner.title}",
                            subtitle = section.banner.errorMessage,
                            actionLabel = "Retry upload",
                            icon = Icons.Outlined.SyncProblem,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            onAction = { onRetryUpload(section.banner) },
                            secondaryActionLabel = "Dismiss",
                            onSecondaryAction = onDismissFailedUpload,
                        )
                    }

                    is HomeSection.VerificationRejected -> Box(modifier = padded) {
                        NoteKoiActionStatusCard(
                            title = "Profile verification rejected",
                            subtitle = section.reason,
                            actionLabel = "Edit & Resubmit",
                            icon = Icons.Outlined.ErrorOutline,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            onAction = onOpenResubmit,
                        )
                    }

                    is HomeSection.VerificationPending -> Box(modifier = padded) {
                        val extended = LocalNoteKoiColors.current
                        NoteKoiActionStatusCard(
                            title = "Verification pending",
                            subtitle = if (section.isTeacher) {
                                "Your college Sub Admin is reviewing your faculty account. Browse Platform resources in the meantime."
                            } else {
                                "Your batch CR / Co-CR is reviewing your account. Browse Platform resources in the meantime."
                            },
                            actionLabel = "Browse Library",
                            icon = Icons.Outlined.HourglassTop,
                            containerColor = extended.warningContainer,
                            contentColor = extended.onWarningContainer,
                            onAction = onOpenLibrary,
                        )
                    }

                    is HomeSection.StudentHeroHeader -> {
                        val headerTopColor = NoteKoiTokens.colors.headerGradientStart
                        val view = LocalView.current
                        androidx.compose.runtime.DisposableEffect(view, headerTopColor) {
                            val window = (view.context as? android.app.Activity)?.window
                            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
                            val previousLight = controller?.isAppearanceLightStatusBars
                            @Suppress("DEPRECATION")
                            val previousStatusColor = window?.statusBarColor
                            @Suppress("DEPRECATION")
                            window?.statusBarColor = headerTopColor.toArgb()
                            // Plum BookHeader is dark in both Light & Dark themes -> white status bar icons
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

                        val courseCount = section.courseCount ?: 0
                        val courseWord = if (courseCount == 1) "course" else "courses"
                        val fileWord = if (section.savedOfflineCount == 1) "file" else "files"
                        val summaryState: NoteKoiSectionState<SegmentedSummaryData> = when {
                            selectedSummaryTab == 1 -> NoteKoiSectionState.Ready(
                                SegmentedSummaryData(
                                    leftTabLabel = section.semesterName,
                                    rightTabLabel = "Saved offline",
                                    valueText = section.savedOfflineCount.toString(),
                                    description = "$fileWord saved on this device for offline reading",
                                    actionLabel = "Open",
                                ),
                            )
                            section.isCoursesLoading -> NoteKoiSectionState.Loading
                            section.coursesError != null -> section.coursesError
                            else -> NoteKoiSectionState.Ready(
                                SegmentedSummaryData(
                                    leftTabLabel = section.semesterName,
                                    rightTabLabel = "Saved offline",
                                    valueText = courseCount.toString(),
                                    description = "$courseWord in ${section.semesterName}",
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
                                        if (selectedSummaryTab == 1) onOpenSavedOffline() else onOpenLibrary()
                                    },
                                    hazeState = summaryHazeState,
                                    compactErrorTabs = section.semesterName to "Saved offline",
                                    onRetry = onRetryCourses,
                                    modifier = Modifier.padding(horizontal = spacing.lg),
                                )
                            },
                        )
                    }

                    is HomeSection.StudentContinueReading -> Box(modifier = padded) {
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

                    is HomeSection.StudentCoursesPreview -> Column(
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
                                message = "Fetching your current semester.",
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

                    // Legacy sections for CR / Teacher / Sub-Admin / Platform Admin
                    is HomeSection.LegacyPlatformAdminCard -> {
                        val healthLabel = when (section.isHealthy) {
                            true -> "Healthy"
                            false -> "Degraded"
                            null -> "Checking..."
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            NoteKoiActionStatusCard(
                                title = "Platform Health & Overrides",
                                subtitle = "System status: $healthLabel. Open the Authority Console to inspect semesters, structure, and audit logs.",
                                actionLabel = "Open Console",
                                icon = Icons.Outlined.Dns,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onAction = onOpenAdmin,
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LaptopMac,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = "Heavy bulk institutional setup is also available on the NoteKoi Web Console.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    is HomeSection.LegacySubAdminCard -> NoteKoiActionStatusCard(
                        title = "College Governance Hub",
                        subtitle = "${section.pendingTeachers} teacher verification(s), ${section.pendingReports} report(s), and ${section.pendingDeletions} deletion request(s) in your college.",
                        actionLabel = "Open Console",
                        icon = Icons.Outlined.AccountBalance,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onAction = onOpenReview,
                    )

                    is HomeSection.LegacyCrCard -> {
                        val totalPending = section.pendingUploads + section.pendingStudents
                        val subtitle = if (totalPending > 0) {
                            "${section.pendingUploads} pending upload(s) and ${section.pendingStudents} student verification(s) awaiting review."
                        } else {
                            "Your batch moderation queue is clear. Open CR Controls to manage categories or batch members."
                        }
                        NoteKoiActionStatusCard(
                            title = "CR Moderation Queue",
                            subtitle = subtitle,
                            actionLabel = "Open CR Controls",
                            icon = Icons.AutoMirrored.Outlined.FactCheck,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onAction = onOpenReview,
                        )
                    }

                    is HomeSection.LegacyContinueReading -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Continue reading",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (section.items.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                            ) {
                                items(section.items, key = { it.resourceId }) { item ->
                                    NoteKoiContinueReadingCard(
                                        title = item.title,
                                        courseLabel = item.courseName,
                                        versionLabel = "p.${item.lastPage + 1}/${item.totalPages}",
                                        isProtected = item.isProtected,
                                        statusLabel = if (item.isProtected) "Vault" else "Recent",
                                        statusIcon = if (item.isProtected) Icons.Outlined.Lock else Icons.Outlined.AutoStories,
                                        onClick = { onOpenResource(item.resourceId) },
                                    )
                                }
                            }
                        } else {
                            NoteKoiInlineStateCard(
                                title = "No recent notes",
                                message = "Open any lecture slides or notes from the Library to resume reading here.",
                                icon = Icons.Outlined.AutoStories,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    is HomeSection.LegacyActivityFeed -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (section.isPlatformAdmin) "Recent platform activity" else "Recent college governance",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (section.isLoading && section.activities.isEmpty()) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (section.activities.isEmpty()) {
                            NoteKoiInlineStateCard(
                                title = "No recent activity",
                                message = "No recent governance activity to show right now.",
                                icon = Icons.Outlined.CheckCircle,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                section.activities.forEach { act ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = act.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                )
                                                if (act.meta.isNotBlank()) {
                                                    Text(
                                                        text = act.meta,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is HomeSection.LegacyCoursesList -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            TextButton(
                                onClick = onOpenLibrary,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(
                                    text = "See all",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (section.isLoading && section.courses.isEmpty()) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (section.courses.isEmpty()) {
                            NoteKoiInlineStateCard(
                                title = "No courses available",
                                message = if (section.isOffline) {
                                    "Course catalog is unavailable while offline. Open Saved offline or reconnect to browse."
                                } else if (section.isTeacher) {
                                    "No linked courses yet. Open Library to link courses you teach."
                                } else {
                                    "No courses available yet. Open Library to browse resources."
                                },
                                icon = Icons.Outlined.AutoStories,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                section.courses.forEach { course ->
                                    NoteKoiCourseCard(
                                        codeLabel = course.code,
                                        title = course.name,
                                        subtitle = "${course.teacherOrDept} • ${course.fileCount} files",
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

@Composable
private fun ActiveUploadCard(
    upload: ActiveUploadBanner,
    onCancel: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = upload.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val statusText = if (upload.isIndeterminate) {
                        upload.stage
                    } else {
                        "${upload.stage} ${upload.progress}%"
                    }
                    Text(
                        text = listOfNotNull(
                            statusText,
                            upload.fileName.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.defaultMinSize(minHeight = NoteKoiTokens.sizes.minTouchTarget),
                ) {
                    Text("Cancel")
                }
            }
            if (upload.isIndeterminate) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(
                    progress = { (upload.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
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
            uiState = HomeUiState(crPendingUploadsCount = 4, crPendingStudentsCount = 6),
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
