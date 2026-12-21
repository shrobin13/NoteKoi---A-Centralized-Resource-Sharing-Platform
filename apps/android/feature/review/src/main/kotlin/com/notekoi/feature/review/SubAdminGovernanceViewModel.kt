package com.notekoi.feature.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notekoi.core.auth.SessionManager
import com.notekoi.core.auth.SessionState
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.network.ApiErrorMapper
import com.notekoi.core.network.AppointCrRequest
import com.notekoi.core.network.AssignTeacherDepartmentsRequest
import com.notekoi.core.network.DecideEscalationRequest
import com.notekoi.core.network.DeletionRequestItem
import com.notekoi.core.network.EscalationItem
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.network.ReasonRequest
import com.notekoi.core.network.ReportDecisionRequest
import com.notekoi.core.network.ReportItem
import com.notekoi.core.network.RoleAssignmentItem
import com.notekoi.core.network.StudentDirectoryItem
import com.notekoi.core.network.TeacherDirectoryItem
import com.notekoi.core.network.VerificationCandidateItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ReportDecisionAction { RESOLVE, DISMISS }

data class ReportDecisionPrompt(
    val reportId: String,
    val resourceTitle: String,
    val action: ReportDecisionAction,
)

internal suspend fun submitReportDecision(
    api: NoteKoiApi,
    prompt: ReportDecisionPrompt,
    trimmedNote: String,
) = runCatching {
    val body = ReportDecisionRequest(note = trimmedNote)
    when (prompt.action) {
        ReportDecisionAction.RESOLVE -> api.resolveReport(prompt.reportId, body)
        ReportDecisionAction.DISMISS -> api.dismissReport(prompt.reportId, body)
    }
}

fun validateReportDecisionNote(raw: String): String? {
    val trimmed = raw.trim()
    return when {
        trimmed.isEmpty() -> "Enter a decision note"
        trimmed.length < 5 -> "Decision note must be at least 5 non-whitespace characters"
        trimmed.length > 500 -> "Decision note must be 500 characters or fewer"
        else -> null
    }
}

data class SubAdminScopeInfo(
    val collegeId: String? = null,
    val collegeName: String? = null,
)

data class AppointCrSheetState(
    val isOpen: Boolean = false,
    val department: EntityRef? = null,
    val session: EntityRef? = null,
    val student: StudentDirectoryItem? = null,
    val roleType: String = "CR", // CR | CO_CR
    val reason: String = "",
    val sessionOptions: List<EntityRef> = emptyList(),
    val sessionSearchQuery: String = "",
    val sessionPage: Int = 1,
    val sessionTotal: Int = 0,
    val sessionHasMore: Boolean = false,
    val isSessionsLoadingMore: Boolean = false,
    val studentOptions: List<StudentDirectoryItem> = emptyList(),
    val studentSearchQuery: String = "",
    val isStudentsLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val inlineError: String? = null,
)

data class SubAdminGovernanceUiState(
    val scope: SubAdminScopeInfo = SubAdminScopeInfo(),
    val collegeDepartments: List<EntityRef> = emptyList(),
    val snackbarMessage: String? = null,

    // 1. Teacher Verification
    val pendingTeachers: List<VerificationCandidateItem> = emptyList(),
    val isPendingTeachersLoading: Boolean = false,
    val isPendingTeachersRefreshing: Boolean = false,
    val pendingTeachersError: String? = null,

    // 2. CR / Co-CR Roles
    val roleTypeFilter: String? = null, // null (All) | CR | CO_CR
    val roleDeptFilter: EntityRef? = null,
    val roleSessionFilter: EntityRef? = null,
    val roleSessionOptions: List<EntityRef> = emptyList(),
    val roleSessionSearchQuery: String = "",
    val roleSessionPage: Int = 1,
    val roleSessionHasMore: Boolean = false,
    val isRoleSessionLoadingMore: Boolean = false,
    val roles: List<RoleAssignmentItem> = emptyList(),
    val isRolesLoading: Boolean = false,
    val isRolesRefreshing: Boolean = false,
    val rolesError: String? = null,
    val appointSheet: AppointCrSheetState = AppointCrSheetState(),

    // 3. College Students Directory
    val studentSearchQuery: String = "",
    val studentDeptFilter: EntityRef? = null,
    val studentSessionFilter: EntityRef? = null,
    val studentSessionOptions: List<EntityRef> = emptyList(),
    val studentSessionSearchQuery: String = "",
    val studentSessionPage: Int = 1,
    val studentSessionHasMore: Boolean = false,
    val isStudentSessionLoadingMore: Boolean = false,
    val students: List<StudentDirectoryItem> = emptyList(),
    val studentLimit: Int = 50,
    val studentsHasMore: Boolean = false,
    val isStudentsLoading: Boolean = false,
    val isStudentsRefreshing: Boolean = false,
    val isStudentsLoadingMore: Boolean = false,
    val studentsError: String? = null,

    // 4. College Teachers Directory
    val teacherSearchQuery: String = "",
    val teacherDeptFilter: EntityRef? = null,
    val teachers: List<TeacherDirectoryItem> = emptyList(),
    val teacherLimit: Int = 50,
    val teachersHasMore: Boolean = false,
    val isTeachersLoading: Boolean = false,
    val isTeachersRefreshing: Boolean = false,
    val isTeachersLoadingMore: Boolean = false,
    val teachersError: String? = null,

    // 5. College Reports
    val reportStatusFilter: String = "PENDING",
    val reports: List<ReportItem> = emptyList(),
    val reportsPage: Int = 1,
    val reportsTotal: Int = 0,
    val reportsHasMore: Boolean = false,
    val isReportsLoading: Boolean = false,
    val isReportsRefreshing: Boolean = false,
    val isReportsLoadingMore: Boolean = false,
    val reportsError: String? = null,
    val reportsPaginationError: String? = null,
    val reportDecisionPrompt: ReportDecisionPrompt? = null,
    val reportDecisionNote: String = "",
    val isReportDecisionSubmitting: Boolean = false,
    val reportDecisionError: String? = null,

    // 6. Deletion Requests
    val deletionStatusFilter: String = "PENDING",
    val deletions: List<DeletionRequestItem> = emptyList(),
    val deletionsPage: Int = 1,
    val deletionsTotal: Int = 0,
    val deletionsHasMore: Boolean = false,
    val isDeletionsLoading: Boolean = false,
    val isDeletionsRefreshing: Boolean = false,
    val isDeletionsLoadingMore: Boolean = false,
    val deletionsError: String? = null,
    val deletionsPaginationError: String? = null,

    // 7. CR Escalations
    val escalationStatusFilter: String = "OPEN",
    val escalations: List<EscalationItem> = emptyList(),
    val escalationsPage: Int = 1,
    val escalationsTotal: Int = 0,
    val escalationsHasMore: Boolean = false,
    val isEscalationsLoading: Boolean = false,
    val isEscalationsRefreshing: Boolean = false,
    val isEscalationsLoadingMore: Boolean = false,
    val escalationsError: String? = null,
    val escalationsPaginationError: String? = null,
)

internal fun isBatchCrRole(role: UserRoleType): Boolean =
    role == UserRoleType.CR || role == UserRoleType.CO_CR

internal fun filterBatchCrRoles(roles: List<RoleAssignmentItem>): List<RoleAssignmentItem> =
    roles.filter { isBatchCrRole(it.role) }

internal fun roleBadgeLabel(role: UserRoleType): String = when (role) {
    UserRoleType.CR -> "CR"
    UserRoleType.CO_CR -> "COCR"
    UserRoleType.SUB_ADMIN -> "SA"
    UserRoleType.PLATFORM_ADMIN -> "PA"
}

internal fun soleDepartmentOrNull(departments: List<EntityRef>): EntityRef? =
    departments.singleOrNull()

@HiltViewModel
class SubAdminGovernanceViewModel @Inject constructor(
    private val api: NoteKoiApi,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubAdminGovernanceUiState())
    val uiState: StateFlow<SubAdminGovernanceUiState> = _uiState.asStateFlow()

    private val _mutationEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val mutationEvents: SharedFlow<Unit> = _mutationEvents.asSharedFlow()

    private var studentSearchJob: Job? = null
    private var teacherSearchJob: Job? = null
    private var appointStudentSearchJob: Job? = null
    private var appointSessionSearchJob: Job? = null
    private var roleSessionSearchJob: Job? = null
    private var studentFilterSessionSearchJob: Job? = null

    init {
        refreshScope()
    }

    private fun refreshScope(): SubAdminScopeInfo {
        val user = (sessionManager.state.value as? SessionState.Authenticated)?.user
        val subRole = user?.roles?.firstOrNull { it.role == UserRoleType.SUB_ADMIN }
        val scope = SubAdminScopeInfo(
            collegeId = subRole?.college?.id ?: user?.profile?.college?.id,
            collegeName = subRole?.college?.name ?: user?.profile?.college?.name,
        )
        _uiState.update { it.copy(scope = scope) }
        return scope
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun ensureLoaded(destination: ReviewDestination) {
        val scope = refreshScope()
        if (_uiState.value.collegeDepartments.isEmpty() && !scope.collegeId.isNullOrBlank()) {
            loadCollegeDepartments(scope.collegeId)
        }
        val s = _uiState.value
        when (destination) {
            ReviewDestination.SUBADMIN_TEACHER_VERIFICATION -> if (s.pendingTeachers.isEmpty() && !s.isPendingTeachersLoading && s.pendingTeachersError == null) loadPendingTeachers()
            ReviewDestination.SUBADMIN_ROLES -> if (s.roles.isEmpty() && !s.isRolesLoading && s.rolesError == null) loadRoles()
            ReviewDestination.SUBADMIN_STUDENTS -> if (s.students.isEmpty() && !s.isStudentsLoading && s.studentsError == null) loadStudents()
            ReviewDestination.SUBADMIN_TEACHERS -> if (s.teachers.isEmpty() && !s.isTeachersLoading && s.teachersError == null) loadTeachers()
            ReviewDestination.SUBADMIN_REPORTS -> if (s.reports.isEmpty() && !s.isReportsLoading && s.reportsError == null) loadReports(reset = true)
            ReviewDestination.SUBADMIN_DELETIONS -> if (s.deletions.isEmpty() && !s.isDeletionsLoading && s.deletionsError == null) loadDeletions(reset = true)
            ReviewDestination.SUBADMIN_ESCALATIONS -> if (s.escalations.isEmpty() && !s.isEscalationsLoading && s.escalationsError == null) loadEscalations(reset = true)
            else -> Unit
        }
    }

    private fun loadCollegeDepartments(collegeId: String) {
        viewModelScope.launch {
            runCatching { api.listCollegeDepartments(collegeId).data }
                .onSuccess { depts ->
                    val soleDept = soleDepartmentOrNull(depts)
                    var shouldLoadRoleSessions = false
                    var shouldLoadStudentSessions = false
                    _uiState.update { s ->
                        val nextRoleDept = s.roleDeptFilter ?: soleDept
                        val nextStudentDept = s.studentDeptFilter ?: soleDept
                        val nextTeacherDept = s.teacherDeptFilter ?: soleDept
                        shouldLoadRoleSessions = s.roleDeptFilter == null && soleDept != null
                        shouldLoadStudentSessions = s.studentDeptFilter == null && soleDept != null
                        s.copy(
                            collegeDepartments = depts,
                            roleDeptFilter = nextRoleDept,
                            studentDeptFilter = nextStudentDept,
                            teacherDeptFilter = nextTeacherDept,
                        )
                    }
                    if (soleDept != null) {
                        if (shouldLoadRoleSessions) {
                            loadRoleSessions(soleDept.id, search = "", reset = true)
                        }
                        if (shouldLoadStudentSessions) {
                            loadStudentFilterSessions(soleDept.id, search = "", reset = true)
                        }
                    }
                }
        }
    }

    // -------------------------------------------------------------------------
    // 1. Teacher Verification
    // -------------------------------------------------------------------------
    fun loadPendingTeachers(refreshing: Boolean = false) {
        val collegeId = refreshScope().collegeId
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isPendingTeachersLoading = !refreshing && it.pendingTeachers.isEmpty(),
                    isPendingTeachersRefreshing = refreshing,
                    pendingTeachersError = null,
                )
            }
            runCatching { api.listPendingTeachers(status = "PENDING_VERIFICATION", collegeId = collegeId, limit = 50) }
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            pendingTeachers = res.data,
                            isPendingTeachersLoading = false,
                            isPendingTeachersRefreshing = false,
                        )
                    }
                }
                .onFailure { err ->
                    val msg = ApiErrorMapper.fromThrowable(err).message
                    _uiState.update {
                        it.copy(
                            isPendingTeachersLoading = false,
                            isPendingTeachersRefreshing = false,
                            pendingTeachersError = if (it.pendingTeachers.isEmpty()) msg else null,
                            snackbarMessage = if (it.pendingTeachers.isNotEmpty()) msg else it.snackbarMessage,
                        )
                    }
                }
        }
    }

    fun approveTeacher(profileId: String, departmentIds: List<String>) {
        if (departmentIds.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Assign at least one department") }
            return
        }
        viewModelScope.launch {
            runCatching {
                api.assignTeacherDepartments(profileId, AssignTeacherDepartmentsRequest(departmentIds))
                api.approveTeacher(profileId)
            }.onSuccess { res ->
                _uiState.update { s ->
                    s.copy(
                        pendingTeachers = s.pendingTeachers.filterNot { it.profileId == profileId },
                        snackbarMessage = res.message.ifBlank { "Teacher verified" },
                    )
                }
                _mutationEvents.tryEmit(Unit)
                loadPendingTeachers(refreshing = true)
                loadTeachers(refreshing = true)
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = ApiErrorMapper.fromThrowable(err).message) }
            }
        }
    }

    fun rejectTeacher(profileId: String, reason: String) = mutateAndRefresh(
        action = { api.rejectTeacher(profileId, ReasonRequest(reason)) },
        fallbackMessage = "Teacher registration rejected",
        onDone = {
            _uiState.update { s -> s.copy(pendingTeachers = s.pendingTeachers.filterNot { it.profileId == profileId }) }
            loadPendingTeachers(refreshing = true)
        },
    )

    // -------------------------------------------------------------------------
    // 2. CR / Co-CR Roles + Appoint CR Sheet (100+ Sessions)
    // -------------------------------------------------------------------------
    fun setRoleTypeFilter(role: String?) {
        if (_uiState.value.roleTypeFilter == role) return
        _uiState.update { it.copy(roleTypeFilter = role) }
        loadRoles()
    }

    fun setRoleDeptFilter(dept: EntityRef?) {
        _uiState.update {
            it.copy(
                roleDeptFilter = dept,
                roleSessionFilter = null,
                roleSessionOptions = emptyList(),
                roleSessionSearchQuery = "",
                roleSessionPage = 1,
                roleSessionHasMore = false,
            )
        }
        if (dept != null) {
            loadRoleSessions(dept.id, search = "", reset = true)
        }
        loadRoles()
    }

    fun setRoleSessionFilter(session: EntityRef?) {
        _uiState.update { it.copy(roleSessionFilter = session) }
        loadRoles()
    }

    fun onRoleSessionSearchChange(query: String) {
        val deptId = _uiState.value.roleDeptFilter?.id ?: return
        _uiState.update { it.copy(roleSessionSearchQuery = query) }
        roleSessionSearchJob?.cancel()
        roleSessionSearchJob = viewModelScope.launch {
            delay(250)
            loadRoleSessions(deptId, search = query, reset = true)
        }
    }

    fun loadMoreRoleSessions() {
        val deptId = _uiState.value.roleDeptFilter?.id ?: return
        loadRoleSessions(deptId, search = _uiState.value.roleSessionSearchQuery, reset = false)
    }

    private fun loadRoleSessions(departmentId: String, search: String, reset: Boolean) {
        val current = _uiState.value
        val page = if (reset) 1 else current.roleSessionPage + 1
        if (!reset && (current.isRoleSessionLoadingMore || !current.roleSessionHasMore)) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRoleSessionLoadingMore = !reset) }
            runCatching {
                api.listSessions(
                    departmentId = departmentId,
                    status = "active",
                    search = search.trim().ifBlank { null },
                    page = page,
                    pageSize = 50,
                )
            }.onSuccess { res ->
                val merged = if (reset) res.data else (current.roleSessionOptions + res.data).distinctBy { it.id }
                val totalPages = res.meta?.totalPages ?: 1
                _uiState.update {
                    it.copy(
                        roleSessionOptions = merged,
                        roleSessionPage = page,
                        roleSessionHasMore = page < totalPages && res.data.isNotEmpty(),
                        isRoleSessionLoadingMore = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isRoleSessionLoadingMore = false) }
            }
        }
    }

    fun loadRoles(refreshing: Boolean = false) {
        val scope = refreshScope()
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRolesLoading = !refreshing && it.roles.isEmpty(),
                    isRolesRefreshing = refreshing,
                    rolesError = null,
                )
            }
            runCatching {
                api.listRoles(
                    role = s.roleTypeFilter,
                    collegeId = scope.collegeId,
                    departmentId = s.roleDeptFilter?.id,
                    sessionId = s.roleSessionFilter?.id,
                    limit = 100,
                )
            }.onSuccess { res ->
                val batchRoles = filterBatchCrRoles(res.data)
                _uiState.update {
                    it.copy(
                        roles = batchRoles,
                        isRolesLoading = false,
                        isRolesRefreshing = false,
                    )
                }
            }.onFailure { err ->
                val msg = ApiErrorMapper.fromThrowable(err).message
                _uiState.update {
                    it.copy(
                        isRolesLoading = false,
                        isRolesRefreshing = false,
                        rolesError = if (it.roles.isEmpty()) msg else null,
                        snackbarMessage = if (it.roles.isNotEmpty()) msg else it.snackbarMessage,
                    )
                }
            }
        }
    }

    fun revokeRole(roleId: String, reason: String) = mutateAndRefresh(
        action = { api.revokeRole(roleId, ReasonRequest(reason)) },
        fallbackMessage = "Role revoked",
        onDone = {
            _uiState.update { s -> s.copy(roles = s.roles.filterNot { it.id == roleId }) }
            loadRoles(refreshing = true)
        },
    )

    fun openAppointCrSheet() {
        val scope = refreshScope()
        if (_uiState.value.collegeDepartments.isEmpty() && !scope.collegeId.isNullOrBlank()) {
            loadCollegeDepartments(scope.collegeId)
        }
        _uiState.update {
            it.copy(appointSheet = AppointCrSheetState(isOpen = true))
        }
    }

    fun dismissAppointCrSheet() {
        _uiState.update { it.copy(appointSheet = AppointCrSheetState(isOpen = false)) }
    }

    fun selectAppointDepartment(dept: EntityRef) {
        _uiState.update {
            it.copy(
                appointSheet = it.appointSheet.copy(
                    department = dept,
                    session = null,
                    student = null,
                    sessionOptions = emptyList(),
                    sessionSearchQuery = "",
                    sessionPage = 1,
                    sessionHasMore = false,
                    studentOptions = emptyList(),
                    inlineError = null,
                ),
            )
        }
        loadAppointSessions(dept.id, search = "", reset = true)
    }

    fun onAppointSessionSearchChange(query: String) {
        val deptId = _uiState.value.appointSheet.department?.id ?: return
        _uiState.update { it.copy(appointSheet = it.appointSheet.copy(sessionSearchQuery = query)) }
        appointSessionSearchJob?.cancel()
        appointSessionSearchJob = viewModelScope.launch {
            delay(250)
            loadAppointSessions(deptId, search = query, reset = true)
        }
    }

    fun loadMoreAppointSessions() {
        val deptId = _uiState.value.appointSheet.department?.id ?: return
        loadAppointSessions(deptId, search = _uiState.value.appointSheet.sessionSearchQuery, reset = false)
    }

    private fun loadAppointSessions(departmentId: String, search: String, reset: Boolean) {
        val sheet = _uiState.value.appointSheet
        val page = if (reset) 1 else sheet.sessionPage + 1
        if (!reset && (sheet.isSessionsLoadingMore || !sheet.sessionHasMore)) return

        viewModelScope.launch {
            _uiState.update { it.copy(appointSheet = it.appointSheet.copy(isSessionsLoadingMore = !reset)) }
            runCatching {
                api.listSessions(
                    departmentId = departmentId,
                    status = "active",
                    search = search.trim().ifBlank { null },
                    page = page,
                    pageSize = 50,
                )
            }.onSuccess { res ->
                val merged = if (reset) res.data else (_uiState.value.appointSheet.sessionOptions + res.data).distinctBy { it.id }
                val totalPages = res.meta?.totalPages ?: 1
                _uiState.update {
                    it.copy(
                        appointSheet = it.appointSheet.copy(
                            sessionOptions = merged,
                            sessionPage = page,
                            sessionTotal = res.meta?.total ?: merged.size,
                            sessionHasMore = page < totalPages && res.data.isNotEmpty(),
                            isSessionsLoadingMore = false,
                        ),
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(appointSheet = it.appointSheet.copy(isSessionsLoadingMore = false)) }
            }
        }
    }

    fun selectAppointSession(session: EntityRef) {
        _uiState.update {
            it.copy(
                appointSheet = it.appointSheet.copy(
                    session = session,
                    student = null,
                    studentOptions = emptyList(),
                    studentSearchQuery = "",
                    inlineError = null,
                ),
            )
        }
        loadAppointStudents(search = "")
    }

    fun onAppointStudentSearchChange(query: String) {
        _uiState.update { it.copy(appointSheet = it.appointSheet.copy(studentSearchQuery = query)) }
        appointStudentSearchJob?.cancel()
        appointStudentSearchJob = viewModelScope.launch {
            delay(250)
            loadAppointStudents(search = query)
        }
    }

    private fun loadAppointStudents(search: String) {
        val scope = _uiState.value.scope
        val deptId = _uiState.value.appointSheet.department?.id ?: return
        val sessionId = _uiState.value.appointSheet.session?.id ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(appointSheet = it.appointSheet.copy(isStudentsLoading = true)) }
            runCatching {
                api.listCollegeStudents(
                    collegeId = scope.collegeId,
                    departmentId = deptId,
                    sessionId = sessionId,
                    q = search.trim().ifBlank { null },
                    limit = 50,
                ).data
            }.onSuccess { students ->
                _uiState.update {
                    it.copy(
                        appointSheet = it.appointSheet.copy(
                            studentOptions = students,
                            isStudentsLoading = false,
                        ),
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(appointSheet = it.appointSheet.copy(isStudentsLoading = false)) }
            }
        }
    }

    fun selectAppointStudent(student: StudentDirectoryItem) {
        _uiState.update {
            it.copy(appointSheet = it.appointSheet.copy(student = student, inlineError = null))
        }
    }

    fun setAppointRoleType(roleType: String) {
        _uiState.update {
            it.copy(appointSheet = it.appointSheet.copy(roleType = roleType, inlineError = null))
        }
    }

    fun setAppointReason(reason: String) {
        _uiState.update { it.copy(appointSheet = it.appointSheet.copy(reason = reason)) }
    }

    fun submitAppointCr() {
        val scope = _uiState.value.scope
        val sheet = _uiState.value.appointSheet
        val collegeId = scope.collegeId
        val deptId = sheet.department?.id
        val sessionId = sheet.session?.id
        val student = sheet.student

        if (collegeId.isNullOrBlank() || deptId.isNullOrBlank() || sessionId.isNullOrBlank() || student == null) {
            _uiState.update {
                it.copy(appointSheet = it.appointSheet.copy(inlineError = "Select department, session, and student first."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(appointSheet = it.appointSheet.copy(isSubmitting = true, inlineError = null)) }
            runCatching {
                api.appointCr(
                    AppointCrRequest(
                        userId = student.userId,
                        collegeId = collegeId,
                        departmentId = deptId,
                        sessionId = sessionId,
                        role = sheet.roleType,
                        reason = sheet.reason.trim().ifBlank { null },
                    ),
                )
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        appointSheet = AppointCrSheetState(isOpen = false),
                        snackbarMessage = res.message.ifBlank { "${sheet.roleType} appointed" },
                    )
                }
                _mutationEvents.tryEmit(Unit)
                loadRoles(refreshing = true)
            }.onFailure { err ->
                val netErr = ApiErrorMapper.fromThrowable(err)
                val friendly = if (netErr.httpCode == 409 || netErr.code == "ROLE_SLOT_TAKEN") {
                    "${netErr.message} Revoke the current ${if (sheet.roleType == "CO_CR") "Co-CR" else "CR"} first."
                } else {
                    netErr.message
                }
                _uiState.update {
                    it.copy(
                        appointSheet = it.appointSheet.copy(
                            isSubmitting = false,
                            inlineError = friendly,
                        ),
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. College Students Directory
    // -------------------------------------------------------------------------
    fun onStudentSearchChange(query: String) {
        _uiState.update { it.copy(studentSearchQuery = query, studentLimit = 50) }
        studentSearchJob?.cancel()
        studentSearchJob = viewModelScope.launch {
            delay(300)
            loadStudents()
        }
    }

    fun setStudentDeptFilter(dept: EntityRef?) {
        _uiState.update {
            it.copy(
                studentDeptFilter = dept,
                studentSessionFilter = null,
                studentSessionOptions = emptyList(),
                studentSessionSearchQuery = "",
                studentSessionPage = 1,
                studentSessionHasMore = false,
                studentLimit = 50,
            )
        }
        if (dept != null) {
            loadStudentFilterSessions(dept.id, search = "", reset = true)
        }
        loadStudents()
    }

    fun setStudentSessionFilter(session: EntityRef?) {
        _uiState.update { it.copy(studentSessionFilter = session, studentLimit = 50) }
        loadStudents()
    }

    fun clearStudentFilters() {
        val soleDept = soleDepartmentOrNull(_uiState.value.collegeDepartments)
        _uiState.update {
            it.copy(
                studentDeptFilter = soleDept,
                studentSessionFilter = null,
                studentSessionOptions = if (soleDept != null) it.studentSessionOptions else emptyList(),
                studentLimit = 50,
            )
        }
        loadStudents()
    }

    fun onStudentFilterSessionSearchChange(query: String) {
        val deptId = _uiState.value.studentDeptFilter?.id ?: return
        _uiState.update { it.copy(studentSessionSearchQuery = query) }
        studentFilterSessionSearchJob?.cancel()
        studentFilterSessionSearchJob = viewModelScope.launch {
            delay(250)
            loadStudentFilterSessions(deptId, search = query, reset = true)
        }
    }

    fun loadMoreStudentFilterSessions() {
        val deptId = _uiState.value.studentDeptFilter?.id ?: return
        loadStudentFilterSessions(deptId, search = _uiState.value.studentSessionSearchQuery, reset = false)
    }

    private fun loadStudentFilterSessions(departmentId: String, search: String, reset: Boolean) {
        val current = _uiState.value
        val page = if (reset) 1 else current.studentSessionPage + 1
        if (!reset && (current.isStudentSessionLoadingMore || !current.studentSessionHasMore)) return

        viewModelScope.launch {
            _uiState.update { it.copy(isStudentSessionLoadingMore = !reset) }
            runCatching {
                api.listSessions(
                    departmentId = departmentId,
                    status = "active",
                    search = search.trim().ifBlank { null },
                    page = page,
                    pageSize = 50,
                )
            }.onSuccess { res ->
                val merged = if (reset) res.data else (current.studentSessionOptions + res.data).distinctBy { it.id }
                val totalPages = res.meta?.totalPages ?: 1
                _uiState.update {
                    it.copy(
                        studentSessionOptions = merged,
                        studentSessionPage = page,
                        studentSessionHasMore = page < totalPages && res.data.isNotEmpty(),
                        isStudentSessionLoadingMore = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isStudentSessionLoadingMore = false) }
            }
        }
    }

    fun loadStudents(refreshing: Boolean = false, loadMore: Boolean = false) {
        val scope = refreshScope()
        val s = _uiState.value
        val limit = if (loadMore) (s.studentLimit + 50).coerceAtMost(100) else s.studentLimit

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isStudentsLoading = !refreshing && !loadMore && it.students.isEmpty(),
                    isStudentsRefreshing = refreshing,
                    isStudentsLoadingMore = loadMore,
                    studentsError = null,
                )
            }
            runCatching {
                api.listCollegeStudents(
                    collegeId = scope.collegeId,
                    departmentId = s.studentDeptFilter?.id,
                    sessionId = s.studentSessionFilter?.id,
                    q = s.studentSearchQuery.trim().ifBlank { null },
                    limit = limit,
                )
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        students = res.data,
                        studentLimit = limit,
                        studentsHasMore = res.data.size >= limit && limit < 100,
                        isStudentsLoading = false,
                        isStudentsRefreshing = false,
                        isStudentsLoadingMore = false,
                    )
                }
            }.onFailure { err ->
                val msg = ApiErrorMapper.fromThrowable(err).message
                _uiState.update {
                    it.copy(
                        isStudentsLoading = false,
                        isStudentsRefreshing = false,
                        isStudentsLoadingMore = false,
                        studentsError = if (it.students.isEmpty()) msg else null,
                        snackbarMessage = if (it.students.isNotEmpty()) msg else it.snackbarMessage,
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. College Teachers Directory
    // -------------------------------------------------------------------------
    fun onTeacherSearchChange(query: String) {
        _uiState.update { it.copy(teacherSearchQuery = query, teacherLimit = 50) }
        teacherSearchJob?.cancel()
        teacherSearchJob = viewModelScope.launch {
            delay(300)
            loadTeachers()
        }
    }

    fun setTeacherDeptFilter(dept: EntityRef?) {
        _uiState.update { it.copy(teacherDeptFilter = dept, teacherLimit = 50) }
        loadTeachers()
    }

    fun loadTeachers(refreshing: Boolean = false, loadMore: Boolean = false) {
        val scope = refreshScope()
        val s = _uiState.value
        val limit = if (loadMore) (s.teacherLimit + 50).coerceAtMost(100) else s.teacherLimit

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTeachersLoading = !refreshing && !loadMore && it.teachers.isEmpty(),
                    isTeachersRefreshing = refreshing,
                    isTeachersLoadingMore = loadMore,
                    teachersError = null,
                )
            }
            runCatching {
                api.listCollegeTeachers(
                    collegeId = scope.collegeId,
                    departmentId = s.teacherDeptFilter?.id,
                    q = s.teacherSearchQuery.trim().ifBlank { null },
                    limit = limit,
                )
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        teachers = res.data,
                        teacherLimit = limit,
                        teachersHasMore = res.data.size >= limit && limit < 100,
                        isTeachersLoading = false,
                        isTeachersRefreshing = false,
                        isTeachersLoadingMore = false,
                    )
                }
            }.onFailure { err ->
                val msg = ApiErrorMapper.fromThrowable(err).message
                _uiState.update {
                    it.copy(
                        isTeachersLoading = false,
                        isTeachersRefreshing = false,
                        isTeachersLoadingMore = false,
                        teachersError = if (it.teachers.isEmpty()) msg else null,
                        snackbarMessage = if (it.teachers.isNotEmpty()) msg else it.snackbarMessage,
                    )
                }
            }
        }
    }

    fun updateTeacherDepartments(profileId: String, departmentIds: List<String>) {
        if (departmentIds.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Select at least one department") }
            return
        }
        mutateAndRefresh(
            action = { api.assignTeacherDepartments(profileId, AssignTeacherDepartmentsRequest(departmentIds)) },
            fallbackMessage = "Teacher departments updated",
            onDone = { loadTeachers(refreshing = true) },
        )
    }

    // -------------------------------------------------------------------------
    // 5. College Reports
    // -------------------------------------------------------------------------
    fun setReportStatus(status: String) {
        if (_uiState.value.reportStatusFilter == status) return
        _uiState.update { it.copy(reportStatusFilter = status) }
        loadReports(reset = true)
    }

    fun loadReports(reset: Boolean = true, refreshing: Boolean = false) {
        val current = _uiState.value
        val nextPage = if (reset) 1 else current.reportsPage + 1
        if (!reset && (current.isReportsLoadingMore || !current.reportsHasMore)) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isReportsLoading = reset && !refreshing,
                    isReportsRefreshing = refreshing,
                    isReportsLoadingMore = !reset,
                    reportsError = if (reset) null else it.reportsError,
                    reportsPaginationError = if (!reset) null else it.reportsPaginationError,
                )
            }
            runCatching { api.listReports(status = current.reportStatusFilter, page = nextPage, pageSize = 20) }
                .onSuccess { res ->
                    val merged = if (reset) res.data else (current.reports + res.data).distinctBy { it.id }
                    val totalPages = res.meta?.totalPages ?: 1
                    _uiState.update {
                        it.copy(
                            reports = merged,
                            reportsPage = nextPage,
                            reportsTotal = res.meta?.total ?: merged.size,
                            reportsHasMore = nextPage < totalPages && res.data.isNotEmpty(),
                            isReportsLoading = false,
                            isReportsRefreshing = false,
                            isReportsLoadingMore = false,
                        )
                    }
                }
                .onFailure { err ->
                    val msg = ApiErrorMapper.fromThrowable(err).message
                    _uiState.update {
                        it.copy(
                            isReportsLoading = false,
                            isReportsRefreshing = false,
                            isReportsLoadingMore = false,
                            reportsError = if (reset && it.reports.isEmpty()) msg else null,
                            reportsPaginationError = if (!reset) msg else null,
                        )
                    }
                }
        }
    }

    fun openReportDecisionDialog(report: ReportItem, action: ReportDecisionAction) {
        _uiState.update {
            it.copy(
                reportDecisionPrompt = ReportDecisionPrompt(
                    reportId = report.id,
                    resourceTitle = report.resource?.title ?: "Resource #${report.resourceId.take(8)}",
                    action = action,
                ),
                reportDecisionNote = "",
                isReportDecisionSubmitting = false,
                reportDecisionError = null,
            )
        }
    }

    fun onReportDecisionNoteChange(value: String) {
        _uiState.update {
            it.copy(
                reportDecisionNote = value.take(500),
                reportDecisionError = null,
            )
        }
    }

    fun dismissReportDecisionDialog() {
        if (_uiState.value.isReportDecisionSubmitting) return
        _uiState.update {
            it.copy(
                reportDecisionPrompt = null,
                reportDecisionNote = "",
                reportDecisionError = null,
            )
        }
    }

    fun confirmReportDecision() {
        val current = _uiState.value
        if (current.isReportDecisionSubmitting) return
        val prompt = current.reportDecisionPrompt ?: return
        val validationError = validateReportDecisionNote(current.reportDecisionNote)
        if (validationError != null) {
            _uiState.update { it.copy(reportDecisionError = validationError) }
            return
        }

        val trimmedNote = current.reportDecisionNote.trim()
        viewModelScope.launch {
            _uiState.update { it.copy(isReportDecisionSubmitting = true, reportDecisionError = null) }
            val result = submitReportDecision(api, prompt, trimmedNote)
            result
                .onSuccess { res ->
                    val fallback = if (prompt.action == ReportDecisionAction.RESOLVE) {
                        "Report resolved"
                    } else {
                        "Report dismissed"
                    }
                    _uiState.update {
                        it.copy(
                            isReportDecisionSubmitting = false,
                            reportDecisionPrompt = null,
                            reportDecisionNote = "",
                            reportDecisionError = null,
                            snackbarMessage = res.message.ifBlank { fallback },
                        )
                    }
                    _mutationEvents.tryEmit(Unit)
                    loadReports(reset = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isReportDecisionSubmitting = false,
                            reportDecisionError = ApiErrorMapper.fromThrowable(err).message,
                        )
                    }
                }
        }
    }

    fun resolveReport(id: String, note: String) {
        val trimmed = note.trim()
        if (validateReportDecisionNote(trimmed) != null) return
        mutateAndRefresh(
            action = { api.resolveReport(id, ReportDecisionRequest(note = trimmed)) },
            fallbackMessage = "Report resolved",
            onDone = { loadReports(reset = true) },
        )
    }

    fun dismissReport(id: String, note: String) {
        val trimmed = note.trim()
        if (validateReportDecisionNote(trimmed) != null) return
        mutateAndRefresh(
            action = { api.dismissReport(id, ReportDecisionRequest(note = trimmed)) },
            fallbackMessage = "Report dismissed",
            onDone = { loadReports(reset = true) },
        )
    }

    // -------------------------------------------------------------------------
    // 6. Deletion Requests
    // -------------------------------------------------------------------------
    fun setDeletionStatus(status: String) {
        if (_uiState.value.deletionStatusFilter == status) return
        _uiState.update { it.copy(deletionStatusFilter = status) }
        loadDeletions(reset = true)
    }

    fun loadDeletions(reset: Boolean = true, refreshing: Boolean = false) {
        val current = _uiState.value
        val nextPage = if (reset) 1 else current.deletionsPage + 1
        if (!reset && (current.isDeletionsLoadingMore || !current.deletionsHasMore)) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDeletionsLoading = reset && !refreshing,
                    isDeletionsRefreshing = refreshing,
                    isDeletionsLoadingMore = !reset,
                    deletionsError = if (reset) null else it.deletionsError,
                    deletionsPaginationError = if (!reset) null else it.deletionsPaginationError,
                )
            }
            runCatching { api.listDeletionRequests(status = current.deletionStatusFilter, page = nextPage, pageSize = 20) }
                .onSuccess { res ->
                    val merged = if (reset) res.data else (current.deletions + res.data).distinctBy { it.id }
                    val totalPages = res.meta?.totalPages ?: 1
                    _uiState.update {
                        it.copy(
                            deletions = merged,
                            deletionsPage = nextPage,
                            deletionsTotal = res.meta?.total ?: merged.size,
                            deletionsHasMore = nextPage < totalPages && res.data.isNotEmpty(),
                            isDeletionsLoading = false,
                            isDeletionsRefreshing = false,
                            isDeletionsLoadingMore = false,
                        )
                    }
                }
                .onFailure { err ->
                    val msg = ApiErrorMapper.fromThrowable(err).message
                    _uiState.update {
                        it.copy(
                            isDeletionsLoading = false,
                            isDeletionsRefreshing = false,
                            isDeletionsLoadingMore = false,
                            deletionsError = if (reset && it.deletions.isEmpty()) msg else null,
                            deletionsPaginationError = if (!reset) msg else null,
                        )
                    }
                }
        }
    }

    fun approveDeletion(id: String) = mutateAndRefresh(
        action = { api.approveDeletionRequest(id) },
        fallbackMessage = "Deletion request approved",
        onDone = { loadDeletions(reset = true) },
    )

    fun denyDeletion(id: String, reason: String) = mutateAndRefresh(
        action = { api.denyDeletionRequest(id, ReasonRequest(reason)) },
        fallbackMessage = "Deletion request denied",
        onDone = { loadDeletions(reset = true) },
    )

    // -------------------------------------------------------------------------
    // 7. CR Escalations
    // -------------------------------------------------------------------------
    fun setEscalationStatus(status: String) {
        if (_uiState.value.escalationStatusFilter == status) return
        _uiState.update { it.copy(escalationStatusFilter = status) }
        loadEscalations(reset = true)
    }

    fun loadEscalations(reset: Boolean = true, refreshing: Boolean = false) {
        val current = _uiState.value
        val nextPage = if (reset) 1 else current.escalationsPage + 1
        if (!reset && (current.isEscalationsLoadingMore || !current.escalationsHasMore)) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isEscalationsLoading = reset && !refreshing,
                    isEscalationsRefreshing = refreshing,
                    isEscalationsLoadingMore = !reset,
                    escalationsError = if (reset) null else it.escalationsError,
                    escalationsPaginationError = if (!reset) null else it.escalationsPaginationError,
                )
            }
            runCatching { api.listEscalations(status = current.escalationStatusFilter, page = nextPage, pageSize = 20) }
                .onSuccess { res ->
                    val merged = if (reset) res.data else (current.escalations + res.data).distinctBy { it.id }
                    val totalPages = res.meta?.totalPages ?: 1
                    _uiState.update {
                        it.copy(
                            escalations = merged,
                            escalationsPage = nextPage,
                            escalationsTotal = res.meta?.total ?: merged.size,
                            escalationsHasMore = nextPage < totalPages && res.data.isNotEmpty(),
                            isEscalationsLoading = false,
                            isEscalationsRefreshing = false,
                            isEscalationsLoadingMore = false,
                        )
                    }
                }
                .onFailure { err ->
                    val msg = ApiErrorMapper.fromThrowable(err).message
                    _uiState.update {
                        it.copy(
                            isEscalationsLoading = false,
                            isEscalationsRefreshing = false,
                            isEscalationsLoadingMore = false,
                            escalationsError = if (reset && it.escalations.isEmpty()) msg else null,
                            escalationsPaginationError = if (!reset) msg else null,
                        )
                    }
                }
        }
    }

    fun decideEscalation(id: String, decision: String) = mutateAndRefresh(
        action = { api.decideEscalation(id, DecideEscalationRequest(decision = decision)) },
        fallbackMessage = "Escalation resolved",
        onDone = { loadEscalations(reset = true) },
    )

    private fun mutateAndRefresh(
        action: suspend () -> com.notekoi.core.model.ApiEnvelope<*>,
        fallbackMessage: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            runCatching { action() }
                .onSuccess { res ->
                    _uiState.update { it.copy(snackbarMessage = res.message.ifBlank { fallbackMessage }) }
                    _mutationEvents.tryEmit(Unit)
                    onDone()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(snackbarMessage = ApiErrorMapper.fromThrowable(err).message) }
                }
        }
    }
}
