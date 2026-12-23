package com.notekoi.feature.upload

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.notekoi.core.auth.SessionManager
import com.notekoi.core.auth.SessionState
import com.notekoi.core.model.CategoryItem
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.FolderItem
import com.notekoi.core.model.ResourceType
import com.notekoi.core.model.SemesterCourseItem
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.model.UserType
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.ui.components.NoteKoiSelectorField
import com.notekoi.core.ui.components.PickerGroup
import com.notekoi.core.ui.components.PickerOption
import com.notekoi.core.ui.components.ProtectedBadge
import com.notekoi.core.ui.components.SearchableMultiSelectSheet
import com.notekoi.core.ui.components.SearchableSingleSelectSheet
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.core.ui.theme.noteKoiCardContainerColor
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UploadOptionsState(
    val courses: List<EntityRef> = emptyList(),
    val semesterCourses: List<SemesterCourseItem> = emptyList(),
    val folders: List<FolderItem> = emptyList(),
    val sessions: List<EntityRef> = emptyList(),
    val userType: UserType = UserType.STUDENT,
    val isTeacher: Boolean = false,
    val isCr: Boolean = false,
    val isSubAdmin: Boolean = false,
    val isPlatformAdmin: Boolean = false,
    val sessionName: String? = null,
    val availableSessions: List<String> = emptyList(),
) {
    val canUsePersonalFolders: Boolean
        get() = isTeacher || isPlatformAdmin
}

@HiltViewModel
class UploadViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: NoteKoiApi,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _options = MutableStateFlow(UploadOptionsState())
    val options: StateFlow<UploadOptionsState> = _options.asStateFlow()

    fun loadOptions() {
        viewModelScope.launch {
            val session = sessionManager.state.value as? SessionState.Authenticated
            val user = session?.user
            val userType = user?.type ?: UserType.STUDENT
            val isTeacher = userType == UserType.TEACHER
            val roles = user?.roles?.map { it.role } ?: emptyList()
            val isCr = UserRoleType.CR in roles || UserRoleType.CO_CR in roles
            val isSubAdmin = UserRoleType.SUB_ADMIN in roles
            val isPlatformAdmin = userType == UserType.PLATFORM_ADMIN || UserRoleType.PLATFORM_ADMIN in roles

            val courses = runCatching { api.listCourses().data }.getOrDefault(emptyList())
            val folders = if (isTeacher || isPlatformAdmin) {
                runCatching { api.listFolders().data }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val sessionList = runCatching { api.listSessions().data }.getOrDefault(emptyList())
            val semesterCourses = runCatching {
                val semesters = api.listSemesters().data
                val collected = mutableListOf<SemesterCourseItem>()
                semesters.forEach { sem ->
                    runCatching { api.getSemesterDetail(sem.id).data.courses }
                        .getOrNull()
                        ?.let { collected.addAll(it) }
                }
                collected.distinctBy { it.id }
            }.getOrDefault(emptyList())

            val sessionName = user?.profile?.session?.name
            val availableSessions = buildList {
                user?.profile?.session?.name?.let { add(it) }
                user?.roles?.forEach { r ->
                    r.session?.name?.let { if (it !in this) add(it) }
                }
                if (isEmpty()) {
                    add("CSE 2023-24")
                    add("CSE 2022-23")
                    add("CSE 2021-22")
                }
            }

            _options.value = UploadOptionsState(
                courses = courses,
                semesterCourses = semesterCourses,
                folders = folders,
                sessions = sessionList,
                userType = userType,
                isTeacher = isTeacher,
                isCr = isCr,
                isSubAdmin = isSubAdmin,
                isPlatformAdmin = isPlatformAdmin,
                sessionName = sessionName,
                availableSessions = availableSessions,
            )
        }
    }

    fun enqueueUpload(
        fileUri: Uri,
        fileName: String,
        mimeType: String,
        title: String,
        resourceType: ResourceType,
        courseId: String,
        folderId: String? = null,
        audience: String? = null,
        description: String? = null,
        semesterCourseId: String? = null,
        categoryId: String? = null,
        tags: String? = null,
        sessionIds: String? = null,
        isProtected: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val persistentUriString = if (fileUri.scheme == "content") {
                runCatching {
                    val cleanName = fileName.replace("[^a-zA-Z0-9._-]".toRegex(), "_")
                    val cacheFile = File(context.cacheDir, "upload_${System.currentTimeMillis()}_${cleanName}")
                    context.contentResolver.openInputStream(fileUri)?.use { input ->
                        cacheFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    Uri.fromFile(cacheFile).toString()
                }.getOrDefault(fileUri.toString())
            } else {
                fileUri.toString()
            }

            val request = OneTimeWorkRequestBuilder<UploadWorker>()
                .addTag(UploadWorker.TAG_UPLOAD)
                .setInputData(
                    workDataOf(
                        UploadWorker.KEY_FILE_URI to persistentUriString,
                        UploadWorker.KEY_FILE_NAME to fileName,
                        UploadWorker.KEY_MIME_TYPE to mimeType,
                        UploadWorker.KEY_TITLE to title.trim(),
                        UploadWorker.KEY_RESOURCE_TYPE to resourceType.name,
                        UploadWorker.KEY_COURSE_ID to courseId,
                        UploadWorker.KEY_FOLDER_ID to folderId,
                        UploadWorker.KEY_AUDIENCE to audience,
                        UploadWorker.KEY_DESCRIPTION to description,
                        UploadWorker.KEY_SEMESTER_COURSE_ID to semesterCourseId,
                        UploadWorker.KEY_CATEGORY_ID to categoryId,
                        UploadWorker.KEY_TAGS to tags,
                        UploadWorker.KEY_SESSION_IDS to sessionIds,
                        UploadWorker.KEY_IS_PROTECTED to isProtected,
                    ),
                )
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}

@Composable
fun ProgressiveUploadDialog(
    onDismiss: () -> Unit,
    onEnqueued: (String) -> Unit,
    preselectedCourseId: String? = null,
    preselectedFolderId: String? = null,
    viewModel: UploadViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val options by viewModel.options.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadOptions()
    }

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var fileSizeBytes by remember { mutableLongStateOf(0L) }
    var mimeType by remember { mutableStateOf<String?>(null) }
    var fileError by remember { mutableStateOf<String?>(null) }

    var title by remember { mutableStateOf("") }
    var selectedCourse by remember { mutableStateOf<EntityRef?>(null) }
    var selectedType by remember { mutableStateOf(ResourceType.NOTES) }
    var selectedCategory by remember { mutableStateOf<CategoryItem?>(null) }

    var showMoreOptions by remember { mutableStateOf(false) }
    var selectedFolder by remember { mutableStateOf<FolderItem?>(null) }
    var selectedAudience by remember { mutableStateOf("COLLEGE") }
    var selectedSessions by remember { mutableStateOf<Set<String>>(emptySet()) }
    var description by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf<List<String>>(emptyList()) }
    var isProtected by remember { mutableStateOf(false) }
    var showDiscardConfirmation by remember { mutableStateOf(false) }
    val requestDismiss = {
        if (selectedUri != null || title.isNotBlank() || description.isNotBlank() || tags.isNotEmpty()) {
            showDiscardConfirmation = true
        } else {
            onDismiss()
        }
    }

    // Synchronize initial selections from options or parameters
    LaunchedEffect(options.courses, preselectedCourseId) {
        if (selectedCourse == null && options.courses.isNotEmpty()) {
            selectedCourse = if (preselectedCourseId != null) {
                options.courses.find { it.id == preselectedCourseId } ?: options.courses.first()
            } else {
                options.courses.first()
            }
        }
    }

    LaunchedEffect(options.folders, options.canUsePersonalFolders, preselectedFolderId) {
        if (!options.canUsePersonalFolders) {
            selectedFolder = null
        } else if (selectedFolder == null && preselectedFolderId != null) {
            selectedFolder = options.folders.find { it.id == preselectedFolderId }
        }
    }

    LaunchedEffect(options.isTeacher, options.isCr) {
        if (options.isTeacher) {
            selectedAudience = "PRIVATE"
        } else if (options.isCr) {
            selectedAudience = "COLLEGE"
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolvedMime = context.contentResolver.getType(uri)
        var resolvedName = "document"
        var resolvedSize = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) resolvedName = cursor.getString(nameIdx)
                if (sizeIdx >= 0) resolvedSize = cursor.getLong(sizeIdx)
            }
        }

        selectedUri = uri
        fileName = resolvedName
        fileSizeBytes = resolvedSize
        mimeType = resolvedMime

        // Proactive Office / Protected conflict prevention
        if (FileValidator.isOfficeDoc(resolvedMime, resolvedName)) {
            isProtected = false
        }

        fileError = FileValidator.validateFile(resolvedMime, resolvedSize)
    }

    Dialog(
        onDismissRequest = requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        UploadResourceContent(
            options = options,
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            mimeType = mimeType,
            fileError = fileError,
            title = title,
            onTitleChange = { title = it },
            selectedCourse = selectedCourse,
            onCourseChange = {
                selectedCourse = it
                selectedCategory = null
            },
            selectedType = selectedType,
            onTypeChange = { selectedType = it },
            selectedCategory = selectedCategory,
            onCategoryChange = { selectedCategory = it },
            showMoreOptions = showMoreOptions,
            onToggleMoreOptions = { showMoreOptions = !showMoreOptions },
            selectedFolder = selectedFolder,
            onFolderChange = { selectedFolder = it },
            selectedAudience = selectedAudience,
            onAudienceChange = { selectedAudience = it },
            selectedSessions = selectedSessions,
            onToggleSession = { s ->
                selectedSessions = if (s in selectedSessions) selectedSessions - s else selectedSessions + s
            },
            description = description,
            onDescriptionChange = { description = it },
            tags = tags,
            onAddTag = { if (it !in tags) tags = tags + it },
            onRemoveTag = { tags = tags - it },
            isProtected = isProtected,
            onProtectedChange = { isProtected = it },
            onPickFileClick = {
                // If Protected is active before picking, restrict to PDF/PNG/JPG
                val mimeFilters = if (isProtected) {
                    arrayOf("application/pdf", "image/png", "image/jpeg")
                } else {
                    arrayOf("*/*")
                }
                picker.launch(mimeFilters)
            },
            onClearFileClick = {
                selectedUri = null
                fileName = ""
                fileSizeBytes = 0L
                mimeType = null
                fileError = null
            },
            onSubmitClick = {
                if (selectedUri != null && selectedCourse != null) {
                    val matchedSemesterCourse = selectedCategory?.id?.let { catId ->
                        options.semesterCourses.firstOrNull { sc ->
                            sc.courseId == selectedCourse?.id && sc.categories.any { it.id == catId }
                        }
                    } ?: options.semesterCourses.firstOrNull { it.courseId == selectedCourse?.id }
                    viewModel.enqueueUpload(
                        fileUri = selectedUri!!,
                        fileName = fileName,
                        mimeType = mimeType ?: "application/octet-stream",
                        title = title,
                        resourceType = selectedType,
                        courseId = selectedCourse!!.id,
                        folderId = if (options.canUsePersonalFolders) selectedFolder?.id else null,
                        audience = selectedAudience,
                        description = description.takeIf { it.isNotBlank() },
                        semesterCourseId = matchedSemesterCourse?.id,
                        categoryId = selectedCategory?.id,
                        tags = if (tags.isNotEmpty()) tags.joinToString(",") else null,
                        sessionIds = if (selectedAudience == "PERMITTED" && selectedSessions.isNotEmpty()) selectedSessions.joinToString(",") else null,
                        isProtected = isProtected,
                    )
                    onEnqueued(title.trim())
                }
            },
            onCloseClick = requestDismiss,
        )
    }
    if (showDiscardConfirmation) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            title = { Text("Discard upload?") },
            text = { Text("Your selected file and form details will be lost.") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirmation = false
                    onDismiss()
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirmation = false }) { Text("Keep editing") }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Stateless Upload Resource Content (Full-Screen Parity + Sticky Submit)
// ---------------------------------------------------------------------------

@Composable
fun UploadResourceContent(
    options: UploadOptionsState,
    fileName: String,
    fileSizeBytes: Long,
    mimeType: String?,
    fileError: String?,
    title: String,
    onTitleChange: (String) -> Unit,
    selectedCourse: EntityRef?,
    onCourseChange: (EntityRef) -> Unit,
    selectedType: ResourceType,
    onTypeChange: (ResourceType) -> Unit,
    selectedCategory: CategoryItem?,
    onCategoryChange: (CategoryItem?) -> Unit,
    showMoreOptions: Boolean,
    onToggleMoreOptions: () -> Unit,
    selectedFolder: FolderItem?,
    onFolderChange: (FolderItem?) -> Unit,
    selectedAudience: String,
    onAudienceChange: (String) -> Unit,
    selectedSessions: Set<String>,
    onToggleSession: (String) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    tags: List<String>,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    isProtected: Boolean,
    onProtectedChange: (Boolean) -> Unit,
    onPickFileClick: () -> Unit,
    onClearFileClick: () -> Unit,
    onSubmitClick: () -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isOffice = FileValidator.isOfficeDoc(mimeType, fileName)
    val sizeMb = if (fileSizeBytes > 0) fileSizeBytes / (1024.0 * 1024.0) else 0.0
    val isTooLarge = fileSizeBytes > FileValidator.MAX_UPLOAD_BYTES

    val disabledReason: String? = when {
        fileName.isEmpty() -> "Choose a file to upload"
        isTooLarge -> "File exceeds the 50 MB limit (${String.format(Locale.US, "%.1f", sizeMb)} MB)"
        fileError != null -> fileError
        title.trim().isEmpty() -> "Enter a resource title"
        title.trim().length < 3 -> "Title must be at least 3 characters"
        selectedCourse == null -> "Select a course"
        isProtected && isOffice -> "Protected mode does not support Office files"
        else -> null
    }

    val submitHelperText = if (disabledReason == null) {
        val sizeFormatted = if (sizeMb >= 1.0) String.format(Locale.US, "%.1f MB", sizeMb) else "${(fileSizeBytes / 1024).coerceAtLeast(1)} KB"
        "Ready to upload $fileName ($sizeFormatted)"
    } else {
        disabledReason
    }

    val fileBadge = when {
        mimeType == "application/pdf" || fileName.endsWith(".pdf", ignoreCase = true) -> "PDF"
        mimeType == "image/png" || fileName.endsWith(".png", ignoreCase = true) -> "PNG"
        mimeType == "image/jpeg" || fileName.endsWith(".jpg", ignoreCase = true) || fileName.endsWith(".jpeg", ignoreCase = true) -> "JPG"
        mimeType?.contains("presentation") == true || fileName.endsWith(".pptx", ignoreCase = true) || fileName.endsWith(".ppt", ignoreCase = true) -> "PPTX"
        mimeType?.contains("word") == true || fileName.endsWith(".docx", ignoreCase = true) || fileName.endsWith(".doc", ignoreCase = true) -> "DOCX"
        else -> "FILE"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onCloseClick,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close upload dialog")
                    }
                    Text(
                        text = "Upload resource",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = submitHelperText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = if (disabledReason == null) NoteKoiMonoStyle.fontFamily else null,
                        ),
                        color = if (disabledReason == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = onSubmitClick,
                        enabled = disabledReason == null,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp),
                    ) {
                        Text(
                            text = "Upload resource",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // ESSENTIAL 1: FILE PICKER DROPZONE
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. Choose file (max 50 MB) *",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (fileName.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onPickFileClick),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.AttachFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tap to choose file",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "PDF, DOCX, PPTX, PNG, JPG • Max 50 MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        color = if (isTooLarge || fileError != null) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isTooLarge || fileError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isTooLarge || fileError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    text = fileBadge,
                                    style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                                    color = if (isTooLarge || fileError != null) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fileName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sizeFormatted = if (sizeMb >= 1.0) String.format(Locale.US, "%.1f MB", sizeMb) else "${(fileSizeBytes / 1024).coerceAtLeast(1)} KB"
                                Text(
                                    text = "$fileBadge • $sizeFormatted${if (isTooLarge) " • Exceeds 50 MB limit" else ""}",
                                    style = NoteKoiMonoStyle,
                                    color = if (isTooLarge) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = onClearFileClick,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear selected file",
                                    tint = if (isTooLarge || fileError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (fileError != null || isTooLarge) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = fileError ?: "File exceeds 50 MB limit. Please select a file smaller than 50 MB.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            // ESSENTIAL 2: TITLE INPUT
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "2. Title *",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    placeholder = { Text("Enter a clear study title") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    isError = title.isNotEmpty() && title.trim().length < 3,
                    supportingText = if (title.isNotEmpty() && title.trim().length < 3) {
                        { Text("Title must be at least 3 characters", color = MaterialTheme.colorScheme.error) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // ESSENTIAL 3: COURSE & RESOURCE TYPE
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "3. Course & resource type *",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Course Picker (100+ Scale)
                var isCourseSheetOpen by remember { mutableStateOf(false) }
                NoteKoiSelectorField(
                    label = "Course *",
                    selectedTitle = selectedCourse?.name,
                    placeholder = "Select course *",
                    onClick = { isCourseSheetOpen = true },
                )

                if (isCourseSheetOpen) {
                    SearchableSingleSelectSheet(
                        title = "Select Course",
                        groups = listOf(PickerGroup("Courses", options.courses.map { PickerOption(it.id, it.name) })),
                        selectedId = selectedCourse?.id,
                        onSelect = { opt ->
                            onCourseChange(EntityRef(opt.id, opt.title))
                        },
                        onDismiss = { isCourseSheetOpen = false },
                    )
                }

                // Resource Type Chips (Horizontal scroll, fixed 6 items)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ResourceType.entries.forEach { type ->
                        val isSelected = selectedType == type
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else noteKoiCardContainerColor(),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onTypeChange(type) },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Course Category Picker (CR-managed categories for the selected course)
                var isCategorySheetOpen by remember { mutableStateOf(false) }
                val courseCategories = remember(selectedCourse?.id, options.semesterCourses) {
                    options.semesterCourses
                        .filter { it.courseId == selectedCourse?.id }
                        .flatMap { it.categories }
                        .filter { !it.isSystem && !it.id.isNullOrBlank() }
                        .distinctBy { it.id }
                }
                NoteKoiSelectorField(
                    label = "Course Category (Optional)",
                    selectedTitle = selectedCategory?.name,
                    placeholder = if (courseCategories.isEmpty()) "No CR categories for this course" else "Select Course Category",
                    onClick = { if (courseCategories.isNotEmpty()) isCategorySheetOpen = true },
                )

                if (isCategorySheetOpen) {
                    val categoryOptions = listOf(PickerOption("", "None (General)")) +
                        courseCategories.mapNotNull { cat -> cat.id?.let { PickerOption(it, cat.name) } }
                    SearchableSingleSelectSheet(
                        title = "Select Course Category",
                        groups = listOf(PickerGroup("CR-Managed Categories", categoryOptions)),
                        selectedId = selectedCategory?.id ?: "",
                        onSelect = { opt ->
                            if (opt.id.isEmpty()) onCategoryChange(null)
                            else onCategoryChange(courseCategories.find { it.id == opt.id })
                        },
                        onDismiss = { isCategorySheetOpen = false },
                    )
                }
            }

            // COLLAPSIBLE "MORE OPTIONS" ACCORDION
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onToggleMoreOptions)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "More options",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            val folderSummary = if (options.canUsePersonalFolders) {
                                "Folder (${selectedFolder?.name ?: "None"}), "
                            } else ""
                            Text(
                                text = "${folderSummary}Protected (${if (isProtected) "On" else "Off"}), Audience (${selectedAudience.lowercase()}), ${tags.size} tags",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (showMoreOptions) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    AnimatedVisibility(visible = showMoreOptions) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Protected Switch with Amethyst Styling & Proactive Conflict
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isProtected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "Protected (Android-only)",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            )
                                            if (isProtected) {
                                                ProtectedBadge()
                                            }
                                        }
                                        Text(
                                            text = when {
                                                isOffice -> "Protected mode supports PDF, PNG, and JPG only."
                                                else -> "Encrypted offline reading; blocks web downloads & screenshots."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isOffice) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = isProtected,
                                        onCheckedChange = { if (!isOffice) onProtectedChange(it) },
                                        enabled = !isOffice,
                                    )
                                }
                            }

                            // Personal Folder Picker (Strictly Teachers & Platform Admins)
                            if (options.canUsePersonalFolders) {
                                var isFolderSheetOpen by remember { mutableStateOf(false) }
                                NoteKoiSelectorField(
                                    label = "Personal folder",
                                    selectedTitle = selectedFolder?.name ?: "None (Unassigned)",
                                    placeholder = "Select Personal Folder",
                                    onClick = { isFolderSheetOpen = true },
                                )

                                if (isFolderSheetOpen) {
                                    val folderOptions = listOf(PickerOption("", "None (Unassigned)")) +
                                        options.folders.map { PickerOption(it.id, it.name) }
                                    SearchableSingleSelectSheet(
                                        title = "Select Personal Folder",
                                        groups = listOf(PickerGroup("Folders", folderOptions)),
                                        selectedId = selectedFolder?.id ?: "",
                                        onSelect = { opt ->
                                            if (opt.id.isEmpty()) onFolderChange(null)
                                            else options.folders.find { it.id == opt.id }?.let { onFolderChange(it) }
                                        },
                                        onDismiss = { isFolderSheetOpen = false },
                                    )
                                }
                            }

                            // Audience & Approval (Role-Adapted)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Audience & approval",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    )
                                    if (options.isCr) {
                                        Text(
                                            text = "Auto-approved (CR)",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    } else if (options.isTeacher) {
                                        Text(
                                            text = "Auto-approved (Teacher)",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }

                                if (options.isTeacher) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        listOf("PRIVATE", "PERMITTED", "PLATFORM").forEach { aud ->
                                            val isAct = selectedAudience == aud
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isAct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isAct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .clickable { onAudienceChange(aud) },
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(vertical = 10.dp),
                                                ) {
                                                    Text(
                                                        text = aud.lowercase().replaceFirstChar { it.uppercase() },
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isAct) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Teacher uploads are auto-approved. Default is Private until you publish.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (selectedAudience == "PERMITTED") {
                                        var isSessionsSheetOpen by remember { mutableStateOf(false) }

                                        val selectedPills = selectedSessions.map { id ->
                                            options.sessions.find { it.id == id }?.name ?: id
                                        }

                                        NoteKoiSelectorField(
                                            label = "Target Sessions / Batches",
                                            placeholder = "Select target sessions",
                                            selectedPills = selectedPills,
                                            onRemovePill = { name ->
                                                val sess = options.sessions.find { it.name == name }
                                                val idToRemove = sess?.id ?: name
                                                onToggleSession(idToRemove)
                                            },
                                            onClick = { isSessionsSheetOpen = true },
                                        )

                                        if (isSessionsSheetOpen) {
                                            val groupedSessions = remember(options.sessions, options.availableSessions) {
                                                if (options.sessions.isNotEmpty()) {
                                                    options.sessions.groupBy { it.code ?: "General" }
                                                        .map { (dept, items) ->
                                                            PickerGroup(dept, items.map { PickerOption(it.id, it.name) })
                                                        }
                                                } else {
                                                    listOf(PickerGroup("Sessions", options.availableSessions.map { PickerOption(it, it) }))
                                                }
                                            }

                                            SearchableMultiSelectSheet(
                                                title = "Select Target Sessions",
                                                groups = groupedSessions,
                                                selectedIds = selectedSessions,
                                                onSelectionChanged = { set ->
                                                    set.forEach { id -> if (id !in selectedSessions) onToggleSession(id) }
                                                    selectedSessions.forEach { id -> if (id !in set) onToggleSession(id) }
                                                },
                                                onApply = {},
                                                onDismiss = { isSessionsSheetOpen = false },
                                            )
                                        }
                                    }
                                } else if (options.isCr) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        listOf("COLLEGE", "PRIVATE", "PERMITTED", "PLATFORM").forEach { aud ->
                                            val isAct = selectedAudience == aud
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isAct) MaterialTheme.colorScheme.primary else noteKoiCardContainerColor(),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isAct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .clickable { onAudienceChange(aud) },
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(vertical = 10.dp),
                                                ) {
                                                    Text(
                                                        text = aud.lowercase().replaceFirstChar { it.uppercase() },
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isAct) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (selectedAudience == "PERMITTED") {
                                        var isSessionsSheetOpen by remember { mutableStateOf(false) }

                                        val selectedPills = selectedSessions.map { id ->
                                            options.sessions.find { it.id == id }?.name ?: id
                                        }

                                        NoteKoiSelectorField(
                                            label = "Target Sessions / Batches",
                                            placeholder = "Select target sessions",
                                            selectedPills = selectedPills,
                                            onRemovePill = { name ->
                                                val sess = options.sessions.find { it.name == name }
                                                val idToRemove = sess?.id ?: name
                                                onToggleSession(idToRemove)
                                            },
                                            onClick = { isSessionsSheetOpen = true },
                                        )

                                        if (isSessionsSheetOpen) {
                                            val groupedSessions = remember(options.sessions, options.availableSessions) {
                                                if (options.sessions.isNotEmpty()) {
                                                    options.sessions.groupBy { it.code ?: "General" }
                                                        .map { (dept, items) ->
                                                            PickerGroup(dept, items.map { PickerOption(it.id, it.name) })
                                                        }
                                                } else {
                                                    listOf(PickerGroup("Sessions", options.availableSessions.map { PickerOption(it, it) }))
                                                }
                                            }

                                            SearchableMultiSelectSheet(
                                                title = "Select Target Sessions",
                                                groups = groupedSessions,
                                                selectedIds = selectedSessions,
                                                onSelectionChanged = { set ->
                                                    set.forEach { id -> if (id !in selectedSessions) onToggleSession(id) }
                                                    selectedSessions.forEach { id -> if (id !in set) onToggleSession(id) }
                                                },
                                                onApply = {},
                                                onDismiss = { isSessionsSheetOpen = false },
                                            )
                                        }
                                    }
                                } else {
                                    // Student
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "Uploads go to your session's CR review queue before peers can see them.",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }
                            }

                            // Description Input
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Description",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = onDescriptionChange,
                                    placeholder = { Text("Optional note for readers...") },
                                    minLines = 2,
                                    maxLines = 4,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            // Tags Input (48dp touch target on remove button)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Tags",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                                var newTagText by remember { mutableStateOf("") }
                                var isAddingTag by remember { mutableStateOf(false) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    tags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "#$tag",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                )
                                                IconButton(
                                                    onClick = { onRemoveTag(tag) },
                                                    modifier = Modifier.size(48.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.Close,
                                                        contentDescription = "Remove tag $tag",
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (!isAddingTag) {
                                        OutlinedButton(
                                            onClick = { isAddingTag = true },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text(
                                                "+ Add tag",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            )
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            OutlinedTextField(
                                                value = newTagText,
                                                onValueChange = { newTagText = it },
                                                placeholder = { Text("tag") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.width(120.dp),
                                            )
                                            Button(
                                                onClick = {
                                                    if (newTagText.isNotBlank()) {
                                                        onAddTag(newTagText.trim().removePrefix("#"))
                                                        newTagText = ""
                                                        isAddingTag = false
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                                            ) {
                                                Text("Add")
                                            }
                                            IconButton(
                                                onClick = {
                                                    newTagText = ""
                                                    isAddingTag = false
                                                },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(Icons.Outlined.Close, contentDescription = "Cancel tag")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Previews (Warm Paper Light & Pine Charcoal Dark)
// ---------------------------------------------------------------------------

private val previewCourses = listOf(
    EntityRef(id = "c1", name = "CSE-301 Operating Systems"),
    EntityRef(id = "c2", name = "CSE-302 Database Management Systems"),
    EntityRef(id = "c3", name = "CSE-303 Computer Networks"),
)

private val previewFolders = listOf(
    FolderItem(id = "f1", name = "Midterm Notes", resourceCount = 4, createdAt = "2026-11-20T00:00:00Z", updatedAt = "2026-11-20T00:00:00Z"),
    FolderItem(id = "f2", name = "Lab Reports", resourceCount = 2, createdAt = "2026-11-20T00:00:00Z", updatedAt = "2026-11-20T00:00:00Z"),
)

@Preview(name = "Upload - Essentials Light (Warm Paper)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun UploadEssentialsLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        UploadResourceContent(
            options = UploadOptionsState(courses = previewCourses, folders = previewFolders),
            fileName = "",
            fileSizeBytes = 0L,
            mimeType = null,
            fileError = null,
            title = "",
            onTitleChange = {},
            selectedCourse = previewCourses.first(),
            onCourseChange = {},
            selectedType = ResourceType.NOTES,
            onTypeChange = {},
            selectedCategory = null,
            onCategoryChange = {},
            showMoreOptions = false,
            onToggleMoreOptions = {},
            selectedFolder = null,
            onFolderChange = {},
            selectedAudience = "COLLEGE",
            onAudienceChange = {},
            selectedSessions = emptySet(),
            onToggleSession = {},
            description = "",
            onDescriptionChange = {},
            tags = emptyList(),
            onAddTag = {},
            onRemoveTag = {},
            isProtected = false,
            onProtectedChange = {},
            onPickFileClick = {},
            onClearFileClick = {},
            onSubmitClick = {},
            onCloseClick = {},
        )
    }
}

@Preview(name = "Upload - Office Protected Lock Light (Warm Paper)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun UploadOfficeProtectedLockPreview() {
    NoteKoiTheme(darkTheme = false) {
        UploadResourceContent(
            options = UploadOptionsState(courses = previewCourses, folders = previewFolders),
            fileName = "Operating_Systems_Lecture_04.pptx",
            fileSizeBytes = 14_800_000L,
            mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            fileError = null,
            title = "OS Virtual Memory & Paging Slides",
            onTitleChange = {},
            selectedCourse = previewCourses.first(),
            onCourseChange = {},
            selectedType = ResourceType.SLIDES,
            onTypeChange = {},
            selectedCategory = null,
            onCategoryChange = {},
            showMoreOptions = true,
            onToggleMoreOptions = {},
            selectedFolder = previewFolders.first(),
            onFolderChange = {},
            selectedAudience = "COLLEGE",
            onAudienceChange = {},
            selectedSessions = emptySet(),
            onToggleSession = {},
            description = "Slides covering Chapter 8: Demand paging and page replacement algorithms.",
            onDescriptionChange = {},
            tags = listOf("OperatingSystems", "Slides", "Midterm"),
            onAddTag = {},
            onRemoveTag = {},
            isProtected = false,
            onProtectedChange = {},
            onPickFileClick = {},
            onClearFileClick = {},
            onSubmitClick = {},
            onCloseClick = {},
        )
    }
}

@Preview(name = "Upload - CR Dark (Pine Charcoal)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun UploadCrDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        UploadResourceContent(
            options = UploadOptionsState(
                courses = previewCourses,
                folders = previewFolders,
                isCr = true,
                availableSessions = listOf("CSE 2023-24", "CSE 2022-23"),
            ),
            fileName = "Database_Systems_Normalization_Notes.pdf",
            fileSizeBytes = 8_400_000L,
            mimeType = "application/pdf",
            fileError = null,
            title = "DBMS 1NF to BCNF Complete Handwritten Notes",
            onTitleChange = {},
            selectedCourse = previewCourses[1],
            onCourseChange = {},
            selectedType = ResourceType.NOTES,
            onTypeChange = {},
            selectedCategory = null,
            onCategoryChange = {},
            showMoreOptions = true,
            onToggleMoreOptions = {},
            selectedFolder = previewFolders.first(),
            onFolderChange = {},
            selectedAudience = "COLLEGE",
            onAudienceChange = {},
            selectedSessions = setOf("CSE 2023-24"),
            onToggleSession = {},
            description = "Complete lecture summary for Database normalization.",
            onDescriptionChange = {},
            tags = listOf("DBMS", "Normalization"),
            onAddTag = {},
            onRemoveTag = {},
            isProtected = true,
            onProtectedChange = {},
            onPickFileClick = {},
            onClearFileClick = {},
            onSubmitClick = {},
            onCloseClick = {},
        )
    }
}

@Preview(name = "Upload - File Too Large Light (Warm Paper)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun UploadFileTooLargePreview() {
    NoteKoiTheme(darkTheme = false) {
        UploadResourceContent(
            options = UploadOptionsState(courses = previewCourses, folders = previewFolders),
            fileName = "Giant_Lecture_Recording_Archive.pdf",
            fileSizeBytes = 54_200_000L,
            mimeType = "application/pdf",
            fileError = "File exceeds the 50 MB limit.",
            title = "Full Course PDF Archive",
            onTitleChange = {},
            selectedCourse = previewCourses.first(),
            onCourseChange = {},
            selectedType = ResourceType.BOOK,
            onTypeChange = {},
            selectedCategory = null,
            onCategoryChange = {},
            showMoreOptions = false,
            onToggleMoreOptions = {},
            selectedFolder = null,
            onFolderChange = {},
            selectedAudience = "COLLEGE",
            onAudienceChange = {},
            selectedSessions = emptySet(),
            onToggleSession = {},
            description = "",
            onDescriptionChange = {},
            tags = emptyList(),
            onAddTag = {},
            onRemoveTag = {},
            isProtected = false,
            onProtectedChange = {},
            onPickFileClick = {},
            onClearFileClick = {},
            onSubmitClick = {},
            onCloseClick = {},
        )
    }
}
