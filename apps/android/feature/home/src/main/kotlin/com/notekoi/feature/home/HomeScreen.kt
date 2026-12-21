package com.notekoi.feature.home

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.notekoi.core.auth.SessionManager
import com.notekoi.core.auth.SessionState
import com.notekoi.core.database.ReadingProgressDao
import com.notekoi.core.database.ReadingProgressEntity
import com.notekoi.core.model.ProfileVerificationStatus
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.model.UserType
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.ui.components.NoteKoiActionStatusCard
import com.notekoi.core.ui.components.NoteKoiContinueReadingCard
import com.notekoi.core.ui.components.NoteKoiCourseCard
import com.notekoi.core.ui.theme.LocalNoteKoiColors
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.feature.upload.UploadWorker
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
import javax.inject.Inject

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
)

data class HomeActivityItem(
    val title: String,
    val meta: String,
)

data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val semesterTitle: String = "Current semester courses",
    val courses: List<HomeCourseItem> = emptyList(),
    val activities: List<HomeActivityItem> = emptyList(),
    val crPendingUploadsCount: Int = 0,
    val crPendingStudentsCount: Int = 0,
    val subAdminPendingTeachersCount: Int = 0,
    val subAdminPendingReportsCount: Int = 0,
    val subAdminPendingDeletionsCount: Int = 0,
    val isSystemHealthy: Boolean? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val sessionManager: SessionManager,
    private val api: NoteKoiApi,
    readingProgressDao: ReadingProgressDao,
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

    fun loadDashboard(isRefresh: Boolean = false) {
        val currentSession = sessionManager.state.value as? SessionState.Authenticated ?: return
        if (currentSession.isOffline) {
            _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true) else it.copy(isLoading = true)
            }

            if (isRefresh) {
                runCatching { api.me().data }.onSuccess { freshUser ->
                    sessionManager.updateUser(freshUser)
                }
            }

            val latestUser = (sessionManager.state.value as? SessionState.Authenticated)?.user ?: currentSession.user
            val roles = latestUser.roles.map { it.role }
            val isPlatformAdmin = latestUser.type == UserType.PLATFORM_ADMIN
            val isSubAdmin = UserRoleType.SUB_ADMIN in roles
            val isCr = UserRoleType.CR in roles || UserRoleType.CO_CR in roles
            val isTeacher = latestUser.type == UserType.TEACHER
            val isActive = isPlatformAdmin || latestUser.profile?.verificationStatus == ProfileVerificationStatus.ACTIVE

            coroutineScope {
                val crUploadsDeferred = if (isCr && isActive) {
                    async { runCatching { api.listModerationQueue() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null
                val crStudentsDeferred = if (isCr && isActive) {
                    async { runCatching { api.listPendingStudents() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null

                val subTeachersDeferred = if (isSubAdmin && isActive) {
                    async { runCatching { api.listPendingTeachers() }.getOrNull() }
                } else null
                val subReportsDeferred = if (isSubAdmin && isActive) {
                    async { runCatching { api.listReports() }.getOrNull() }
                } else null
                val subDeletionsDeferred = if (isSubAdmin && isActive) {
                    async { runCatching { api.listDeletionRequests() }.getOrNull() }
                } else null
                val subRolesDeferred: kotlinx.coroutines.Deferred<List<com.notekoi.core.network.RoleAssignmentItem>>? =
                    if (isSubAdmin && isActive) {
                        async { runCatching { api.listRoles().data }.getOrDefault(emptyList()) }
                    } else null

                val healthDeferred = if (isPlatformAdmin) {
                    async {
                        runCatching {
                            val body = api.health().string()
                            body.contains("OK", ignoreCase = true) || body.contains("true", ignoreCase = true)
                        }.getOrNull()
                    }
                } else null
                val auditLogsDeferred: kotlinx.coroutines.Deferred<List<com.notekoi.core.network.AuditLogItem>>? =
                    if (isPlatformAdmin) {
                        async { runCatching { api.listAuditLogs(page = 1, pageSize = 5).data }.getOrDefault(emptyList()) }
                    } else null

                val teacherCoursesDeferred: kotlinx.coroutines.Deferred<List<com.notekoi.core.model.SemesterCourseItem>>? =
                    if (isTeacher && isActive && !isSubAdmin) {
                        async { runCatching { api.listTeacherCourses().data }.getOrDefault(emptyList()) }
                    } else null
                val studentCoursesDeferred: kotlinx.coroutines.Deferred<Pair<String, List<com.notekoi.core.model.SemesterCourseItem>>>? =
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
                            }.getOrDefault("Semester courses" to emptyList())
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
                        semesterTitle = studentCoursesPair?.first?.let { name ->
                        if (name.endsWith("courses", ignoreCase = true)) name else "$name courses"
                    } ?: it.semesterTitle,
                        courses = mappedCourses,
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

@Composable
fun HomeScreen(
    onOpenSavedOffline: () -> Unit,
    onOpenResubmit: () -> Unit,
    onOpenResource: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenReview: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val recent by viewModel.recentReading.collectAsStateWithLifecycle()
    val failedUpload by viewModel.failedUpload.collectAsStateWithLifecycle()
    val activeUploads by viewModel.activeUploads.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val authUser = (session as? SessionState.Authenticated)?.user
    val isOffline = (session as? SessionState.Authenticated)?.isOffline == true

    LaunchedEffect(authUser?.id, authUser?.profile?.verificationStatus, authUser?.roles, isOffline) {
        viewModel.loadDashboard(isRefresh = false)
    }

    HomeContent(
        session = session,
        uiState = uiState,
        recent = recent,
        failedUpload = failedUpload,
        activeUploads = activeUploads,
        onRefresh = { viewModel.loadDashboard(isRefresh = true) },
        onOpenSavedOffline = onOpenSavedOffline,
        onOpenResubmit = onOpenResubmit,
        onOpenResource = onOpenResource,
        onOpenLibrary = onOpenLibrary,
        onOpenReview = onOpenReview,
        onOpenAdmin = onOpenAdmin,
        onRetryUpload = { viewModel.retryUpload(it) },
        onDismissFailedUpload = viewModel::dismissFailedUpload,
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
    activeUploads: List<ActiveUploadBanner> = emptyList(),
    onCancelUpload: (java.util.UUID) -> Unit = {},
) {
    val auth = session as? SessionState.Authenticated
    val roles = auth?.user?.roles?.map { it.role } ?: emptyList()
    val isPlatformAdmin = auth?.user?.type == UserType.PLATFORM_ADMIN
    val isSubAdmin = UserRoleType.SUB_ADMIN in roles
    val isCr = UserRoleType.CR in roles || UserRoleType.CO_CR in roles
    val isTeacher = auth?.user?.type == UserType.TEACHER

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (activeUploads.isNotEmpty()) {
                items(activeUploads, key = { "active_upload_${it.id}" }) { upload ->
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
                                TextButton(onClick = { onCancelUpload(upload.id) }) {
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
            }

            // =====================================================================
            // SECTION 1: SINGLE ACTIONABLE STATUS CARD (STRICT PRIORITY LADDER)
            // =====================================================================
            when {
                // 1. Offline Mode (Highest priority banner)
                auth?.isOffline == true -> {
                    item {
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
                }

                // 2. WorkManager Upload Failed
                failedUpload != null -> {
                    item {
                        NoteKoiActionStatusCard(
                            title = "Upload failed: ${failedUpload.title}",
                            subtitle = failedUpload.errorMessage,
                            actionLabel = "Retry upload",
                            icon = Icons.Outlined.SyncProblem,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            onAction = { onRetryUpload(failedUpload) },
                            secondaryActionLabel = "Dismiss",
                            onSecondaryAction = onDismissFailedUpload,
                        )
                    }
                }

                // 3. Verification Gate (Rejected or Pending)
                auth?.user?.profile?.verificationStatus == ProfileVerificationStatus.REJECTED -> {
                    item {
                        NoteKoiActionStatusCard(
                            title = "Profile verification rejected",
                            subtitle = auth.user.profile?.rejectedReason ?: "Update your registration details and resubmit.",
                            actionLabel = "Edit & Resubmit",
                            icon = Icons.Outlined.ErrorOutline,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            onAction = onOpenResubmit,
                        )
                    }
                }

                auth?.user?.profile?.verificationStatus == ProfileVerificationStatus.PENDING_VERIFICATION -> {
                    item {
                        val extended = LocalNoteKoiColors.current
                        NoteKoiActionStatusCard(
                            title = "Verification pending",
                            subtitle = if (isTeacher) "Your college Sub Admin is reviewing your faculty account. Browse Platform resources in the meantime."
                            else "Your batch CR / Co-CR is reviewing your account. Browse Platform resources in the meantime.",
                            actionLabel = "Browse Library",
                            icon = Icons.Outlined.HourglassTop,
                            containerColor = extended.warningContainer,
                            contentColor = extended.onWarningContainer,
                            onAction = onOpenLibrary,
                        )
                    }
                }

                // 4. Role Action Cards (Live counts, deep-linking to Authority Sidebar)
                isPlatformAdmin -> {
                    item {
                        val healthLabel = when (uiState.isSystemHealthy) {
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
                }

                isSubAdmin -> {
                    item {
                        val summary = "${uiState.subAdminPendingTeachersCount} teacher verification(s), " +
                            "${uiState.subAdminPendingReportsCount} report(s), and " +
                            "${uiState.subAdminPendingDeletionsCount} deletion request(s) in your college."
                        NoteKoiActionStatusCard(
                            title = "College Governance Hub",
                            subtitle = summary,
                            actionLabel = "Open Console",
                            icon = Icons.Outlined.AccountBalance,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onAction = onOpenReview,
                        )
                    }
                }

                isCr -> {
                    item {
                        val totalPending = uiState.crPendingUploadsCount + uiState.crPendingStudentsCount
                        val subtitle = if (totalPending > 0) {
                            "${uiState.crPendingUploadsCount} pending upload(s) and ${uiState.crPendingStudentsCount} student verification(s) awaiting review."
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
                }
            }

            // =====================================================================
            // SECTION 2: CONTINUE READING / RECENT READING CAROUSEL (ROOM)
            // =====================================================================
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isTeacher) "Recent uploads & reads" else "Continue reading",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    if (recent.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                        ) {
                            items(recent, key = { it.resourceId }) { item ->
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
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoStories,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "No recent notes",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "Open any lecture slides or notes from the Library to resume reading here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =====================================================================
            // SECTION 3: LIVE PRIMARY TASK LIST / FEEDS
            // =====================================================================
            if (isPlatformAdmin || isSubAdmin) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isPlatformAdmin) "Recent platform activity" else "Recent college governance",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        if (uiState.isLoading && uiState.activities.isEmpty()) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (uiState.activities.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "No recent governance activity to show right now.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                uiState.activities.forEach { act ->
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
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.size(38.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.CheckCircle,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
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
                }
            } else {
                // Student / Teacher / CR Live Courses List
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isTeacher) "My linked courses" else uiState.semesterTitle,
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

                        if (uiState.isLoading && uiState.courses.isEmpty()) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (uiState.courses.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (auth?.isOffline == true) {
                                        "Course catalog is unavailable while offline. Open Saved offline or reconnect to browse."
                                    } else if (isTeacher) {
                                        "No linked courses yet. Open Library to link courses you teach."
                                    } else {
                                        "No courses available yet. Open Library to browse resources."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                uiState.courses.forEach { course ->
                                    NoteKoiCourseCard(
                                        codeLabel = course.code,
                                        title = course.name,
                                        subtitle = "${course.teacherOrDept} • ${course.fileCount} files",
                                        fileCount = course.fileCount,
                                        onClick = onOpenLibrary,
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

// =============================================================================
// ANDROID STUDIO PREVIEWS
// =============================================================================

@Preview(
    name = "Home - Student (Warm Paper Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun HomeStudentLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        HomeContent(
            session = SessionState.Guest,
            uiState = HomeUiState(
                semesterTitle = "Semester 5 courses",
                courses = listOf(
                    HomeCourseItem("c1", "CSE-3101", "Algorithms & Problem Solving", "Dr. Mahmudul Hasan", 18),
                    HomeCourseItem("c2", "CSE-3103", "Operating Systems", "Engr. Farhana Ahmed", 14),
                ),
            ),
            recent = listOf(
                ReadingProgressEntity("u1", "r1", "Graph Algorithms — Sir's Slides", "CSE-3101", "application/pdf", true, 3, 18, System.currentTimeMillis()),
                ReadingProgressEntity("u1", "r2", "Operating Systems Lab Manual", "CSE-3103", "application/pdf", false, 5, 24, System.currentTimeMillis()),
            ),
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

@Preview(
    name = "Home - CR Moderator (Pine Charcoal Dark)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun HomeCrDarkPreview() {
    val crSession = SessionState.Authenticated(
        user = com.notekoi.core.model.MeResponse(
            id = "u1",
            name = "Arafat Rahman",
            email = "arafat.cse23@rc.edu.bd",
            type = UserType.STUDENT,
            accountStatus = com.notekoi.core.model.AccountStatus.ACTIVE,
            roles = listOf(
                com.notekoi.core.model.PublicRole(
                    id = "r1",
                    role = UserRoleType.CR,
                    scope = com.notekoi.core.model.RoleScope.DEPARTMENT_SESSION,
                ),
            ),
            profile = null,
        ),
        isOffline = false,
    )
    NoteKoiTheme(darkTheme = true) {
        HomeContent(
            session = crSession,
            uiState = HomeUiState(
                crPendingUploadsCount = 4,
                crPendingStudentsCount = 6,
            ),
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

@Preview(
    name = "Home - Offline Mode (Warm Paper Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun HomeOfflinePreview() {
    val offlineSession = SessionState.Authenticated(
        user = com.notekoi.core.model.MeResponse(
            id = "u1",
            name = "Arafat Rahman",
            email = "arafat.cse23@rc.edu.bd",
            type = UserType.STUDENT,
            accountStatus = com.notekoi.core.model.AccountStatus.ACTIVE,
            roles = emptyList(),
            profile = null,
        ),
        isOffline = true,
    )
    NoteKoiTheme(darkTheme = false) {
        HomeContent(
            session = offlineSession,
            uiState = HomeUiState(),
            recent = listOf(
                ReadingProgressEntity("u1", "r1", "Graph Algorithms — Sir's Slides", "CSE-3101", "application/pdf", true, 3, 18, System.currentTimeMillis()),
            ),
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

@Preview(
    name = "Home - Rejected & Failed Upload (Warm Paper Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun HomeRejectedAndFailedPreview() {
    val rejectedSession = SessionState.Authenticated(
        user = com.notekoi.core.model.MeResponse(
            id = "u1",
            name = "Arafat Rahman",
            email = "arafat.cse23@rc.edu.bd",
            type = UserType.STUDENT,
            accountStatus = com.notekoi.core.model.AccountStatus.ACTIVE,
            roles = emptyList(),
            profile = com.notekoi.core.model.UserProfileView(
                kind = "student",
                id = "p1",
                college = com.notekoi.core.model.EntityRef("col1", "Rajshahi College"),
                regNo = "2303018",
                verificationStatus = ProfileVerificationStatus.REJECTED,
                rejectedReason = "RegNo (2303018) does not match CSE 2023-24 batch roster.",
            ),
        ),
        isOffline = false,
    )
    val dummyRetryData = androidx.work.Data.Builder().putString(UploadWorker.KEY_TITLE, "Algorithms_Review.pdf").build()
    val failed = FailedUploadBanner("Algorithms_Review.pdf", "Network connection dropped during chunk transmission.", dummyRetryData)

    NoteKoiTheme(darkTheme = false) {
        HomeContent(
            session = rejectedSession,
            uiState = HomeUiState(),
            recent = emptyList(),
            failedUpload = failed,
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
