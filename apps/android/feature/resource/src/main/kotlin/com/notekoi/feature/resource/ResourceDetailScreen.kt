package com.notekoi.feature.resource

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.notekoi.core.database.DownloadedFileEntity
import com.notekoi.core.model.*
import com.notekoi.core.ui.components.NoteKoiErrorState
import com.notekoi.core.ui.components.NoteKoiLoadingState
import com.notekoi.core.ui.components.NoteKoiModalBottomSheet
import com.notekoi.core.ui.components.NoteKoiSelectorField
import com.notekoi.core.ui.components.NoteKoiStatusBadge
import com.notekoi.core.ui.components.PickerGroup
import com.notekoi.core.ui.components.PickerOption
import com.notekoi.core.ui.components.ProtectedBadge
import com.notekoi.core.ui.components.SearchableMultiSelectSheet
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.components.NoteKoiSubScreenTopBar
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.core.ui.theme.NoteKoiViewerTheme
import com.notekoi.core.ui.theme.NoteKoiViewerTokens
import com.notekoi.core.ui.theme.noteKoiCardContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceDetailScreen(
    resourceId: String,
    onBack: () -> Unit,
    autoPreview: Boolean = false,
    viewModel: ResourceDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(resourceId) {
        viewModel.load(resourceId)
        if (autoPreview) {
            viewModel.openPreview(resourceId)
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(state.externalOpenRequest) {
        val req = state.externalOpenRequest ?: return@LaunchedEffect
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(req.uri, req.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
            viewModel.clearExternalOpenRequest()
        } catch (_: ActivityNotFoundException) {
            viewModel.showExternalOpenError("No app installed on this device can open this Office document.")
        }
    }

    // Fullscreen in-app streaming viewer mode
    state.viewerState?.let { viewer ->
        InAppDocumentViewerScreen(
            viewer = viewer,
            userEmail = state.userEmail,
            onSaveOffline = { viewModel.saveOffline(viewer.resourceId, viewer.versionNo) },
            onOpenExternalOffice = { uri, mime -> viewModel.openExternalOffice(uri, mime) },
            onClose = viewModel::closePreview,
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            NoteKoiSubScreenTopBar(
                title = "Resource detail",
                onBack = onBack,
                applyStatusBarPadding = true,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading && state.detail == null && state.offlineFile == null -> {
                    NoteKoiLoadingState("Loading resource...")
                }
                state.errorMessage != null && state.detail == null && state.offlineFile == null -> {
                    NoteKoiErrorState(
                        message = state.errorMessage!!,
                        onRetry = { viewModel.load(resourceId) },
                    )
                }
                else -> {
                    ResourceDetailContent(
                        state = state,
                        onOpenPreview = { vNo -> viewModel.openPreview(resourceId, vNo) },
                        onSaveOffline = { vNo -> viewModel.saveOffline(resourceId, vNo) },
                        onToggleStats = viewModel::toggleStatsExpanded,
                        onSelectVersion = viewModel::setSelectedVersionNo,
                        onOpenEditMetadata = { viewModel.setEditMetadataVisible(true) },
                        onOpenUploadVersion = { viewModel.setUploadVersionVisible(true) },
                        onOpenPublishGrants = { viewModel.setPublishGrantsVisible(true) },
                        onOpenDeleteDialog = { viewModel.setDeleteDialogVisible(true) },
                        onOpenReportDialog = { viewModel.setReportDialogVisible(true) },
                    )
                }
            }

            // Modal Bottom Sheets
            if (state.isEditMetadataVisible && state.detail != null) {
                EditMetadataBottomSheet(
                    detail = state.detail!!,
                    folders = state.folders,
                    isActionLoading = state.isActionLoading,
                    onSave = { title, desc, tags, resType, folderId, isProt ->
                        viewModel.editMetadata(title, desc, tags, resType, folderId, isProt)
                    },
                    onDismiss = { viewModel.setEditMetadataVisible(false) },
                )
            }

            if (state.isUploadVersionVisible && state.detail != null) {
                UploadVersionBottomSheet(
                    detail = state.detail!!,
                    isTeacherOrCr = state.isTeacher || state.isCr,
                    isActionLoading = state.isActionLoading,
                    onUpload = { uri, fileName, mimeType ->
                        viewModel.uploadNewVersion(uri, fileName, mimeType)
                    },
                    onDismiss = { viewModel.setUploadVersionVisible(false) },
                )
            }

            if (state.isPublishGrantsVisible && state.detail != null) {
                LaunchedEffect(Unit) { viewModel.loadSessions() }
                PublishGrantsBottomSheet(
                    detail = state.detail!!,
                    availableSessions = state.availableSessions,
                    isCr = state.isCr,
                    isActionLoading = state.isActionLoading,
                    onPublish = { aud, sIds -> viewModel.publishResource(aud, sIds) },
                    onPromote = viewModel::promoteResource,
                    onRevokePlatform = viewModel::revokePlatform,
                    onDismiss = { viewModel.setPublishGrantsVisible(false) },
                )
            }

            if (state.isPromotionRequestSheetOpen && state.detail != null) {
                RequestPromotionBottomSheet(
                    detail = state.detail!!,
                    isRequested = state.isPromotionRequested,
                    isActionLoading = state.isActionLoading,
                    onRequest = { note -> viewModel.createPromotionRequest(note) },
                    onDismiss = { viewModel.openPromotionRequestSheet(false) },
                )
            }

            if (state.isDeleteDialogVisible && state.detail != null) {
                DeleteConfirmationBottomSheet(
                    detail = state.detail!!,
                    isCrOrTeacher = state.isCr || (state.isTeacher && state.isOwner),
                    isActionLoading = state.isActionLoading,
                    onConfirmDelete = { reason ->
                        viewModel.deleteResource(reason, onSuccess = onBack)
                    },
                    onDismiss = { viewModel.setDeleteDialogVisible(false) },
                )
            }

            if (state.isReportDialogVisible) {
                ReportBottomSheet(
                    isActionLoading = state.isActionLoading,
                    onSubmitReport = { reason -> viewModel.reportResource(reason) },
                    onDismiss = { viewModel.setReportDialogVisible(false) },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Stateless Resource Detail Content
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResourceDetailContent(
    state: ResourceDetailUiState,
    onOpenPreview: (Int?) -> Unit,
    onSaveOffline: (Int?) -> Unit,
    onToggleStats: () -> Unit,
    onSelectVersion: (Int?) -> Unit,
    onOpenEditMetadata: () -> Unit,
    onOpenUploadVersion: () -> Unit,
    onOpenPublishGrants: () -> Unit,
    onOpenDeleteDialog: () -> Unit,
    onOpenReportDialog: () -> Unit,
    onOpenPromotionRequestSheet: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clipboardManager = LocalClipboardManager.current
    val detail = state.detail
    val offline = state.offlineFile

    val activeTitle = detail?.title ?: offline?.title ?: "Resource"
    val activeCourse = detail?.course?.name ?: offline?.courseName ?: ""
    val activeMimeType = detail?.versions?.firstOrNull { it.id == detail.currentVersionId }?.mimeType
        ?: detail?.versions?.lastOrNull()?.mimeType
        ?: offline?.mimeType ?: "application/pdf"
    val isProtected = detail?.isProtected ?: offline?.isProtected ?: false
    val activeVersionNo = detail?.versions?.maxOfOrNull { it.versionNo } ?: offline?.versionNo ?: 1

    val fileBadge = when (activeMimeType) {
        "application/pdf" -> "PDF"
        "image/png" -> "PNG"
        "image/jpeg" -> "JPG"
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "DOCX"
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "PPTX"
        else -> "FILE"
    }

    val sizeBytes = detail?.versions?.firstOrNull { it.id == detail.currentVersionId }?.sizeBytes
        ?: offline?.sizeBytes ?: 0L
    val sizeText = if (sizeBytes > 0) {
        val mb = sizeBytes / (1024.0 * 1024.0)
        if (mb >= 1.0) String.format("%.1f MB", mb) else "${(sizeBytes / 1024).coerceAtLeast(1)} KB"
    } else ""

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Section 1: Summary Card (20dp rounded, 1dp border)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Course Code + Mono Metadata Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = activeCourse.ifEmpty { "COURSE" },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }

                    Text(
                        text = "$fileBadge • v$activeVersionNo${if (sizeText.isNotEmpty()) " • $sizeText" else ""}",
                        style = NoteKoiMonoStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                // Title
                Text(
                    text = activeTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    lineHeight = 26.sp,
                )

                // Uploader Metadata
                if (detail != null) {
                    Text(
                        text = "Uploaded by ${detail.uploader.name} • ${detail.college.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Status Badges Row (wraps cleanly when 4+ badges are shown)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (detail != null) {
                        val (label, icon) = when (detail.state) {
                            ResourceState.APPROVED -> "Approved" to Icons.Outlined.CheckCircle
                            ResourceState.PENDING -> "Pending" to Icons.Outlined.HourglassTop
                            ResourceState.IN_REVIEW -> "In review" to Icons.Outlined.Visibility
                            ResourceState.REJECTED -> "Rejected" to Icons.Outlined.ErrorOutline
                            ResourceState.DELETED -> "Deleted" to Icons.Outlined.Delete
                        }
                        NoteKoiStatusBadge(label = label, icon = icon)
                        AudiencePill(audience = detail.audience)
                    }
                    if (isProtected) {
                        ProtectedBadge()
                    }
                    if (state.isOfflineSaved) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Saved offline",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }

                // Outdated Offline Copy Notice
                if (state.isOutdatedOffline && offline != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Outdated offline copy",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = "Version v$activeVersionNo is live online. You have v${offline.versionNo} saved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Button(
                                onClick = { onSaveOffline(activeVersionNo) },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                            ) {
                                Text("Update")
                            }
                        }
                    }
                }

                // Description
                detail?.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp,
                    )
                }

                // Tags
                if (detail != null && detail.tags.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        detail.tags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Primary Action Row (View now + Save offline)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { onOpenPreview(state.selectedVersionNo) },
                enabled = !state.isDownloading,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp),
            ) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.isStreamingPreview) "Opening..." else "View now",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }

            OutlinedButton(
                onClick = { onSaveOffline(state.selectedVersionNo) },
                enabled = !state.isDownloading,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp),
            ) {
                Icon(
                    imageVector = if (state.isOfflineSaved && !state.isOutdatedOffline) Icons.Outlined.CheckCircle else Icons.Outlined.Download,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        state.isOutdatedOffline -> "Update offline"
                        state.isOfflineSaved -> "Saved offline"
                        else -> "Save offline"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
        }

        if (state.isStreamingPreview) {
            val progress = state.streamingProgress
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                )
            }
        }

        // Section 3: Owner-Only Statistics Card
        if (state.isOwner || state.isAdmin) {
            state.stats?.let { stats ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.BarChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "Resource statistics",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            Text(
                                "Owner only",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // 2x2 Metric Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatCard(
                                title = "Total views",
                                value = stats.totalViews.toString(),
                                subtitle = "${stats.uniqueViewers} unique",
                                subtitleColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            StatCard(
                                title = "Downloads",
                                value = stats.totalDownloads.toString(),
                                subtitle = "${stats.offlineSaves} offline saves",
                                subtitleColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        // Expandable breakdown toggle
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onToggleStats),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Per-version breakdown",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Icon(
                                    imageVector = if (state.isStatsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                )
                            }
                        }

                        AnimatedVisibility(visible = state.isStatsExpanded) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                stats.versionStats.forEach { vs ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text("v${vs.versionNo}", style = NoteKoiMonoStyle)
                                            Text(
                                                "${vs.views} views • ${vs.downloads} downloads",
                                                style = NoteKoiMonoStyle,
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

        // Section 4: Version History Card
        if (detail != null && detail.versions.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Version history",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        if (state.isOwner) {
                            TextButton(
                                onClick = onOpenUploadVersion,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New version")
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        detail.versions.forEach { ver ->
                            val isSelected = state.selectedVersionNo == ver.versionNo
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectVersion(if (isSelected) null else ver.versionNo) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                "v${ver.versionNo}",
                                                style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                                            )
                                            VersionStateBadge(state = ver.state)
                                        }
                                        Text(
                                            ver.mimeType ?: "File",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { onOpenPreview(ver.versionNo) },
                                            modifier = Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp),
                                        ) {
                                            Icon(Icons.Outlined.Visibility, contentDescription = "Preview version ${ver.versionNo}")
                                        }
                                        IconButton(
                                            onClick = { onSaveOffline(ver.versionNo) },
                                            modifier = Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp),
                                        ) {
                                            Icon(Icons.Outlined.Download, contentDescription = "Download version ${ver.versionNo}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 5: Secondary & Role Actions
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Owner folder management (Teachers & Platform Admins only)
            if (state.isOwner && state.canUsePersonalFolders) {
                val linkedFolder = state.folders.find { it.id == detail?.folderId }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenEditMetadata),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Folder: ${linkedFolder?.name ?: "Unassigned"}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Text(
                            text = "Edit metadata",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            } else if (state.isOwner) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenEditMetadata),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Edit resource details",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Text(
                            text = "Edit metadata",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // CR Request Platform Share to Teacher
            if (state.isCr && detail != null && detail.uploaderType == UploaderType.TEACHER && detail.state == ResourceState.APPROVED && (detail.audience == AudienceType.PERMITTED || detail.audience == AudienceType.COLLEGE)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPromotionRequestSheet),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.Upgrade, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Column {
                                Text(
                                    text = if (state.isPromotionRequested) "Platform share requested" else "Request platform share",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "Ask ${detail.uploader.name} to publish this lecture platform-wide",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            // Teacher or CR publish & grants
            if (state.isTeacher || state.isCr) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPublishGrants),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (state.isCr) "Promote / Change visibility" else "Publish & batch grants",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                    }
                }
            }

            // Action row: Report / Delete / Copy Link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenReportDialog,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Report")
                }

                if (state.isOwner || state.isCr) {
                    OutlinedButton(
                        onClick = onOpenDeleteDialog,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isCr) "Delete" else "Request delete")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(detail?.id ?: ""))
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy ID")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    subtitleColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = subtitleColor,
            )
        }
    }
}

@Composable
private fun AudiencePill(audience: AudienceType) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = audience.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun VersionStateBadge(state: VersionState) {
    val (bg, fg) = when (state) {
        VersionState.APPROVED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        VersionState.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        VersionState.IN_REVIEW -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        VersionState.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        VersionState.SUPERSEDED -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = state.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// In-App Streaming Document Viewer (FLAG_SECURE + Lazy PdfRenderer + Zoom)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppDocumentViewerScreen(
    viewer: StreamingViewerState,
    userEmail: String,
    onSaveOffline: () -> Unit,
    onOpenExternalOffice: (Uri, String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    BackHandler { onClose() }

    DisposableEffect(viewer.isProtected, viewer.previewFile) {
        val window = (context as? Activity)?.window
        if (viewer.isProtected) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (viewer.isProtected) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                viewer.previewFile.delete()
            }
        }
    }

    val isPdf = viewer.mimeType == "application/pdf"
    val isImage = viewer.mimeType.startsWith("image/")
    val pfdAndRenderer = remember(viewer.previewFile, isPdf) {
        if (!isPdf || !viewer.previewFile.exists()) null
        else runCatching {
            val pfd = ParcelFileDescriptor.open(viewer.previewFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            pfd to renderer
        }.getOrNull()
    }

    DisposableEffect(pfdAndRenderer) {
        onDispose {
            runCatching { pfdAndRenderer?.second?.close() }
            runCatching { pfdAndRenderer?.first?.close() }
        }
    }

    val totalPages = pfdAndRenderer?.second?.pageCount ?: 1
    var currentPage by remember(viewer.previewFile) { mutableIntStateOf(1) }

    val viewerColors = NoteKoiViewerTokens.colors
    InAppDocumentViewerChrome(
        title = viewer.title,
        courseCode = viewer.courseCode,
        versionNo = viewer.versionNo,
        isProtected = viewer.isProtected,
        isOfflineSaved = viewer.isOfflineSaved,
        currentPage = currentPage,
        totalPages = totalPages,
        onSaveOffline = if (!viewer.isProtected && !viewer.isOfflineSaved) onSaveOffline else null,
        onClose = onClose,
    ) {
        when {
            viewer.externalOfficeUri != null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = viewerColors.surface,
                        border = BorderStroke(1.dp, viewerColors.surfaceBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                tint = viewerColors.accent,
                                modifier = Modifier.size(48.dp),
                            )
                            Text(
                                text = viewer.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = viewerColors.onSurface,
                            )
                            Text(
                                text = "${viewer.courseCode} • v${viewer.versionNo} • Office document ready",
                                style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                                color = viewerColors.onSurfaceMuted,
                            )
                            Button(
                                onClick = { onOpenExternalOffice(viewer.externalOfficeUri, viewer.mimeType) },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Open in Office app", fontWeight = FontWeight.Bold)
                            }
                            if (!viewer.isOfflineSaved) {
                                OutlinedButton(
                                    onClick = onSaveOffline,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, viewerColors.controlBorder),
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Save offline", color = viewerColors.onSurface, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            isImage -> {
                var imageBitmap by remember(viewer.previewFile) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(viewer.previewFile) {
                    imageBitmap = withContext(Dispatchers.IO) {
                        val path = viewer.previewFile.absolutePath
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(path, bounds)
                        var sampleSize = 1
                        while (bounds.outWidth / sampleSize > 1600 || bounds.outHeight / sampleSize > 2400) {
                            sampleSize *= 2
                        }
                        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sampleSize })
                    }
                }
                var scale by remember { mutableFloatStateOf(1f) }
                var offsetX by remember { mutableFloatStateOf(0f) }
                var offsetY by remember { mutableFloatStateOf(0f) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        scale = 2.5f
                                    }
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                if (nextScale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    imageBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = viewer.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offsetX,
                                    translationY = offsetY,
                                ),
                        )
                    } ?: CircularProgressIndicator(color = viewerColors.accent)
                    if (viewer.isProtected && userEmail.isNotBlank()) {
                        ViewerIdentityWatermark(userEmail = userEmail)
                    }
                }
            }
            pfdAndRenderer != null -> {
                val renderer = pfdAndRenderer.second
                // Bound cached bitmap bytes, rather than the number of pages: page sizes vary widely.
                val pageCache = remember(renderer) {
                    object : LruCache<Int, Bitmap>(24 * 1024) {
                        override fun sizeOf(key: Int, value: Bitmap): Int =
                            (value.allocationByteCount / 1024).coerceAtLeast(1)
                    }
                }
                val displayWidth = context.resources.displayMetrics.widthPixels.coerceAtMost(1600)
                val listState = rememberLazyListState()
                var zoomScale by remember { mutableFloatStateOf(1f) }

                LaunchedEffect(listState.firstVisibleItemIndex) {
                    currentPage = (listState.firstVisibleItemIndex + 1).coerceIn(1, totalPages)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    zoomScale = if (zoomScale > 1.2f) 1f else 2f
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                zoomScale = (zoomScale * zoom).coerceIn(1f, 3f)
                            }
                        },
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        items(totalPages, key = { it }) { index ->
                            var pageBitmap by remember(renderer, index) {
                                mutableStateOf(pageCache.get(index))
                            }
                            LaunchedEffect(renderer, index) {
                                if (pageBitmap == null) {
                                    val rendered = withContext(Dispatchers.IO) {
                                        synchronized(renderer) {
                                            renderer.openPage(index).use { page ->
                                                val scaleFactor = minOf(
                                                    2f,
                                                    displayWidth / page.width.toFloat(),
                                                    2400f / page.height.toFloat(),
                                                )
                                                val bmp = Bitmap.createBitmap(
                                                    (page.width * scaleFactor).toInt().coerceAtLeast(1),
                                                    (page.height * scaleFactor).toInt().coerceAtLeast(1),
                                                    Bitmap.Config.ARGB_8888,
                                                )
                                                bmp.eraseColor(android.graphics.Color.WHITE)
                                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                                bmp
                                            }
                                        }
                                    }
                                    pageCache.put(index, rendered)
                                    pageBitmap = rendered
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(viewerColors.pagePaper, RoundedCornerShape(12.dp))
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val bmp = pageBitmap
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Page ${index + 1}",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(360.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }
                                if (viewer.isProtected && userEmail.isNotBlank()) {
                                    ViewerIdentityWatermark(userEmail = userEmail)
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Unable to render document", color = viewerColors.onSurface)
                }
            }
        }
    }
}

@Composable
private fun ViewerIdentityWatermark(userEmail: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "NOTEKOI PROTECTED • $userEmail",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
            color = Color.Black.copy(alpha = 0.08f),
            modifier = Modifier.rotate(-25f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InAppDocumentViewerChrome(
    title: String,
    courseCode: String,
    versionNo: Int,
    isProtected: Boolean,
    isOfflineSaved: Boolean,
    currentPage: Int,
    totalPages: Int,
    onSaveOffline: (() -> Unit)?,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    NoteKoiViewerTheme {
    val viewerColors = NoteKoiViewerTokens.colors
    Scaffold(
        containerColor = viewerColors.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = viewerColors.surface,
                    titleContentColor = viewerColors.onSurface,
                    navigationIconContentColor = viewerColors.onSurface,
                ),
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$courseCode • v$versionNo • Page $currentPage / ${totalPages.coerceAtLeast(1)}",
                            style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                            color = viewerColors.onSurfaceMuted,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close viewer")
                    }
                },
                actions = {
                    if (onSaveOffline != null && !isProtected) {
                        IconButton(
                            onClick = onSaveOffline,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Download,
                                contentDescription = "Save offline",
                                tint = viewerColors.accent,
                            )
                        }
                    }
                    if (isProtected) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = viewerColors.protectedBadgeBg,
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = viewerColors.protectedBadgeFg,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "No export",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = viewerColors.protectedBadgeFg,
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (isProtected) {
                Surface(
                    color = viewerColors.protectedBannerBg,
                    contentColor = viewerColors.protectedBannerFg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Security,
                            contentDescription = null,
                            tint = viewerColors.protectedBannerFg,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "FLAG_SECURE • Encrypted AES-256-GCM • Screenshots blocked",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = viewerColors.protectedBannerFg,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                content()
            }

            Surface(
                color = viewerColors.surface,
                border = BorderStroke(1.dp, viewerColors.surfaceBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isOfflineSaved) Icons.Outlined.CheckCircle else Icons.Outlined.CloudQueue,
                            contentDescription = null,
                            tint = viewerColors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isOfflineSaved) "Saved offline" else "Streaming preview",
                            style = MaterialTheme.typography.labelMedium,
                            color = viewerColors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Text(
                        text = "Page $currentPage of ${totalPages.coerceAtLeast(1)}",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                        color = viewerColors.onSurfaceMuted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
    }
}

// ---------------------------------------------------------------------------
// Bottom Sheets: Edit Metadata, Upload Version, Publish Grants, Delete, Report
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMetadataBottomSheet(
    detail: ResourceDetail,
    folders: List<FolderItem>,
    isActionLoading: Boolean,
    onSave: (String, String?, List<String>, String, String?, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(detail.title) }
    var description by remember { mutableStateOf(detail.description ?: "") }
    var tags by remember { mutableStateOf(detail.tags.joinToString(", ")) }
    var resourceType by remember { mutableStateOf(detail.resourceType) }
    var folderId by remember { mutableStateOf(detail.folderId) }
    var isProtected by remember { mutableStateOf(detail.isProtected) }

    val activeVersion = detail.versions.firstOrNull { it.id == detail.currentVersionId } ?: detail.versions.lastOrNull()
    val isOfficeFile = when (activeVersion?.mimeType) {
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> true
        else -> false
    }

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Edit metadata", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Tags (comma separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            )

            // Resource Type Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Resource type", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ResourceType.entries.forEach { type ->
                        FilterChip(
                            selected = resourceType == type.name,
                            onClick = { resourceType = type.name },
                            label = { Text(type.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
            }

            // Folder Assignment
            if (folders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Folder assignment", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = folderId == null,
                            onClick = { folderId = null },
                            label = { Text("Unassigned") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                        folders.forEach { f ->
                            FilterChip(
                                selected = folderId == f.id,
                                onClick = { folderId = f.id },
                                label = { Text(f.name) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }
                }
            }

            // Protected Toggle (Strictly disabled for Office files)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Protect document (FLAG_SECURE)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                if (isOfficeFile) {
                                    "Protected vault viewing requires PDF or images. Office documents (.docx, .pptx) cannot be encrypted in-app."
                                } else {
                                    "Restricts viewing to NoteKoi with screenshots and external exports blocked."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOfficeFile) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = isProtected && !isOfficeFile,
                            onCheckedChange = { if (!isOfficeFile) isProtected = it },
                            enabled = !isOfficeFile,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val parsedTags = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(title, description.takeIf { it.isNotBlank() }, parsedTags, resourceType, folderId, if (isOfficeFile) false else isProtected)
                },
                enabled = title.isNotBlank() && !isActionLoading,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Save changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadVersionBottomSheet(
    detail: ResourceDetail,
    isTeacherOrCr: Boolean,
    isActionLoading: Boolean,
    onUpload: (Uri, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf("") }
    var selectedMimeType by remember { mutableStateOf("application/pdf") }

    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedMimeType = context.contentResolver.getType(uri) ?: "application/pdf"
            selectedFileName = uri.lastPathSegment ?: "new_version.pdf"
        }
    }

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
            Text("Upload new version", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))

            // Notice about review pipeline
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isTeacherOrCr) {
                        "New version will be published immediately (APPROVED)."
                    } else {
                        "New version will enter CR review (PENDING). The current approved version remains live until approved."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }

            if (detail.isProtected) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "This resource is Protected: only PDF or image files up to 50 MB are allowed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // File selection
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { launcher.launch("*/*") },
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedUri != null) selectedFileName else "Select replacement file",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (selectedUri != null) selectedMimeType else "Tap to browse local device",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Button(
                onClick = {
                    selectedUri?.let { uri -> onUpload(uri, selectedFileName, selectedMimeType) }
                },
                enabled = selectedUri != null && !isActionLoading,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Upload version")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublishGrantsBottomSheet(
    detail: ResourceDetail,
    availableSessions: List<EntityRef> = emptyList(),
    isCr: Boolean,
    isActionLoading: Boolean,
    onPublish: (String, List<String>) -> Unit,
    onPromote: () -> Unit,
    onRevokePlatform: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedAudience by remember { mutableStateOf(detail.audience.name) }
    var selectedSessionIds by remember { mutableStateOf<Set<String>>(detail.grants.map { it.sessionId }.toSet()) }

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
            Text(
                text = if (isCr) "Promote / Change visibility" else "Publish & batch grants",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )

            // Audience chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Audience visibility", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("PRIVATE", "COLLEGE", "PERMITTED", "PLATFORM").forEach { aud ->
                        FilterChip(
                            selected = selectedAudience == aud,
                            onClick = { selectedAudience = aud },
                            label = { Text(aud.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
            }

            // Permitted batch grants selector (100+ Scale)
            if (selectedAudience == "PERMITTED") {
                var isSessionsSheetOpen by remember { mutableStateOf(false) }

                val selectedPills = selectedSessionIds.map { id ->
                    availableSessions.find { it.id == id }?.name
                        ?: detail.grants.find { it.sessionId == id }?.sessionName
                        ?: id
                }

                NoteKoiSelectorField(
                    label = "Batch grants (for Permitted)",
                    placeholder = "Select target sessions",
                    selectedPills = selectedPills,
                    onRemovePill = { name ->
                        val sessId = availableSessions.find { it.name == name }?.id
                            ?: detail.grants.find { it.sessionName == name }?.sessionId
                            ?: name
                        selectedSessionIds = selectedSessionIds - sessId
                    },
                    onClick = { isSessionsSheetOpen = true },
                )

                if (isSessionsSheetOpen) {
                    val groupedSessions = remember(availableSessions, detail.grants) {
                        val groups = availableSessions.groupBy { it.code ?: "Sessions" }
                        groups.map { (deptName, items) ->
                            PickerGroup(deptName, items.map { PickerOption(it.id, it.name) })
                        }.ifEmpty {
                            listOf(PickerGroup("Grants", detail.grants.map { PickerOption(it.sessionId, it.sessionName) }))
                        }
                    }

                    SearchableMultiSelectSheet(
                        title = "Select Target Sessions",
                        groups = groupedSessions,
                        selectedIds = selectedSessionIds,
                        onSelectionChanged = { selectedSessionIds = it },
                        onApply = {},
                        onDismiss = { isSessionsSheetOpen = false },
                    )
                }
            }

            // CR Promote or Revoke Platform CTA
            if (isCr) {
                if (detail.audience.name != "PLATFORM") {
                    OutlinedButton(
                        onClick = onPromote,
                        enabled = !isActionLoading,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Public, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Promote to PLATFORM")
                    }
                } else {
                    OutlinedButton(
                        onClick = onRevokePlatform,
                        enabled = !isActionLoading,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Undo, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Revoke PLATFORM visibility")
                    }
                }
            }

            Button(
                onClick = { onPublish(selectedAudience, selectedSessionIds.toList()) },
                enabled = !isActionLoading,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
            ) {
                Text("Save visibility & grants", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestPromotionBottomSheet(
    detail: ResourceDetail,
    isRequested: Boolean,
    isActionLoading: Boolean,
    onRequest: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var noteText by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Request Platform Share",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "This request goes directly to ${detail.uploader.name}.",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "Only the instructor can publish their lecture materials platform-wide across all colleges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note for instructor (optional)") },
                placeholder = { Text("e.g. Helpful for students across all colleges preparing for final exams.") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = { onRequest(noteText.takeIf { it.isNotBlank() }) },
                enabled = !isActionLoading && !isRequested,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
            ) {
                Icon(Icons.Outlined.Upgrade, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isRequested) "Platform share requested" else "Send request to Teacher",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteConfirmationBottomSheet(
    detail: ResourceDetail,
    isCrOrTeacher: Boolean,
    isActionLoading: Boolean,
    onConfirmDelete: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }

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
            Text(
                text = if (isCrOrTeacher) "Delete resource" else "Request resource deletion",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )

            Text(
                text = if (isCrOrTeacher) {
                    "Are you sure you want to delete \"${detail.title}\"? This action will remove the resource from the course."
                } else {
                    "Students must provide a reason to request deletion from the batch CR. Current files remain live until approved."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!isCrOrTeacher) {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason for deletion request") },
                    placeholder = { Text("e.g., Obsolete lecture notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                )
            }

            Button(
                onClick = { onConfirmDelete(reason.trim().takeIf { it.isNotEmpty() }) },
                enabled = (isCrOrTeacher || reason.trim().length >= 3) && !isActionLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp),
            ) {
                Text(if (isCrOrTeacher) "Confirm deletion" else "Submit deletion request")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportBottomSheet(
    isActionLoading: Boolean,
    onSubmitReport: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    val quickChips = listOf(
        "Unreadable / blurry scan",
        "Wrong course or category",
        "Copyright infringement",
        "Inappropriate content",
    )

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
            Text("Report resource", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))

            Text(
                "Select a reason or provide details for the moderation review queue.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickChips.forEach { chip ->
                    FilterChip(
                        selected = reason == chip,
                        onClick = { reason = chip },
                        label = { Text(chip) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Details") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = { onSubmitReport(reason.trim()) },
                enabled = reason.trim().length >= 3 && !isActionLoading,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Submit report")
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Android Studio Previews
// ---------------------------------------------------------------------------

private val previewSampleDetail = ResourceDetail(
    id = "r1",
    title = "Graph Algorithms — Sir's Slides",
    description = "Comprehensive lecture slides covering BFS, DFS, Dijkstra, Bellman-Ford, and Floyd-Warshall with proofs and examples.",
    tags = listOf("algorithms", "graphs", "midterm"),
    resourceType = "SLIDES",
    audience = AudienceType.COLLEGE,
    isProtected = true,
    folderId = "f1",
    state = ResourceState.APPROVED,
    uploaderType = UploaderType.TEACHER,
    collegeId = "c1",
    departmentId = "d1",
    courseId = "c1",
    createdAt = "2026-11-20T10:00:00Z",
    updatedAt = "2026-11-25T14:30:00Z",
    uploader = EntityRef("u1", "Dr. Mahmudul Hasan"),
    college = EntityRef("c1", "Rajshahi College"),
    department = EntityRef("d1", "Computer Science"),
    course = EntityRef("c1", "CSE-3101"),
    currentVersionId = "v2",
    versions = listOf(
        ResourceVersionView("v1", 1, VersionState.SUPERSEDED, null, "2026-11-20T10:00:00Z", "application/pdf", 3200000L, false),
        ResourceVersionView("v2", 2, VersionState.APPROVED, null, "2026-11-25T14:30:00Z", "application/pdf", 4404019L, true),
    ),
    grants = listOf(
        ResourceGrant("s1", "CSE 2022-23"),
        ResourceGrant("s2", "CSE 2023-24"),
    ),
)

private val previewSampleStats = ResourceStatsResponse(
    resourceId = "r1",
    totalViews = 184,
    uniqueViewers = 46,
    totalDownloads = 89,
    offlineSaves = 32,
    lastViewedAt = "2026-11-29T18:00:00Z",
    versionStats = listOf(
        ResourceVersionStat(versionNo = 1, views = 52, downloads = 28),
        ResourceVersionStat(versionNo = 2, views = 132, downloads = 61),
    ),
)

private val previewSampleFolders = listOf(
    FolderItem(id = "f1", name = "Midterm Preparation", parentId = null, courseId = "c1", depth = 0, state = FolderState.ACTIVE, resourceCount = 4, createdAt = "2026-11-20", updatedAt = "2026-11-20"),
    FolderItem(id = "f2", name = "Lab Sheets", parentId = null, courseId = "c1", depth = 0, state = FolderState.ACTIVE, resourceCount = 2, createdAt = "2026-11-20", updatedAt = "2026-11-20"),
)

@Preview(name = "Resource Detail - Owner Light (Warm Paper)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun ResourceDetailOwnerLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        ResourceDetailContent(
            state = ResourceDetailUiState(
                detail = previewSampleDetail,
                stats = previewSampleStats,
                folders = previewSampleFolders,
                isOwner = true,
                isTeacher = true,
                isOfflineSaved = true,
                isStatsExpanded = true,
            ),
            onOpenPreview = {},
            onSaveOffline = {},
            onToggleStats = {},
            onSelectVersion = {},
            onOpenEditMetadata = {},
            onOpenUploadVersion = {},
            onOpenPublishGrants = {},
            onOpenDeleteDialog = {},
            onOpenReportDialog = {},
        )
    }
}

@Preview(name = "Resource Detail - Student Dark (Pine Charcoal)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun ResourceDetailStudentDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        ResourceDetailContent(
            state = ResourceDetailUiState(
                detail = previewSampleDetail.copy(isProtected = false),
                offlineFile = DownloadedFileEntity(
                    resourceId = "r1",
                    title = previewSampleDetail.title,
                    courseName = "CSE-3101",
                    mimeType = "application/pdf",
                    sizeBytes = 3200000L,
                    versionNo = 1,
                    latestKnownVersionNo = 2,
                    isProtected = false,
                    savedAtEpochMs = 1732900000000L,
                ),
                isOwner = false,
                isOfflineSaved = true,
                isOutdatedOffline = true,
            ),
            onOpenPreview = {},
            onSaveOffline = {},
            onToggleStats = {},
            onSelectVersion = {},
            onOpenEditMetadata = {},
            onOpenUploadVersion = {},
            onOpenPublishGrants = {},
            onOpenDeleteDialog = {},
            onOpenReportDialog = {},
        )
    }
}

@Preview(name = "InAppDocumentViewerProtectedPreview", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun InAppDocumentViewerProtectedPreview() {
    NoteKoiTheme(darkTheme = true) {
        val viewerColors = NoteKoiViewerTokens.colors
    InAppDocumentViewerChrome(
            title = "Graph Algorithms — Sir's Slides",
            courseCode = "CSE-3101",
            versionNo = 2,
            isProtected = true,
            isOfflineSaved = false,
            currentPage = 2,
            totalPages = 14,
            onSaveOffline = null,
            onClose = {},
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .background(NoteKoiViewerTokens.colors.pagePaper, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Page 2 rendered via PdfRenderer",
                    style = MaterialTheme.typography.bodyLarge,
                    color = NoteKoiViewerTokens.colors.pageInk,
                )
                ViewerIdentityWatermark(userEmail = "student@notekoi.com")
            }
        }
    }
}

@Preview(name = "Publish & Grants Sheet Preview", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun PublishAndGrantsSheetPreview() {
    NoteKoiTheme(darkTheme = false) {
        PublishGrantsBottomSheet(
            detail = previewSampleDetail,
            isCr = false,
            isActionLoading = false,
            onPublish = { _, _ -> },
            onPromote = {},
            onRevokePlatform = {},
            onDismiss = {},
        )
    }
}
