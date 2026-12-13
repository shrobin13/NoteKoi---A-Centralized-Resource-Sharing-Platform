package com.notekoi.feature.myspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notekoi.core.auth.SessionManager
import com.notekoi.core.auth.SessionState
import com.notekoi.core.database.DownloadedFileDao
import com.notekoi.core.database.DownloadedFileEntity
import com.notekoi.core.model.DismissPromotionRequestBody
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.FolderItem
import com.notekoi.core.model.PageMeta
import com.notekoi.core.model.PromotionRequestItem
import com.notekoi.core.model.ResourceListItem
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.model.UserType
import com.notekoi.core.network.ApiErrorMapper
import com.notekoi.core.network.CreateFolderRequest
import com.notekoi.core.network.EditResourceRequest
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.network.ShareResourcesRequest
import com.notekoi.core.network.UpdateFolderRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import javax.inject.Inject

data class MySpaceUiState(
    val uploads: List<ResourceListItem> = emptyList(),
    val uploadsPage: Int = 1,
    val uploadsTotalPages: Int = 1,
    val uploadsHasMore: Boolean = false,
    val isLoadingMoreUploads: Boolean = false,
    val uploadsPaginationError: String? = null,
    val isRefreshing: Boolean = false,
    val folders: List<FolderItem> = emptyList(),
    val flatFolders: List<FolderItem> = emptyList(),
    val folderPaths: Map<String, String> = emptyMap(),
    val activeFolderId: String? = null,
    val activeFolderResources: List<ResourceListItem> = emptyList(),
    val isLoadingFolderResources: Boolean = false,
    val folderResourcesError: String? = null,
    val currentCollegeId: String? = null,
    val searchQuery: String = "",
    val sortOption: String = "newest",
    val selectedStatusFilter: String = "All", // "All", "APPROVED", "PENDING", "IN_REVIEW", "REJECTED"
    val selectedAudienceFilter: String? = null,
    val selectedResourceTypeFilter: String? = null,
    val isFilterSheetOpen: Boolean = false,
    val isTeacher: Boolean = false,
    val isPlatformAdmin: Boolean = false,
    val teacherBulkMode: Boolean = false,
    val selectedUploadIds: Set<String> = emptySet(),
    val isBulkShareSheetOpen: Boolean = false,
    val isPromotionSheetOpen: Boolean = false,
    val pendingPromotionRequests: List<PromotionRequestItem> = emptyList(),
    val isFolderPickerOpen: Boolean = false,
    val movingResourceId: String? = null,
    val isNewFolderDialogOpen: Boolean = false,
    val editingFolder: FolderItem? = null,
    val deletingFolderId: String? = null,
    val availableSessions: List<EntityRef> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
) {
    val canUsePersonalFolders: Boolean
        get() = isTeacher || isPlatformAdmin
}

fun flattenFolderTree(nodes: List<FolderItem>): List<FolderItem> {
    val result = mutableListOf<FolderItem>()
    val seen = HashSet<String>()
    fun walk(list: List<FolderItem>) {
        list.forEach { folder ->
            if (seen.add(folder.id)) {
                result.add(folder)
            }
            if (folder.children.isNotEmpty()) {
                walk(folder.children)
            }
        }
    }
    walk(nodes)
    return result
}

fun buildFolderPathMap(flatFolders: List<FolderItem>): Map<String, String> {
    val byId = flatFolders.associateBy { it.id }
    val paths = mutableMapOf<String, String>()
    flatFolders.forEach { folder ->
        val chain = mutableListOf<String>()
        var cursor: FolderItem? = folder
        val visited = HashSet<String>()
        while (cursor != null && visited.add(cursor.id)) {
            chain.add(cursor.name)
            cursor = cursor.parentId?.let { byId[it] }
        }
        paths[folder.id] = chain.asReversed().joinToString(" / ")
    }
    return paths
}

fun folderBreadcrumbTrail(activeFolderId: String?, flatFolders: List<FolderItem>): List<FolderItem> {
    if (activeFolderId == null) return emptyList()
    val byId = flatFolders.associateBy { it.id }
    val trail = mutableListOf<FolderItem>()
    var cursor = byId[activeFolderId]
    val visited = HashSet<String>()
    while (cursor != null && visited.add(cursor.id)) {
        trail.add(cursor)
        cursor = cursor.parentId?.let { byId[it] }
    }
    return trail.asReversed()
}

private data class UploadsMergeResult(
    val items: List<ResourceListItem>,
    val page: Int,
    val totalPages: Int,
    val hasMore: Boolean,
)

private fun mergeUploadsPage(
    existing: List<ResourceListItem>,
    incoming: List<ResourceListItem>,
    requestedPage: Int,
    pageSize: Int,
    meta: PageMeta?,
): UploadsMergeResult {
    val merged = if (requestedPage <= 1) {
        incoming.distinctBy { it.id }
    } else {
        val seen = existing.mapTo(HashSet()) { it.id }
        val appended = incoming.filter { seen.add(it.id) }
        existing + appended
    }
    val resolvedPage = meta?.page ?: requestedPage
    val resolvedTotalPages = meta?.totalPages ?: if (incoming.size >= pageSize) resolvedPage + 1 else resolvedPage
    val hasMore = if (meta?.totalPages != null) {
        resolvedPage < (meta.totalPages ?: resolvedPage)
    } else {
        incoming.size >= pageSize
    }
    return UploadsMergeResult(
        items = merged,
        page = resolvedPage,
        totalPages = resolvedTotalPages,
        hasMore = hasMore,
    )
}

@HiltViewModel
class MySpaceViewModel @Inject constructor(
    private val api: NoteKoiApi,
    private val downloadedFileDao: DownloadedFileDao,
    private val sessionManager: SessionManager,
) : ViewModel() {

    val savedOffline: StateFlow<List<DownloadedFileEntity>> = downloadedFileDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(MySpaceUiState())
    val uiState: StateFlow<MySpaceUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    companion object {
        const val PAGE_SIZE = 20
        const val FOLDER_RESOURCES_PAGE_SIZE = 50
    }

    init {
        sessionManager.state
            .onEach { sessionState ->
                val user = (sessionState as? SessionState.Authenticated)?.user
                val isTeacher = user?.type == UserType.TEACHER
                val isPlatformAdmin = user?.type == UserType.PLATFORM_ADMIN ||
                    user?.roles?.any { it.role == UserRoleType.PLATFORM_ADMIN } == true
                val canFolders = isTeacher || isPlatformAdmin
                val userSessions = buildList {
                    user?.profile?.session?.let { add(it) }
                    user?.roles?.forEach { r ->
                        r.session?.let { if (none { existing -> existing.id == it.id }) add(it) }
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        isTeacher = isTeacher,
                        isPlatformAdmin = isPlatformAdmin,
                        folders = if (canFolders) state.folders else emptyList(),
                        flatFolders = if (canFolders) state.flatFolders else emptyList(),
                        folderPaths = if (canFolders) state.folderPaths else emptyMap(),
                        activeFolderId = if (canFolders) state.activeFolderId else null,
                        isFolderPickerOpen = if (canFolders) state.isFolderPickerOpen else false,
                        currentCollegeId = user?.profile?.college?.id,
                        availableSessions = if (userSessions.isNotEmpty()) userSessions else state.availableSessions,
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    fun loadAll(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) {
                    it.copy(isRefreshing = true, errorMessage = null, uploadsPaginationError = null)
                } else {
                    it.copy(isLoading = true, errorMessage = null, uploadsPaginationError = null)
                }
            }

            val snapshot = _uiState.value
            val selectedState = snapshot.selectedStatusFilter.takeIf { it != "All" }
            val searchParam = snapshot.searchQuery.trim().takeIf { it.isNotEmpty() }
            val sortParam = snapshot.sortOption
            val audienceParam = snapshot.selectedAudienceFilter
            val resourceTypeParam = snapshot.selectedResourceTypeFilter
            val activeFolderId = snapshot.activeFolderId
            val isTeacher = snapshot.isTeacher
            val canUseFolders = snapshot.canUsePersonalFolders

            coroutineScope {
                val uploadsDeferred = async {
                    runCatching {
                        api.listMyResources(
                            state = selectedState,
                            search = searchParam,
                            sort = sortParam,
                            audience = audienceParam,
                            resourceType = resourceTypeParam,
                            page = 1,
                            pageSize = PAGE_SIZE,
                        )
                    }
                }
                val foldersDeferred = if (canUseFolders) {
                    async { runCatching { api.listFolders().data }.getOrNull() }
                } else null
                val promoDeferred = if (isTeacher) {
                    async { runCatching { api.listPromotionRequests("PENDING").data }.getOrNull() }
                } else null
                val sessionsDeferred = if (isTeacher) {
                    async { runCatching { api.listSessions(status = "active", pageSize = 100).data }.getOrNull() }
                } else null
                val folderResDeferred = if (canUseFolders && activeFolderId != null) {
                    async {
                        runCatching {
                            api.listMyResources(folderId = activeFolderId, page = 1, pageSize = FOLDER_RESOURCES_PAGE_SIZE).data
                        }
                    }
                } else null

                val uploadsResult = uploadsDeferred.await()
                val folderTree = foldersDeferred?.await()
                val promos = promoDeferred?.await()
                val sessions = sessionsDeferred?.await()
                val folderResources = folderResDeferred?.await()

                val flat = folderTree?.let { flattenFolderTree(it) }
                val paths = flat?.let { buildFolderPathMap(it) }

                uploadsResult
                    .onSuccess { envelope ->
                        val merged = mergeUploadsPage(
                            existing = emptyList(),
                            incoming = envelope.data,
                            requestedPage = 1,
                            pageSize = PAGE_SIZE,
                            meta = envelope.meta,
                        )
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                uploads = merged.items,
                                uploadsPage = merged.page,
                                uploadsTotalPages = merged.totalPages,
                                uploadsHasMore = merged.hasMore,
                                uploadsPaginationError = null,
                                folders = folderTree ?: state.folders,
                                flatFolders = flat ?: state.flatFolders,
                                folderPaths = paths ?: state.folderPaths,
                                pendingPromotionRequests = promos ?: state.pendingPromotionRequests,
                                availableSessions = if (!sessions.isNullOrEmpty()) sessions else state.availableSessions,
                                activeFolderResources = folderResources?.getOrNull() ?: state.activeFolderResources,
                                errorMessage = null,
                            )
                        }
                    }
                    .onFailure { err ->
                        val mapped = ApiErrorMapper.fromThrowable(err)
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                folders = folderTree ?: state.folders,
                                flatFolders = flat ?: state.flatFolders,
                                folderPaths = paths ?: state.folderPaths,
                                pendingPromotionRequests = promos ?: state.pendingPromotionRequests,
                                availableSessions = if (!sessions.isNullOrEmpty()) sessions else state.availableSessions,
                                activeFolderResources = folderResources?.getOrNull() ?: state.activeFolderResources,
                                errorMessage = mapped.message,
                            )
                        }
                    }
            }
        }
    }

    fun refreshAll() {
        loadAll(isRefresh = true)
    }

    fun loadUploads(page: Int = 1, isRefresh: Boolean = false) {
        val snapshot = _uiState.value
        val selectedState = snapshot.selectedStatusFilter.takeIf { it != "All" }
        val searchParam = snapshot.searchQuery.trim().takeIf { it.isNotEmpty() }
        val sortParam = snapshot.sortOption
        val audienceParam = snapshot.selectedAudienceFilter
        val resourceTypeParam = snapshot.selectedResourceTypeFilter
        viewModelScope.launch {
            _uiState.update {
                when {
                    isRefresh -> it.copy(isRefreshing = true, errorMessage = null, uploadsPaginationError = null)
                    page <= 1 -> it.copy(isLoading = true, errorMessage = null, uploadsPaginationError = null)
                    else -> it.copy(isLoadingMoreUploads = true, uploadsPaginationError = null)
                }
            }

            runCatching {
                api.listMyResources(
                    state = selectedState,
                    search = searchParam,
                    sort = sortParam,
                    audience = audienceParam,
                    resourceType = resourceTypeParam,
                    page = page,
                    pageSize = PAGE_SIZE,
                )
            }
                .onSuccess { envelope ->
                    _uiState.update { state ->
                        val merged = mergeUploadsPage(
                            existing = state.uploads,
                            incoming = envelope.data,
                            requestedPage = page,
                            pageSize = PAGE_SIZE,
                            meta = envelope.meta,
                        )
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMoreUploads = false,
                            uploads = merged.items,
                            uploadsPage = merged.page,
                            uploadsTotalPages = merged.totalPages,
                            uploadsHasMore = merged.hasMore,
                            uploadsPaginationError = null,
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
                                isLoadingMoreUploads = false,
                                uploadsPaginationError = message,
                            )
                        }
                    }
                }
        }
    }

    fun loadNextUploadsPage() {
        val snapshot = _uiState.value
        if (snapshot.isLoading || snapshot.isLoadingMoreUploads || !snapshot.uploadsHasMore) return
        loadUploads(page = snapshot.uploadsPage + 1)
    }

    fun loadPromotionRequests() {
        viewModelScope.launch {
            runCatching { api.listPromotionRequests("PENDING").data }
                .onSuccess { reqs ->
                    _uiState.update { it.copy(pendingPromotionRequests = reqs) }
                }
        }
    }

    fun openPromotionSheet() {
        _uiState.update { it.copy(isPromotionSheetOpen = true) }
    }

    fun closePromotionSheet() {
        _uiState.update { it.copy(isPromotionSheetOpen = false) }
    }

    fun approvePromotionRequest(requestId: String) {
        viewModelScope.launch {
            runCatching { api.approvePromotionRequest(requestId) }
                .onSuccess {
                    loadAll(isRefresh = true)
                    _uiState.update {
                        it.copy(
                            successMessage = "Promotion request approved — resource is now Platform-wide!",
                        )
                    }
                }
                .onFailure { err ->
                    val mapped = ApiErrorMapper.fromThrowable(err)
                    _uiState.update { it.copy(errorMessage = mapped.message) }
                }
        }
    }

    fun dismissPromotionRequest(requestId: String, reason: String? = null) {
        viewModelScope.launch {
            runCatching { api.dismissPromotionRequest(requestId, DismissPromotionRequestBody(reason)) }
                .onSuccess {
                    loadPromotionRequests()
                    _uiState.update { it.copy(successMessage = "Promotion request dismissed") }
                }
                .onFailure { err ->
                    val mapped = ApiErrorMapper.fromThrowable(err)
                    _uiState.update { it.copy(errorMessage = mapped.message) }
                }
        }
    }

    fun setSearchQuery(query: String) {
        if (_uiState.value.searchQuery == query) return
        _uiState.update {
            it.copy(
                searchQuery = query,
                uploadsPage = 1,
                uploadsHasMore = false,
                uploadsPaginationError = null,
            )
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            loadUploads(page = 1)
        }
    }

    fun openFilterSheet(open: Boolean) {
        _uiState.update { it.copy(isFilterSheetOpen = open) }
    }

    fun applyUploadFilters(
        sort: String,
        status: String,
        audience: String?,
        resourceType: String?,
    ) {
        _uiState.update {
            it.copy(
                sortOption = sort,
                selectedStatusFilter = status,
                selectedAudienceFilter = audience,
                selectedResourceTypeFilter = resourceType,
                isFilterSheetOpen = false,
                uploadsPage = 1,
                uploadsHasMore = false,
                uploadsPaginationError = null,
            )
        }
        loadUploads(page = 1)
    }

    fun resetUploadFilters() {
        _uiState.update {
            it.copy(
                sortOption = "newest",
                selectedStatusFilter = "All",
                selectedAudienceFilter = null,
                selectedResourceTypeFilter = null,
                isFilterSheetOpen = false,
                uploadsPage = 1,
                uploadsHasMore = false,
                uploadsPaginationError = null,
            )
        }
        loadUploads(page = 1)
    }

    fun setStatusFilter(status: String) {
        if (_uiState.value.selectedStatusFilter == status) return
        _uiState.update {
            it.copy(
                selectedStatusFilter = status,
                uploadsPage = 1,
                uploadsHasMore = false,
                uploadsPaginationError = null,
            )
        }
        loadUploads(page = 1)
    }

    fun toggleTeacherBulkMode() {
        _uiState.update {
            val nextMode = !it.teacherBulkMode
            it.copy(
                teacherBulkMode = nextMode,
                selectedUploadIds = if (nextMode) it.selectedUploadIds else emptySet(),
            )
        }
    }

    fun toggleUploadSelection(id: String) {
        _uiState.update {
            val current = it.selectedUploadIds
            val updated = if (id in current) current - id else current + id
            it.copy(selectedUploadIds = updated)
        }
    }

    fun clearUploadSelection() {
        _uiState.update { it.copy(selectedUploadIds = emptySet()) }
    }

    fun openBulkShareSheet() {
        _uiState.update { it.copy(isBulkShareSheetOpen = true) }
        if (_uiState.value.availableSessions.isEmpty()) {
            viewModelScope.launch {
                runCatching { api.listSessions(status = "active", pageSize = 100).data }
                    .onSuccess { sessions ->
                        _uiState.update { it.copy(availableSessions = sessions) }
                    }
            }
        }
    }

    fun openShareSheetForResource(resourceId: String) {
        _uiState.update {
            it.copy(
                selectedUploadIds = setOf(resourceId),
                isBulkShareSheetOpen = true,
            )
        }
        if (_uiState.value.availableSessions.isEmpty()) {
            viewModelScope.launch {
                runCatching { api.listSessions(status = "active", pageSize = 100).data }
                    .onSuccess { sessions ->
                        _uiState.update { it.copy(availableSessions = sessions) }
                    }
            }
        }
    }

    fun closeBulkShareSheet() {
        _uiState.update { state ->
            state.copy(
                isBulkShareSheetOpen = false,
                selectedUploadIds = if (state.teacherBulkMode) state.selectedUploadIds else emptySet(),
            )
        }
    }

    fun bulkShare(sessionIds: List<String>) {
        viewModelScope.launch {
            val resourceIds = _uiState.value.selectedUploadIds.toList()
            if (resourceIds.isEmpty() || sessionIds.isEmpty()) return@launch
            runCatching {
                api.bulkShareResources(
                    ShareResourcesRequest(resourceIds = resourceIds, sessionIds = sessionIds),
                )
            }
                .onSuccess {
                    loadAll(isRefresh = true)
                    _uiState.update {
                        it.copy(
                            isBulkShareSheetOpen = false,
                            teacherBulkMode = false,
                            selectedUploadIds = emptySet(),
                            successMessage = "Shared ${resourceIds.size} uploads to batches",
                        )
                    }
                }
                .onFailure { err ->
                    val mapped = ApiErrorMapper.fromThrowable(err)
                    _uiState.update { it.copy(errorMessage = mapped.message) }
                }
        }
    }

    fun openFolder(folderId: String?) {
        _uiState.update {
            it.copy(
                activeFolderId = folderId,
                activeFolderResources = emptyList(),
                folderResourcesError = null,
            )
        }
        if (folderId != null) {
            loadFolderResources(folderId)
        }
    }

    fun refreshActiveFolder() {
        val folderId = _uiState.value.activeFolderId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, folderResourcesError = null) }
            coroutineScope {
                val foldersDeferred = async { runCatching { api.listFolders().data }.getOrNull() }
                val resourcesDeferred = async {
                    runCatching { api.listMyResources(folderId = folderId, page = 1, pageSize = FOLDER_RESOURCES_PAGE_SIZE).data }
                }
                val folderTree = foldersDeferred.await()
                val flat = folderTree?.let { flattenFolderTree(it) }
                val paths = flat?.let { buildFolderPathMap(it) }
                val resResult = resourcesDeferred.await()
                resResult
                    .onSuccess { items ->
                        _uiState.update { state ->
                            state.copy(
                                isRefreshing = false,
                                folders = folderTree ?: state.folders,
                                flatFolders = flat ?: state.flatFolders,
                                folderPaths = paths ?: state.folderPaths,
                                activeFolderResources = items,
                                folderResourcesError = null,
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update { state ->
                            state.copy(
                                isRefreshing = false,
                                folders = folderTree ?: state.folders,
                                flatFolders = flat ?: state.flatFolders,
                                folderPaths = paths ?: state.folderPaths,
                                folderResourcesError = ApiErrorMapper.fromThrowable(err).message,
                            )
                        }
                    }
            }
        }
    }

    fun loadFolderResources(folderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFolderResources = true, folderResourcesError = null) }
            runCatching {
                api.listMyResources(folderId = folderId, page = 1, pageSize = FOLDER_RESOURCES_PAGE_SIZE).data
            }
                .onSuccess { items ->
                    _uiState.update { state ->
                        if (state.activeFolderId == folderId) {
                            state.copy(
                                isLoadingFolderResources = false,
                                activeFolderResources = items,
                                folderResourcesError = null,
                            )
                        } else {
                            state.copy(isLoadingFolderResources = false)
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            isLoadingFolderResources = false,
                            folderResourcesError = ApiErrorMapper.fromThrowable(err).message,
                        )
                    }
                }
        }
    }

    fun openNewFolderDialog(open: Boolean) {
        _uiState.update { it.copy(isNewFolderDialogOpen = open) }
    }

    fun openEditFolder(folder: FolderItem?) {
        _uiState.update { it.copy(editingFolder = folder) }
    }

    fun openDeleteFolderDialog(folderId: String?) {
        _uiState.update { it.copy(deletingFolderId = folderId) }
    }

    fun createFolder(name: String, parentId: String? = null) {
        val targetParentId = parentId ?: _uiState.value.activeFolderId
        viewModelScope.launch {
            runCatching { api.createFolder(CreateFolderRequest(name = name.trim(), parentId = targetParentId)) }
                .onSuccess {
                    loadAll(isRefresh = true)
                    _uiState.update {
                        it.copy(
                            isNewFolderDialogOpen = false,
                            successMessage = if (targetParentId != null) "Subfolder created" else "Folder created",
                        )
                    }
                }
                .onFailure { err ->
                    val mapped = ApiErrorMapper.fromThrowable(err)
                    _uiState.update { it.copy(errorMessage = mapped.message) }
                }
        }
    }

    fun updateFolder(folderId: String, name: String) {
        viewModelScope.launch {
            runCatching {
                api.updateFolder(folderId, UpdateFolderRequest(name = name.trim()))
            }
                .onSuccess {
                    loadAll(isRefresh = true)
                    _uiState.update { it.copy(editingFolder = null, successMessage = "Folder renamed") }
                }
                .onFailure { err ->
                    val mapped = ApiErrorMapper.fromThrowable(err)
                    _uiState.update { it.copy(errorMessage = mapped.message) }
                }
        }
    }

    fun deleteFolder(id: String) {
        val deletedNode = _uiState.value.flatFolders.find { it.id == id }
        viewModelScope.launch {
            runCatching { api.deleteFolder(id) }
                .onSuccess {
                    val nextActive = if (_uiState.value.activeFolderId == id) deletedNode?.parentId else _uiState.value.activeFolderId
                    _uiState.update {
                        it.copy(
                            deletingFolderId = null,
                            activeFolderId = nextActive,
                            successMessage = "Folder deleted",
                        )
                    }
                    loadAll(isRefresh = true)
                }
                .onFailure { err ->
                    val mapped = ApiErrorMapper.fromThrowable(err)
                    _uiState.update { it.copy(deletingFolderId = null, errorMessage = mapped.message) }
                }
        }
    }

    fun openMoveFolder(resourceId: String?) {
        _uiState.update {
            it.copy(
                movingResourceId = resourceId,
                isFolderPickerOpen = resourceId != null,
            )
        }
    }

    fun moveResourceToFolder(resourceId: String, folderId: String?) {
        viewModelScope.launch {
            runCatching {
                if (folderId == null) {
                    api.editResourceRaw(resourceId, buildJsonObject { put("folderId", JsonNull) })
                } else {
                    api.editResource(resourceId, EditResourceRequest(folderId = folderId))
                }
            }
                .onSuccess {
                    loadAll(isRefresh = true)
                    _uiState.update {
                        it.copy(
                            isFolderPickerOpen = false,
                            movingResourceId = null,
                            successMessage = if (folderId != null) "Moved to folder" else "Unlinked from folder",
                        )
                    }
                }
                .onFailure { err ->
                    val mapped = ApiErrorMapper.fromThrowable(err)
                    _uiState.update { it.copy(errorMessage = mapped.message) }
                }
        }
    }

    fun removeOffline(resourceId: String) {
        viewModelScope.launch {
            downloadedFileDao.deleteById(resourceId)
            _uiState.update { it.copy(successMessage = "Removed from Saved offline") }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
