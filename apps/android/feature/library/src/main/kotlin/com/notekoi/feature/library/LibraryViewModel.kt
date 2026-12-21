package com.notekoi.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notekoi.core.auth.SessionManager
import com.notekoi.core.auth.SessionState
import com.notekoi.core.model.CategoryItem
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.PageMeta
import com.notekoi.core.model.ResourceListItem
import com.notekoi.core.model.ResourceType
import com.notekoi.core.model.SemesterCourseItem
import com.notekoi.core.model.SemesterDetailResponse
import com.notekoi.core.model.UploaderType
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.model.UserType
import com.notekoi.core.network.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryRoleMode {
    GUEST,
    STUDENT,
    TEACHER,
    ADMIN,
}

enum class TeacherLibrarySubTab {
    MY_COURSES,
    PLATFORM,
}

enum class LibraryScope(val label: String) {
    MY_SESSION("My Session"),
    MY_COLLEGE("My College"),
    PLATFORM("Platform"),
}

data class PaginatedMergeResult<T>(
    val items: List<T>,
    val page: Int,
    val totalPages: Int,
    val hasMore: Boolean,
)

fun <T> mergePaginatedPage(
    existing: List<T>,
    incoming: List<T>,
    requestedPage: Int,
    pageSize: Int,
    meta: PageMeta?,
    idSelector: (T) -> String,
): PaginatedMergeResult<T> {
    val merged = if (requestedPage <= 1) {
        incoming.distinctBy(idSelector)
    } else {
        val seen = existing.mapTo(HashSet()) { idSelector(it) }
        val appended = incoming.filter { seen.add(idSelector(it)) }
        existing + appended
    }
    val resolvedPage = meta?.page ?: requestedPage
    val resolvedTotalPages = meta?.totalPages ?: if (incoming.size >= pageSize) resolvedPage + 1 else resolvedPage
    val hasMore = if (meta?.totalPages != null) {
        resolvedPage < (meta.totalPages ?: resolvedPage)
    } else {
        incoming.size >= pageSize
    }
    return PaginatedMergeResult(
        items = merged,
        page = resolvedPage,
        totalPages = resolvedTotalPages,
        hasMore = hasMore,
    )
}

data class LibraryUiState(
    val roleMode: LibraryRoleMode = LibraryRoleMode.STUDENT,
    val isCr: Boolean = false,
    val isPlatformAdmin: Boolean = false,
    val userCollegeId: String? = null,
    val userSessionId: String? = null,
    val studentScope: LibraryScope = LibraryScope.MY_SESSION,
    val teacherSubTab: TeacherLibrarySubTab = TeacherLibrarySubTab.MY_COURSES,
    val keyword: String = "",
    val selectedType: ResourceType? = null,
    val sort: String = "newest",
    val selectedCollege: EntityRef? = null,
    val selectedDepartment: EntityRef? = null,
    val selectedSessionFilter: EntityRef? = null,
    val selectedCourseFilter: EntityRef? = null,
    val colleges: List<EntityRef> = emptyList(),
    val departments: List<EntityRef> = emptyList(),
    val sessions: List<EntityRef> = emptyList(),
    val filterCourses: List<EntityRef> = emptyList(),
    val isLookupLoading: Boolean = false,
    val items: List<ResourceListItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val paginationError: String? = null,
    val isRefreshing: Boolean = false,
    val semesters: List<SemesterItem> = emptyList(),
    val selectedSemesterNumber: Int = 1,
    val selectedSemesterDetail: SemesterDetailResponse? = null,
    val selectedCourse: SemesterCourseItem? = null,
    val selectedCategory: CategoryItem? = null,
    val teacherCourses: List<SemesterCourseItem> = emptyList(),
    val catalogCoursesForTeacher: List<SemesterCourseItem> = emptyList(),
    val isFilterSheetVisible: Boolean = false,
    val isManageCategoriesVisible: Boolean = false,
    val isTeacherCourseLinkerVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isActionLoading: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val api: NoteKoiApi,
    private val sessionManager: SessionManager,
) : ViewModel() {

    val session: StateFlow<SessionState> = sessionManager.state

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val keywordQuery = MutableStateFlow("")

    companion object {
        const val PAGE_SIZE = 20
    }

    private var lastObservedUserId: String? = null
    private var hasObservedSession = false

    init {
        sessionManager.state
            .onEach { sessionState ->
                val user = (sessionState as? SessionState.Authenticated)?.user
                val userId = user?.id
                val isCr = user?.roles?.any { it.role == UserRoleType.CR || it.role == UserRoleType.CO_CR } == true
                val isSubAdmin = user?.roles?.any { it.role == UserRoleType.SUB_ADMIN } == true
                val isPlatformAdmin = user?.type == UserType.PLATFORM_ADMIN ||
                    user?.roles?.any { it.role == UserRoleType.PLATFORM_ADMIN } == true

                val roleMode = when {
                    user == null -> LibraryRoleMode.GUEST
                    user.type == UserType.TEACHER -> LibraryRoleMode.TEACHER
                    isSubAdmin || isPlatformAdmin -> LibraryRoleMode.ADMIN
                    else -> LibraryRoleMode.STUDENT
                }

                val previousRoleMode = _uiState.value.roleMode
                val userChanged = hasObservedSession && lastObservedUserId != userId
                hasObservedSession = true
                lastObservedUserId = userId

                if (userChanged) {
                    keywordQuery.value = ""
                    _uiState.update {
                        LibraryUiState(
                            roleMode = roleMode,
                            isCr = isCr,
                            isPlatformAdmin = isPlatformAdmin,
                            userCollegeId = user?.profile?.college?.id,
                            userSessionId = user?.profile?.session?.id,
                        )
                    }
                    loadInitialData(roleMode)
                } else {
                    _uiState.update {
                        it.copy(
                            roleMode = roleMode,
                            isCr = isCr,
                            isPlatformAdmin = isPlatformAdmin,
                            userCollegeId = user?.profile?.college?.id,
                            userSessionId = user?.profile?.session?.id,
                        )
                    }

                    if (previousRoleMode != roleMode || (roleMode == LibraryRoleMode.GUEST && _uiState.value.items.isEmpty())) {
                        loadInitialData(roleMode)
                    }
                }
            }
            .launchIn(viewModelScope)

        keywordQuery
            .debounce(300)
            .distinctUntilChanged()
            .onEach {
                val current = _uiState.value
                when {
                    current.selectedCourse != null -> {
                        loadCourseResources(current.selectedCourse, current.selectedCategory, page = 1)
                    }
                    current.roleMode == LibraryRoleMode.TEACHER && current.teacherSubTab == TeacherLibrarySubTab.PLATFORM -> {
                        loadTeacherPlatform(page = 1)
                    }
                    current.roleMode == LibraryRoleMode.STUDENT &&
                        current.studentScope == LibraryScope.MY_SESSION &&
                        current.selectedSemesterNumber != 0 &&
                        current.keyword.isBlank() -> {
                        if (current.selectedSemesterDetail == null) {
                            loadSemesters()
                        }
                    }
                    else -> {
                        loadResources(page = 1)
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    private fun loadInitialData(roleMode: LibraryRoleMode) {
        when (roleMode) {
            LibraryRoleMode.GUEST, LibraryRoleMode.ADMIN -> loadResources(page = 1)
            LibraryRoleMode.STUDENT -> {
                if (_uiState.value.studentScope == LibraryScope.MY_SESSION) {
                    loadSemesters()
                } else {
                    loadResources(page = 1)
                }
            }
            LibraryRoleMode.TEACHER -> loadTeacherCourses()
        }
    }

    fun onKeywordChange(value: String) {
        _uiState.update { it.copy(keyword = value) }
        keywordQuery.value = value
    }

    fun setStudentScope(scope: LibraryScope) {
        if (_uiState.value.studentScope == scope && _uiState.value.selectedCourse == null) return
        _uiState.update {
            it.copy(
                studentScope = scope,
                selectedCourse = null,
                selectedCategory = null,
                selectedCollege = if (scope == LibraryScope.MY_COLLEGE) null else it.selectedCollege,
                selectedDepartment = null,
                selectedSessionFilter = null,
                selectedCourseFilter = null,
                items = emptyList(),
                errorMessage = null,
                paginationError = null,
                page = 1,
                totalPages = 1,
                hasMore = false,
            )
        }
        if (scope != LibraryScope.MY_SESSION) {
            loadFilterLookups()
        }
        when (scope) {
            LibraryScope.MY_SESSION -> {
                val current = _uiState.value
                if (current.selectedSemesterNumber == 0 || current.keyword.isNotBlank()) {
                    loadResources(page = 1)
                } else {
                    loadSemesters()
                }
            }
            LibraryScope.MY_COLLEGE, LibraryScope.PLATFORM -> loadResources(page = 1)
        }
    }

    fun setTeacherSubTab(tab: TeacherLibrarySubTab) {
        _uiState.update {
            it.copy(
                teacherSubTab = tab,
                selectedCourse = null,
                selectedCategory = null,
                errorMessage = null,
                paginationError = null,
                page = 1,
                hasMore = false,
            )
        }
        if (tab == TeacherLibrarySubTab.MY_COURSES) {
            loadTeacherCourses()
        } else {
            loadTeacherPlatform(page = 1)
        }
    }

    fun selectSemester(number: Int) {
        _uiState.update {
            it.copy(
                selectedSemesterNumber = number,
                selectedCourse = null,
                errorMessage = null,
                paginationError = null,
                page = 1,
                hasMore = false,
            )
        }
        if (number == 0) {
            loadResources(page = 1)
        } else {
            val sem = _uiState.value.semesters.find { it.number == number }
            if (sem != null) {
                loadSemesterDetail(sem.id)
            } else {
                loadSemesters()
            }
        }
    }

    fun selectCourse(course: SemesterCourseItem?) {
        _uiState.update {
            it.copy(
                selectedCourse = course,
                selectedCategory = null,
                items = emptyList(),
                page = 1,
                totalPages = 1,
                hasMore = false,
                paginationError = null,
            )
        }
        if (course != null) {
            loadCourseResources(course, null, page = 1)
        }
    }

    fun selectCategory(category: CategoryItem?) {
        val course = _uiState.value.selectedCourse ?: return
        _uiState.update {
            it.copy(
                selectedCategory = category,
                page = 1,
                hasMore = false,
                paginationError = null,
            )
        }
        loadCourseResources(course, category, page = 1)
    }

    fun backToCourses() {
        _uiState.update {
            it.copy(
                selectedCourse = null,
                selectedCategory = null,
                items = emptyList(),
                page = 1,
                hasMore = false,
                paginationError = null,
            )
        }
        if (_uiState.value.selectedSemesterNumber == 0) {
            loadResources(page = 1)
        }
    }

    fun setFilterSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(isFilterSheetVisible = visible) }
        if (visible) {
            loadFilterLookups()
        }
    }

    private fun effectiveCollegeFilterId(state: LibraryUiState = _uiState.value): String? =
        if (state.roleMode == LibraryRoleMode.STUDENT && state.studentScope == LibraryScope.MY_COLLEGE) {
            state.userCollegeId
        } else {
            state.selectedCollege?.id
        }

    private fun loadFilterLookups() {
        val snapshot = _uiState.value
        val colId = effectiveCollegeFilterId(snapshot)
        val deptId = snapshot.selectedDepartment?.id
        viewModelScope.launch {
            _uiState.update { it.copy(isLookupLoading = true) }
            coroutineScope {
                val collegesDeferred = async { runCatching { api.listColleges().data }.getOrDefault(emptyList()) }
                val deptsDeferred = async {
                    runCatching {
                        if (colId != null) api.listCollegeDepartments(colId).data else api.listDepartments().data
                    }.getOrDefault(emptyList())
                }
                val sessionsDeferred = async {
                    runCatching {
                        api.listSessions(departmentId = deptId, status = "active", pageSize = 100).data
                    }.getOrDefault(emptyList())
                }
                val coursesDeferred = async {
                    runCatching { api.listCourses(departmentId = deptId).data }.getOrDefault(emptyList())
                }
                _uiState.update {
                    it.copy(
                        isLookupLoading = false,
                        colleges = collegesDeferred.await(),
                        departments = deptsDeferred.await(),
                        sessions = sessionsDeferred.await(),
                        filterCourses = coursesDeferred.await(),
                    )
                }
            }
        }
    }

    fun selectFilterCollege(college: EntityRef?) {
        _uiState.update {
            it.copy(
                selectedCollege = college,
                selectedDepartment = null,
                selectedSessionFilter = null,
                selectedCourseFilter = null,
            )
        }
        viewModelScope.launch {
            coroutineScope {
                val deptsDeferred = async {
                    runCatching {
                        if (college != null) api.listCollegeDepartments(college.id).data else api.listDepartments().data
                    }.getOrDefault(emptyList())
                }
                val sessionsDeferred = async {
                    runCatching { api.listSessions(status = "active", pageSize = 100).data }.getOrDefault(emptyList())
                }
                val coursesDeferred = async {
                    runCatching { api.listCourses().data }.getOrDefault(emptyList())
                }
                _uiState.update {
                    it.copy(
                        departments = deptsDeferred.await(),
                        sessions = sessionsDeferred.await(),
                        filterCourses = coursesDeferred.await(),
                    )
                }
            }
        }
    }

    fun selectFilterDepartment(department: EntityRef?) {
        _uiState.update {
            it.copy(
                selectedDepartment = department,
                selectedSessionFilter = null,
                selectedCourseFilter = null,
            )
        }
        viewModelScope.launch {
            coroutineScope {
                val sessionsDeferred = async {
                    runCatching {
                        api.listSessions(departmentId = department?.id, status = "active", pageSize = 100).data
                    }.getOrDefault(emptyList())
                }
                val coursesDeferred = async {
                    runCatching { api.listCourses(departmentId = department?.id).data }.getOrDefault(emptyList())
                }
                _uiState.update {
                    it.copy(
                        sessions = sessionsDeferred.await(),
                        filterCourses = coursesDeferred.await(),
                    )
                }
            }
            if (!_uiState.value.isFilterSheetVisible) {
                applyFilters()
            }
        }
    }

    fun selectFilterSession(session: EntityRef?) {
        _uiState.update { it.copy(selectedSessionFilter = session) }
        if (!_uiState.value.isFilterSheetVisible) {
            applyFilters()
        }
    }

    fun selectFilterCourse(course: EntityRef?) {
        _uiState.update { it.copy(selectedCourseFilter = course) }
    }

    fun setFilterType(type: ResourceType?) {
        _uiState.update { it.copy(selectedType = if (it.selectedType == type) null else type) }
        if (!_uiState.value.isFilterSheetVisible) {
            val current = _uiState.value
            when {
                current.selectedCourse != null -> loadCourseResources(current.selectedCourse, current.selectedCategory, page = 1)
                current.roleMode == LibraryRoleMode.TEACHER && current.teacherSubTab == TeacherLibrarySubTab.PLATFORM -> loadTeacherPlatform(page = 1)
                else -> loadResources(page = 1)
            }
        }
    }

    fun setFilterSort(sort: String) {
        _uiState.update { it.copy(sort = sort) }
    }

    fun resetFilters() {
        _uiState.update {
            it.copy(
                keyword = "",
                selectedType = null,
                sort = "newest",
                selectedCollege = null,
                selectedDepartment = null,
                selectedSessionFilter = null,
                selectedCourseFilter = null,
            )
        }
        keywordQuery.value = ""
        loadFilterLookups()
        val current = _uiState.value
        when {
            current.selectedCourse != null -> loadCourseResources(current.selectedCourse, current.selectedCategory, page = 1)
            current.roleMode == LibraryRoleMode.TEACHER && current.teacherSubTab == TeacherLibrarySubTab.PLATFORM -> loadTeacherPlatform(page = 1)
            current.roleMode == LibraryRoleMode.STUDENT && current.studentScope == LibraryScope.MY_SESSION && current.selectedSemesterNumber != 0 -> loadSemesters()
            else -> loadResources(page = 1)
        }
    }

    fun applyFilters() {
        _uiState.update { it.copy(isFilterSheetVisible = false) }
        val current = _uiState.value
        when {
            current.selectedCourse != null -> loadCourseResources(current.selectedCourse, current.selectedCategory, page = 1)
            current.roleMode == LibraryRoleMode.TEACHER && current.teacherSubTab == TeacherLibrarySubTab.PLATFORM -> loadTeacherPlatform(page = 1)
            else -> loadResources(page = 1)
        }
    }

    fun setManageCategoriesVisible(visible: Boolean) {
        _uiState.update { it.copy(isManageCategoriesVisible = visible) }
    }

    fun createCategory(name: String) {
        val course = _uiState.value.selectedCourse ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionLoading = true, actionMessage = null) }
            runCatching { api.createCategory(course.id, CreateCategoryRequest(trimmed)).data }
                .onSuccess { newCat ->
                    val updatedCategories = course.categories + newCat
                    val updatedCourse = course.copy(categories = updatedCategories)
                    _uiState.update {
                        it.copy(
                            isActionLoading = false,
                            selectedCourse = updatedCourse,
                            actionMessage = "Category \"${newCat.name}\" created",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isActionLoading = false, errorMessage = ApiErrorMapper.fromThrowable(err).message) }
                }
        }
    }

    fun renameCategory(categoryId: String, newName: String) {
        val course = _uiState.value.selectedCourse ?: return
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionLoading = true, actionMessage = null) }
            runCatching { api.updateCategory(course.id, categoryId, CreateCategoryRequest(trimmed)).data }
                .onSuccess { updatedCat ->
                    val updatedCategories = course.categories.map { if (it.id == categoryId) updatedCat else it }
                    val updatedCourse = course.copy(categories = updatedCategories)
                    _uiState.update {
                        it.copy(
                            isActionLoading = false,
                            selectedCourse = updatedCourse,
                            selectedCategory = if (it.selectedCategory?.id == categoryId) updatedCat else it.selectedCategory,
                            actionMessage = "Renamed to \"${updatedCat.name}\"",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isActionLoading = false, errorMessage = ApiErrorMapper.fromThrowable(err).message) }
                }
        }
    }

    fun deleteCategory(categoryId: String) {
        val course = _uiState.value.selectedCourse ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionLoading = true, actionMessage = null) }
            runCatching { api.deleteCategory(course.id, categoryId).data }
                .onSuccess {
                    val updatedCategories = course.categories.filter { it.id != categoryId }
                    val updatedCourse = course.copy(categories = updatedCategories)
                    _uiState.update {
                        it.copy(
                            isActionLoading = false,
                            selectedCourse = updatedCourse,
                            selectedCategory = if (it.selectedCategory?.id == categoryId) null else it.selectedCategory,
                            actionMessage = "Category deleted",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isActionLoading = false, errorMessage = ApiErrorMapper.fromThrowable(err).message) }
                }
        }
    }

    fun setTeacherCourseLinkerVisible(visible: Boolean) {
        _uiState.update { it.copy(isTeacherCourseLinkerVisible = visible) }
        if (visible && _uiState.value.catalogCoursesForTeacher.isEmpty()) {
            loadCatalogCoursesForTeacher()
        }
    }

    private fun loadCatalogCoursesForTeacher() {
        viewModelScope.launch {
            runCatching {
                val sems = api.listSemesters().data
                val all = mutableListOf<SemesterCourseItem>()
                sems.forEach { sem ->
                    val detail = api.getSemesterDetail(sem.id).data
                    all.addAll(detail.courses)
                }
                all.distinctBy { it.id }
            }.onSuccess { courses ->
                _uiState.update { it.copy(catalogCoursesForTeacher = courses) }
            }
        }
    }

    fun toggleTeacherCourseLink(course: SemesterCourseItem) {
        val isLinked = _uiState.value.teacherCourses.any { it.id == course.id }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionLoading = true) }
            if (isLinked) {
                runCatching { api.removeTeacherCourse(course.id).data }
                    .onSuccess {
                        _uiState.update { state ->
                            state.copy(
                                isActionLoading = false,
                                teacherCourses = state.teacherCourses.filter { it.id != course.id },
                                actionMessage = "Unlinked from ${course.displayName()}",
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(isActionLoading = false, errorMessage = ApiErrorMapper.fromThrowable(err).message) }
                    }
            } else {
                val user = (sessionManager.state.value as? SessionState.Authenticated)?.user
                val deptId = user?.profile?.departments?.firstOrNull()?.id ?: user?.profile?.department?.id ?: ""
                val semId = _uiState.value.semesters.firstOrNull()?.id ?: ""
                runCatching {
                    api.addTeacherCourse(
                        AddTeacherCourseRequest(
                            semesterId = semId,
                            departmentId = deptId,
                            courseId = course.courseId,
                        )
                    ).data
                }
                    .onSuccess {
                        _uiState.update { state ->
                            state.copy(
                                isActionLoading = false,
                                teacherCourses = state.teacherCourses + course,
                                actionMessage = "Linked to ${course.displayName()}",
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(isActionLoading = false, errorMessage = ApiErrorMapper.fromThrowable(err).message) }
                    }
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun refreshActiveMode() {
        loadActiveMode(isRefresh = true)
    }

    fun loadActiveMode(isRefresh: Boolean = false) {
        val current = _uiState.value
        if (current.selectedCourse != null) {
            loadCourseResources(current.selectedCourse, current.selectedCategory, page = 1, isRefresh = isRefresh)
            return
        }
        when (current.roleMode) {
            LibraryRoleMode.GUEST, LibraryRoleMode.ADMIN -> loadResources(page = 1, isRefresh = isRefresh)
            LibraryRoleMode.STUDENT -> {
                if (current.studentScope != LibraryScope.MY_SESSION || current.selectedSemesterNumber == 0 || current.keyword.isNotEmpty()) {
                    loadResources(page = 1, isRefresh = isRefresh)
                } else {
                    loadSemesters(isRefresh = isRefresh)
                }
            }
            LibraryRoleMode.TEACHER -> {
                if (current.teacherSubTab == TeacherLibrarySubTab.MY_COURSES) loadTeacherCourses(isRefresh = isRefresh)
                else loadTeacherPlatform(page = 1, isRefresh = isRefresh)
            }
        }
    }

    fun loadNextPage() {
        val snapshot = _uiState.value
        if (snapshot.isLoading || snapshot.isLoadingMore || !snapshot.hasMore) return

        val nextPage = snapshot.page + 1
        when {
            snapshot.selectedCourse != null -> {
                loadCourseResources(snapshot.selectedCourse, snapshot.selectedCategory, page = nextPage)
            }
            snapshot.roleMode == LibraryRoleMode.TEACHER && snapshot.teacherSubTab == TeacherLibrarySubTab.PLATFORM -> {
                loadTeacherPlatform(page = nextPage)
            }
            else -> {
                loadResources(page = nextPage)
            }
        }
    }

    fun loadResources(page: Int = 1, isRefresh: Boolean = false) {
        val snapshot = _uiState.value
        val scopedCollegeId: String?
        val scopedDepartmentId: String?
        val scopedSessionId: String?
        val scopedAudience: String?

        when (snapshot.roleMode) {
            LibraryRoleMode.STUDENT -> when (snapshot.studentScope) {
                LibraryScope.MY_SESSION -> {
                    scopedCollegeId = snapshot.userCollegeId
                    scopedDepartmentId = snapshot.selectedDepartment?.id
                    scopedSessionId = snapshot.userSessionId
                    scopedAudience = null
                }
                LibraryScope.MY_COLLEGE -> {
                    scopedCollegeId = snapshot.userCollegeId
                    scopedDepartmentId = snapshot.selectedDepartment?.id
                    scopedSessionId = snapshot.selectedSessionFilter?.id
                    scopedAudience = null
                }
                LibraryScope.PLATFORM -> {
                    scopedCollegeId = snapshot.selectedCollege?.id
                    scopedDepartmentId = snapshot.selectedDepartment?.id
                    scopedSessionId = snapshot.selectedSessionFilter?.id
                    scopedAudience = "PLATFORM"
                }
            }
            LibraryRoleMode.GUEST, LibraryRoleMode.ADMIN -> {
                scopedCollegeId = snapshot.selectedCollege?.id
                scopedDepartmentId = snapshot.selectedDepartment?.id
                scopedSessionId = snapshot.selectedSessionFilter?.id
                scopedAudience = "PLATFORM"
            }
            LibraryRoleMode.TEACHER -> {
                scopedCollegeId = snapshot.selectedCollege?.id
                scopedDepartmentId = snapshot.selectedDepartment?.id
                scopedSessionId = snapshot.selectedSessionFilter?.id
                scopedAudience = "PLATFORM"
            }
        }

        viewModelScope.launch {
            _uiState.update {
                when {
                    isRefresh -> it.copy(isRefreshing = true, errorMessage = null, paginationError = null)
                    page <= 1 -> it.copy(isLoading = true, errorMessage = null, paginationError = null)
                    else -> it.copy(isLoadingMore = true, paginationError = null)
                }
            }
            runCatching {
                api.listResources(
                    keyword = snapshot.keyword.trim().takeIf { it.isNotEmpty() },
                    collegeId = scopedCollegeId,
                    departmentId = scopedDepartmentId,
                    sessionId = scopedSessionId,
                    courseId = snapshot.selectedCourseFilter?.id,
                    resourceType = snapshot.selectedType?.name,
                    audience = scopedAudience,
                    sort = snapshot.sort,
                    page = page,
                    pageSize = PAGE_SIZE,
                )
            }
                .onSuccess { envelope ->
                    _uiState.update { state ->
                        val merged = mergePaginatedPage(
                            existing = state.items,
                            incoming = envelope.data,
                            requestedPage = page,
                            pageSize = PAGE_SIZE,
                            meta = envelope.meta,
                            idSelector = { it.id },
                        )
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            items = merged.items,
                            page = merged.page,
                            totalPages = merged.totalPages,
                            hasMore = merged.hasMore,
                            paginationError = null,
                        )
                    }
                }
                .onFailure { err ->
                    val message = ApiErrorMapper.fromThrowable(err).message
                    _uiState.update { state ->
                        if (page <= 1) {
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = message,
                            )
                        } else {
                            state.copy(
                                isLoadingMore = false,
                                paginationError = message,
                            )
                        }
                    }
                }
        }
    }

    private fun loadSemesters(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true, errorMessage = null)
                else it.copy(isLoading = true, errorMessage = null)
            }
            runCatching { api.listSemesters().data }
                .onSuccess { list ->
                    _uiState.update { it.copy(semesters = list) }
                    val currentNum = _uiState.value.selectedSemesterNumber
                    val semToLoad = list.find { it.number == currentNum } ?: list.firstOrNull()
                    if (semToLoad != null) {
                        _uiState.update { it.copy(selectedSemesterNumber = semToLoad.number) }
                        loadSemesterDetail(semToLoad.id, isRefresh = isRefresh)
                    } else {
                        _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = ApiErrorMapper.fromThrowable(err).message,
                        )
                    }
                }
        }
    }

    private fun loadSemesterDetail(semesterId: String, isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true, errorMessage = null)
                else it.copy(isLoading = true, errorMessage = null)
            }
            runCatching { api.getSemesterDetail(semesterId).data }
                .onSuccess { detail ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            selectedSemesterDetail = detail,
                            selectedCourse = null,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = ApiErrorMapper.fromThrowable(err).message,
                        )
                    }
                }
        }
    }

    private fun loadCourseResources(
        course: SemesterCourseItem,
        category: CategoryItem?,
        page: Int = 1,
        isRefresh: Boolean = false,
    ) {
        viewModelScope.launch {
            _uiState.update {
                when {
                    isRefresh -> it.copy(isRefreshing = true, errorMessage = null, paginationError = null)
                    page <= 1 -> it.copy(isLoading = true, errorMessage = null, paginationError = null)
                    else -> it.copy(isLoadingMore = true, paginationError = null)
                }
            }
            val snapshot = _uiState.value
            val scopedSessionId = if (snapshot.roleMode == LibraryRoleMode.STUDENT && snapshot.studentScope == LibraryScope.MY_SESSION) {
                snapshot.userSessionId
            } else {
                snapshot.selectedSessionFilter?.id
            }
            runCatching {
                api.listResources(
                    semesterCourseId = course.id,
                    categoryId = if (category?.isSystem == false) category.id else null,
                    sessionId = scopedSessionId,
                    keyword = snapshot.keyword.trim().takeIf { it.isNotEmpty() },
                    resourceType = snapshot.selectedType?.name,
                    sort = snapshot.sort,
                    page = page,
                    pageSize = PAGE_SIZE,
                )
            }
                .onSuccess { envelope ->
                    val filteredIncoming = if (category != null && category.id == null && category.isSystem) {
                        envelope.data.filter { it.uploaderType == UploaderType.TEACHER }
                    } else {
                        envelope.data
                    }
                    _uiState.update { state ->
                        val merged = mergePaginatedPage(
                            existing = state.items,
                            incoming = filteredIncoming,
                            requestedPage = page,
                            pageSize = PAGE_SIZE,
                            meta = envelope.meta,
                            idSelector = { it.id },
                        )
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            items = merged.items,
                            page = merged.page,
                            totalPages = merged.totalPages,
                            hasMore = merged.hasMore,
                            paginationError = null,
                        )
                    }
                }
                .onFailure { err ->
                    val message = ApiErrorMapper.fromThrowable(err).message
                    _uiState.update { state ->
                        if (page <= 1) {
                            state.copy(isLoading = false, isRefreshing = false, errorMessage = message)
                        } else {
                            state.copy(isLoadingMore = false, paginationError = message)
                        }
                    }
                }
        }
    }

    private fun loadTeacherCourses(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true, errorMessage = null)
                else it.copy(isLoading = true, errorMessage = null)
            }
            runCatching { api.listTeacherCourses().data }
                .onSuccess { list -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, teacherCourses = list) } }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = ApiErrorMapper.fromThrowable(err).message,
                        )
                    }
                }
        }
    }

    private fun loadTeacherPlatform(page: Int = 1, isRefresh: Boolean = false) {
        val snapshot = _uiState.value
        val keyword = snapshot.keyword.trim().takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            _uiState.update {
                when {
                    isRefresh -> it.copy(isRefreshing = true, errorMessage = null, paginationError = null)
                    page <= 1 -> it.copy(isLoading = true, errorMessage = null, paginationError = null)
                    else -> it.copy(isLoadingMore = true, paginationError = null)
                }
            }
            runCatching {
                api.listResources(
                    keyword = keyword,
                    collegeId = snapshot.selectedCollege?.id,
                    departmentId = snapshot.selectedDepartment?.id,
                    sessionId = snapshot.selectedSessionFilter?.id,
                    courseId = snapshot.selectedCourseFilter?.id,
                    resourceType = snapshot.selectedType?.name,
                    audience = "PLATFORM",
                    sort = snapshot.sort,
                    page = page,
                    pageSize = PAGE_SIZE,
                )
            }
                .onSuccess { envelope ->
                    _uiState.update { state ->
                        val merged = mergePaginatedPage(
                            existing = state.items,
                            incoming = envelope.data,
                            requestedPage = page,
                            pageSize = PAGE_SIZE,
                            meta = envelope.meta,
                            idSelector = { it.id },
                        )
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            items = merged.items,
                            page = merged.page,
                            totalPages = merged.totalPages,
                            hasMore = merged.hasMore,
                            paginationError = null,
                        )
                    }
                }
                .onFailure { err ->
                    val message = ApiErrorMapper.fromThrowable(err).message
                    _uiState.update { state ->
                        if (page <= 1) {
                            state.copy(isLoading = false, isRefreshing = false, errorMessage = message)
                        } else {
                            state.copy(isLoadingMore = false, paginationError = message)
                        }
                    }
                }
        }
    }
}
