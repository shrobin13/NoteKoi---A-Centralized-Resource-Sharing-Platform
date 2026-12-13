package com.notekoi.feature.admin

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notekoi.core.model.AudienceType
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.ResourceListItem
import com.notekoi.core.model.ResourceState
import com.notekoi.core.model.ResourceType
import com.notekoi.core.model.UploaderType
import com.notekoi.core.network.AuditLogItem
import com.notekoi.core.network.CollegeAdminItem
import com.notekoi.core.network.RoleAssignmentItem
import com.notekoi.core.network.TeacherDirectoryItem
import com.notekoi.core.ui.components.CompactRowTagSpec
import com.notekoi.core.ui.components.FileRowAction
import com.notekoi.core.ui.components.FileRowTagTone
import com.notekoi.core.ui.components.NoteKoiCompactListRow
import com.notekoi.core.ui.components.NoteKoiEmptyState
import com.notekoi.core.ui.components.NoteKoiErrorState
import com.notekoi.core.ui.components.NoteKoiFileActionsSheet
import com.notekoi.core.ui.components.NoteKoiFileRow
import com.notekoi.core.ui.components.NoteKoiLoadingState
import com.notekoi.core.ui.components.NoteKoiModalBottomSheet
import com.notekoi.core.ui.components.NoteKoiRowActionsSheet
import com.notekoi.core.ui.components.NoteKoiSelectorField
import com.notekoi.core.ui.components.PaginatedFooter
import com.notekoi.core.ui.components.PickerGroup
import com.notekoi.core.ui.components.PickerOption
import com.notekoi.core.ui.components.ResourceInfoBottomSheet
import com.notekoi.core.ui.components.SearchableSingleSelectSheet
import com.notekoi.core.ui.components.buildFileActionSubtitle
import com.notekoi.core.ui.components.fileTypeBadgeFor
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme
import kotlinx.serialization.json.JsonNull

// =============================================================================
// 8. ADMIN_SUBADMINS — Sub Admin Appointments & Emergency Replacement
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSubAdminsScreen(
    state: AdminGovernanceUiState,
    onSelectCollegeFilter: (EntityRef?) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onRevokeSubAdmin: (String, String) -> Unit,
    onOpenAppointSheet: () -> Unit,
    onDismissAppointSheet: () -> Unit,
    onSelectAppointCollege: (EntityRef) -> Unit,
    onAppointTeacherSearchChange: (String) -> Unit,
    onSelectAppointTeacher: (TeacherDirectoryItem) -> Unit,
    onSetAppointEmergency: (Boolean) -> Unit,
    onSetAppointExpiresAt: (String) -> Unit,
    onSetAppointReason: (String) -> Unit,
    onSubmitAppoint: () -> Unit,
) {
    var showCollegeFilterPicker by remember { mutableStateOf(false) }
    var revokeTarget by remember { mutableStateOf<RoleAssignmentItem?>(null) }
    var actionTarget by remember { mutableStateOf<RoleAssignmentItem?>(null) }
    var detailTarget by remember { mutableStateOf<RoleAssignmentItem?>(null) }

    actionTarget?.let { assignment ->
        val isEmergency = assignment.appointmentType.equals("EMERGENCY", ignoreCase = true)
        NoteKoiRowActionsSheet(
            title = assignment.name,
            subtitle = "${assignment.college?.name ?: "College"} · ${assignment.email}",
            leadingBadge = if (isEmergency) "EMG" else "SUB",
            badgeTone = if (isEmergency) FileRowTagTone.ERROR else FileRowTagTone.PRIMARY,
            actions = listOf(
                FileRowAction(
                    id = "details",
                    label = "Details",
                    icon = Icons.Outlined.Info,
                    onClick = { detailTarget = assignment },
                ),
                FileRowAction(
                    id = "revoke",
                    label = "Revoke Sub Admin",
                    icon = Icons.Outlined.PersonRemove,
                    isDestructive = true,
                    onClick = { revokeTarget = assignment },
                ),
            ),
            onDismiss = { actionTarget = null },
        )
    }

    detailTarget?.let { assignment ->
        val isEmergency = assignment.appointmentType.equals("EMERGENCY", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { detailTarget = null },
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = assignment.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(assignment.email, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "College: ${assignment.college?.name ?: "—"}",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Appointment: ${if (isEmergency) "EMERGENCY" else "STANDARD"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isEmergency) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Assigned: ${formatAdminShortDate(assignment.assignedAt)}",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    assignment.expiresAt?.let { expiry ->
                        Text(
                            text = "Expires: ${formatAdminShortDate(expiry)}",
                            style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { detailTarget = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Close")
                }
            },
        )
    }

    if (showCollegeFilterPicker) {
        val allOption = PickerOption(
            id = "__ALL__",
            title = "All Colleges",
            subtitle = "Show Sub Admins across the platform",
        )
        val options = listOf(allOption) + state.activeColleges.map { college ->
            PickerOption(
                id = college.id,
                title = college.name,
                subtitle = "${college.departmentCount} depts · ${college.studentCount} students",
            )
        }
        SearchableSingleSelectSheet(
            title = "College Filter",
            groups = listOf(PickerGroup("Colleges", options)),
            selectedId = state.subAdminCollegeFilter?.id ?: "__ALL__",
            onSelect = { opt ->
                if (opt.id == "__ALL__") {
                    onSelectCollegeFilter(null)
                } else {
                    onSelectCollegeFilter(EntityRef(opt.id, opt.title))
                }
            },
            onDismiss = { showCollegeFilterPicker = false },
            totalCount = options.size,
        )
    }

    revokeTarget?.let { role ->
        AdminJustificationSheet(
            title = "Revoke Sub Admin",
            description = "Revoking ${role.name}'s Sub Admin role for ${role.college?.name ?: "their college"} immediately ends college-wide governance access.",
            confirmLabel = "Revoke Role",
            isDestructive = true,
            minLength = 5,
            maxLength = 500,
            onConfirm = { reason ->
                onRevokeSubAdmin(role.id, reason)
                revokeTarget = null
            },
            onDismiss = { revokeTarget = null },
        )
    }

    if (state.appointSheet.isOpen) {
        AppointSubAdminSheet(
            sheet = state.appointSheet,
            colleges = state.activeColleges,
            onSelectCollege = onSelectAppointCollege,
            onTeacherSearchChange = onAppointTeacherSearchChange,
            onSelectTeacher = onSelectAppointTeacher,
            onSetEmergency = onSetAppointEmergency,
            onSetExpiresAt = onSetAppointExpiresAt,
            onSetReason = onSetAppointReason,
            onSubmit = onSubmitAppoint,
            onDismiss = onDismissAppointSheet,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NoteKoiSelectorField(
                label = "College Scope",
                selectedTitle = state.subAdminCollegeFilter?.name ?: "All Colleges",
                onClick = { showCollegeFilterPicker = true },
            )
            Button(
                onClick = onOpenAppointSheet,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Appoint Sub Admin")
            }
        }

        when {
            state.isSubAdminsLoading -> NoteKoiLoadingState("Loading Sub Admins...")
            state.subAdminsError != null -> NoteKoiErrorState(state.subAdminsError, onRetry = onRefresh)
            else -> {
                PullToRefreshBox(
                    isRefreshing = state.isSubAdminsRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (state.visibleSubAdmins.isEmpty()) {
                        NoteKoiEmptyState(
                            title = "No active Sub Admins",
                            description = "Tap 'Appoint Sub Admin' to assign an active teacher to govern a college.",
                            icon = Icons.Outlined.SupervisorAccount,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(state.visibleSubAdmins, key = { it.id }) { assignment ->
                                val isEmergency = assignment.appointmentType.equals("EMERGENCY", ignoreCase = true)
                                val tags = buildList {
                                    add(
                                        CompactRowTagSpec(
                                            label = assignment.college?.name ?: "College",
                                            tone = FileRowTagTone.PRIMARY,
                                        ),
                                    )
                                    add(
                                        CompactRowTagSpec(
                                            label = if (isEmergency) "EMERGENCY" else "STANDARD",
                                            tone = if (isEmergency) FileRowTagTone.ERROR else FileRowTagTone.SECONDARY,
                                        ),
                                    )
                                    assignment.expiresAt?.let { expiry ->
                                        add(
                                            CompactRowTagSpec(
                                                label = "Exp ${formatAdminShortDate(expiry)}",
                                                tone = FileRowTagTone.TERTIARY,
                                            ),
                                        )
                                    }
                                }
                                NoteKoiCompactListRow(
                                    leadingBadge = if (isEmergency) "EMG" else "SUB",
                                    badgeTone = if (isEmergency) FileRowTagTone.ERROR else FileRowTagTone.PRIMARY,
                                    title = assignment.name,
                                    subtitle = "${assignment.email} · Assigned ${formatAdminShortDate(assignment.assignedAt)}",
                                    tags = tags,
                                    onClick = { detailTarget = assignment },
                                    onMoreClick = { actionTarget = assignment },
                                )
                            }

                            item(key = "subadmins_footer") {
                                PaginatedFooter(
                                    isLoading = false,
                                    hasMore = state.subAdminsHasMore,
                                    onRetry = onLoadMore,
                                    endOfListText = "End of Sub Admins (${state.allSubAdmins.size})",
                                )
                                LaunchedEffect(state.visibleSubAdmins.size, state.subAdminsHasMore) {
                                    if (state.subAdminsHasMore) {
                                        onLoadMore()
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointSubAdminSheet(
    sheet: AppointSubAdminSheetState,
    colleges: List<CollegeAdminItem>,
    onSelectCollege: (EntityRef) -> Unit,
    onTeacherSearchChange: (String) -> Unit,
    onSelectTeacher: (TeacherDirectoryItem) -> Unit,
    onSetEmergency: (Boolean) -> Unit,
    onSetExpiresAt: (String) -> Unit,
    onSetReason: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showCollegePicker by remember { mutableStateOf(false) }
    var showTeacherPicker by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (showCollegePicker) {
        val options = colleges.map { c ->
            PickerOption(
                id = c.id,
                title = c.name,
                subtitle = "${c.departmentCount} depts · ${c.studentCount} students",
            )
        }
        SearchableSingleSelectSheet(
            title = "Select College",
            groups = listOf(PickerGroup("Active Colleges", options)),
            selectedId = sheet.selectedCollege?.id,
            onSelect = { opt -> onSelectCollege(EntityRef(opt.id, opt.title)) },
            onDismiss = { showCollegePicker = false },
            totalCount = options.size,
        )
    }

    if (showTeacherPicker) {
        val options = sheet.teachers.map { t ->
            val depts = if (t.departments.isEmpty()) "No departments" else t.departments.joinToString(", ") { it.name }
            PickerOption(
                id = t.userId,
                title = t.name,
                subtitle = "${t.email} · $depts",
            )
        }
        SearchableSingleSelectSheet(
            title = "Select Active Teacher",
            groups = listOf(PickerGroup(sheet.selectedCollege?.name ?: "Teachers", options)),
            selectedId = sheet.selectedTeacher?.userId,
            searchQuery = sheet.teacherSearchQuery,
            onQueryChange = onTeacherSearchChange,
            onSelect = { opt ->
                sheet.teachers.firstOrNull { it.userId == opt.id }?.let(onSelectTeacher)
            },
            onDismiss = { showTeacherPicker = false },
            totalCount = options.size,
        )
    }

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Appoint Sub Admin",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            NoteKoiSelectorField(
                label = "College",
                selectedTitle = sheet.selectedCollege?.name,
                placeholder = "Select target college",
                onClick = { showCollegePicker = true },
            )

            NoteKoiSelectorField(
                label = if (sheet.isTeachersLoading) "Teacher (loading...)" else "Active Teacher",
                selectedTitle = sheet.selectedTeacher?.let { "${it.name} (${it.email})" },
                placeholder = when {
                    sheet.selectedCollege == null -> "Select a college first"
                    sheet.isTeachersLoading -> "Loading verified teachers..."
                    sheet.teachers.isEmpty() -> "No active teachers found in college"
                    else -> "Choose active teacher (${sheet.teachers.size})"
                },
                enabled = sheet.selectedCollege != null && !sheet.isTeachersLoading,
                onClick = { showTeacherPicker = true },
            )

            Surface(
                color = if (sheet.emergency) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (sheet.emergency) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Emergency Force Replace",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (sheet.emergency) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Supersedes existing college Sub Admin",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (sheet.emergency) {
                                    MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Switch(
                            checked = sheet.emergency,
                            onCheckedChange = onSetEmergency,
                        )
                    }
                    if (sheet.emergency) {
                        Text(
                            text = "Emergency replacement revokes the current Sub Admin immediately and writes a permanent audit log (reason min 5 chars).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = sheet.expiresAt,
                onValueChange = onSetExpiresAt,
                label = { Text("Expires At (optional)") },
                placeholder = { Text("YYYY-MM-DD") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = sheet.reason,
                onValueChange = onSetReason,
                label = {
                    Text(
                        if (sheet.emergency) "Emergency Justification (min 5 chars)"
                        else "Appointment Note (optional)",
                    )
                },
                placeholder = { Text("Reason recorded in audit log...") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            sheet.inlineError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = onSubmit,
                enabled = !sheet.isSubmitting && sheet.selectedCollege != null && sheet.selectedTeacher != null,
                shape = RoundedCornerShape(10.dp),
                colors = if (sheet.emergency) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
            ) {
                Text(
                    text = when {
                        sheet.isSubmitting -> "Submitting..."
                        sheet.emergency -> "Force Replace Sub Admin"
                        else -> "Appoint Sub Admin"
                    },
                )
            }
        }
    }
}

// =============================================================================
// 9. ADMIN_OVERRIDES — Audited Resource Overrides & Force Delete
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminOverridesScreen(
    state: AdminGovernanceUiState,
    onSearchChange: (String) -> Unit,
    onSelectCollegeFilter: (EntityRef?) -> Unit,
    onSelectDepartmentFilter: (EntityRef?) -> Unit,
    onSelectAudienceFilter: (String) -> Unit,
    onSelectStateFilter: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenResource: (String) -> Unit,
    onClearOverrideError: () -> Unit,
    onOverrideResource: (
        item: ResourceListItem,
        justification: String,
        newTitle: String,
        newDescription: String?,
        newTags: List<String>,
        newResourceType: String,
        newAudience: String,
        newState: String,
        onSuccess: () -> Unit,
    ) -> Unit,
    onForceDeleteResource: (String, String, () -> Unit) -> Unit,
) {
    var showFiltersSheet by remember { mutableStateOf(false) }
    var showCollegePicker by remember { mutableStateOf(false) }
    var showDeptPicker by remember { mutableStateOf(false) }
    var showAudiencePicker by remember { mutableStateOf(false) }
    var detailsTarget by remember { mutableStateOf<ResourceListItem?>(null) }
    var overrideTarget by remember { mutableStateOf<ResourceListItem?>(null) }
    var deleteTarget by remember { mutableStateOf<ResourceListItem?>(null) }
    var actionTarget by remember { mutableStateOf<ResourceListItem?>(null) }

    actionTarget?.let { item ->
        NoteKoiFileActionsSheet(
            title = item.title,
            subtitle = buildFileActionSubtitle(item),
            fileTypeBadge = fileTypeBadgeFor(item.mimeType, item.resourceType),
            isProtected = item.isProtected,
            actions = listOf(
                FileRowAction(
                    id = "details",
                    label = "Details & provenance",
                    icon = Icons.Outlined.Info,
                    onClick = { detailsTarget = item },
                ),
                FileRowAction(
                    id = "open",
                    label = "Open resource",
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    onClick = { onOpenResource(item.id) },
                ),
                FileRowAction(
                    id = "override",
                    label = "Override metadata & state",
                    icon = Icons.Outlined.Tune,
                    onClick = {
                        onClearOverrideError()
                        overrideTarget = item
                    },
                ),
                FileRowAction(
                    id = "force_delete",
                    label = "Force Delete",
                    icon = Icons.Outlined.DeleteOutline,
                    isDestructive = true,
                    onClick = { deleteTarget = item },
                ),
            ),
            onDismiss = { actionTarget = null },
        )
    }

    var draftCollege by remember(showFiltersSheet) { mutableStateOf(state.resourceCollegeFilter) }
    var draftDept by remember(showFiltersSheet) { mutableStateOf(state.resourceDeptFilter) }
    var draftAudience by remember(showFiltersSheet) { mutableStateOf(state.resourceAudienceFilter) }

    val audienceLabel = mapOf(
        "ALL" to "All audiences",
        "PLATFORM" to "Platform",
        "COLLEGE" to "College",
        "PERMITTED" to "Permitted",
        "PRIVATE" to "Private",
    )

    if (showCollegePicker) {
        val allOption = PickerOption("__ALL__", "All colleges")
        val options = listOf(allOption) + state.activeColleges.map { PickerOption(it.id, it.name) }
        SearchableSingleSelectSheet(
            title = "College Filter",
            groups = listOf(PickerGroup("Colleges", options)),
            selectedId = draftCollege?.id ?: "__ALL__",
            onSelect = { opt ->
                draftCollege = if (opt.id == "__ALL__") null else EntityRef(opt.id, opt.title)
            },
            onDismiss = { showCollegePicker = false },
            totalCount = options.size,
        )
    }

    if (showDeptPicker) {
        val allOption = PickerOption("__ALL__", "All departments")
        val options = listOf(allOption) + state.activeDepartments.map { PickerOption(it.id, it.name) }
        SearchableSingleSelectSheet(
            title = "Department Filter",
            groups = listOf(PickerGroup("Departments", options)),
            selectedId = draftDept?.id ?: "__ALL__",
            onSelect = { opt ->
                draftDept = if (opt.id == "__ALL__") null else EntityRef(opt.id, opt.title)
            },
            onDismiss = { showDeptPicker = false },
            totalCount = options.size,
        )
    }

    if (showAudiencePicker) {
        val options = listOf(
            PickerOption("ALL", "All audiences"),
            PickerOption("PLATFORM", "Platform"),
            PickerOption("COLLEGE", "College"),
            PickerOption("PERMITTED", "Permitted"),
            PickerOption("PRIVATE", "Private"),
        )
        SearchableSingleSelectSheet(
            title = "Audience Filter",
            groups = listOf(PickerGroup("Audiences", options)),
            selectedId = draftAudience,
            onSelect = { opt -> draftAudience = opt.id },
            onDismiss = { showAudiencePicker = false },
            totalCount = options.size,
        )
    }

    if (showFiltersSheet) {
        AdminFilterBottomSheet(
            onDismiss = { showFiltersSheet = false },
            onReset = {
                draftCollege = null
                draftDept = null
                draftAudience = "ALL"
            },
            onApply = {
                if (draftCollege?.id != state.resourceCollegeFilter?.id) onSelectCollegeFilter(draftCollege)
                if (draftDept?.id != state.resourceDeptFilter?.id) onSelectDepartmentFilter(draftDept)
                if (draftAudience != state.resourceAudienceFilter) onSelectAudienceFilter(draftAudience)
                showFiltersSheet = false
            },
            applyLabel = "Show results",
        ) {
            NoteKoiSelectorField(
                label = "College",
                selectedTitle = draftCollege?.name ?: "All colleges",
                onClick = { showCollegePicker = true },
            )
            NoteKoiSelectorField(
                label = "Department",
                selectedTitle = draftDept?.name ?: "All departments",
                onClick = { showDeptPicker = true },
            )
            NoteKoiSelectorField(
                label = "Audience",
                selectedTitle = audienceLabel[draftAudience] ?: "All audiences",
                onClick = { showAudiencePicker = true },
            )
        }
    }

    detailsTarget?.let { item ->
        ResourceInfoBottomSheet(
            item = item,
            onOpenResource = onOpenResource,
            onDismiss = { detailsTarget = null },
            secondaryActionLabel = "Override",
            onSecondaryAction = {
                onClearOverrideError()
                overrideTarget = item
            },
        )
    }

    overrideTarget?.let { item ->
        AdminOverrideResourceSheet(
            item = item,
            isMutating = state.isMutating,
            inlineError = state.overrideInlineError,
            onSubmit = { justification, newTitle, newDesc, newTags, newType, newAud, newState ->
                onOverrideResource(
                    item,
                    justification,
                    newTitle,
                    newDesc,
                    newTags,
                    newType,
                    newAud,
                    newState,
                ) {
                    overrideTarget = null
                }
            },
            onDismiss = {
                onClearOverrideError()
                overrideTarget = null
            },
        )
    }

    deleteTarget?.let { item ->
        AdminJustificationSheet(
            title = "Force Soft-Delete Resource",
            description = "Soft-deleting \"${item.title}\" removes it from feeds and requires a mandatory audit justification (min 10 chars).",
            confirmLabel = "Force Delete",
            isDestructive = true,
            minLength = 10,
            maxLength = 1000,
            onConfirm = { justification ->
                onForceDeleteResource(item.id, justification) {
                    deleteTarget = null
                }
            },
            onDismiss = { deleteTarget = null },
        )
    }

    val activeChips = buildList {
        state.resourceCollegeFilter?.let { college ->
            add(AdminFilterChipSpec("college", college.name) { onSelectCollegeFilter(null) })
        }
        state.resourceDeptFilter?.let { dept ->
            add(AdminFilterChipSpec("dept", dept.name) { onSelectDepartmentFilter(null) })
        }
        if (state.resourceAudienceFilter != "ALL") {
            add(
                AdminFilterChipSpec(
                    "aud",
                    audienceLabel[state.resourceAudienceFilter] ?: state.resourceAudienceFilter,
                ) { onSelectAudienceFilter("ALL") },
            )
        }
    }

    val stateTabs = listOf(
        "ALL" to "All",
        "PENDING" to "Pending",
        "IN_REVIEW" to "In review",
        "APPROVED" to "Approved",
        "REJECTED" to "Rejected",
    )
    val selectedTabIndex = stateTabs.indexOfFirst { it.first == state.resourceStateFilter }.coerceAtLeast(0)
    val hasAnyFilter = state.resourceSearch.isNotBlank() ||
        activeChips.isNotEmpty() ||
        state.resourceStateFilter != "ALL"

    Column(modifier = Modifier.fillMaxSize()) {
        AdminFilterableSearchHeader(
            query = state.resourceSearch,
            onQueryChange = onSearchChange,
            placeholder = "Search title or tag",
            activeChips = activeChips,
            countText = null,
            onOpenFilters = { showFiltersSheet = true },
        )

        SecondaryScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
        ) {
            stateTabs.forEachIndexed { index, (key, label) ->
                Tab(
                    selected = index == selectedTabIndex,
                    onClick = { onSelectStateFilter(key) },
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (index == selectedTabIndex) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when {
            state.isResourcesLoading -> NoteKoiLoadingState("Loading resources...")
            state.resourcesError != null -> NoteKoiErrorState(state.resourcesError, onRetry = onRefresh)
            else -> {
                PullToRefreshBox(
                    isRefreshing = state.isResourcesRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (state.filteredResources.isEmpty()) {
                        NoteKoiEmptyState(
                            title = "No matching resources",
                            description = "Try a different search or clear your filters.",
                            icon = Icons.Outlined.Tune,
                            actionLabel = if (hasAnyFilter) "Clear filters" else null,
                            onAction = if (hasAnyFilter) {
                                {
                                    onSearchChange("")
                                    onSelectCollegeFilter(null)
                                    onSelectDepartmentFilter(null)
                                    onSelectAudienceFilter("ALL")
                                    onSelectStateFilter("ALL")
                                }
                            } else {
                                null
                            },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(state.filteredResources, key = { it.id }) { item ->
                                NoteKoiFileRow(
                                    item = item,
                                    showStatusTag = true,
                                    showAudienceTag = true,
                                    onClick = { onOpenResource(item.id) },
                                    onMoreClick = { actionTarget = item },
                                )
                            }

                            item(key = "overrides_footer") {
                                PaginatedFooter(
                                    isLoading = state.isResourcesLoadingMore,
                                    error = state.resourcesPaginationError,
                                    hasMore = state.resourcesHasMore,
                                    onRetry = onLoadMore,
                                    endOfListText = "End of resources (${state.resourcesTotal})",
                                )
                                LaunchedEffect(state.resources.size, state.resourcesHasMore) {
                                    if (state.resourcesHasMore && !state.isResourcesLoadingMore && state.resourcesPaginationError == null) {
                                        onLoadMore()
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminOverrideResourceSheet(
    item: ResourceListItem,
    isMutating: Boolean,
    inlineError: String?,
    onSubmit: (
        justification: String,
        newTitle: String,
        newDescription: String?,
        newTags: List<String>,
        newResourceType: String,
        newAudience: String,
        newState: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(item.id) { mutableStateOf(item.title) }
    var description by remember(item.id) { mutableStateOf(item.description.orEmpty()) }
    var tagsText by remember(item.id) { mutableStateOf(item.tags.joinToString(", ")) }
    var resourceType by remember(item.id) { mutableStateOf(item.resourceType) }
    var audience by remember(item.id) { mutableStateOf(item.audience.name) }
    var state by remember(item.id) { mutableStateOf(item.state.name) }
    var justification by remember(item.id) { mutableStateOf("") }

    val parsedTags = remember(tagsText) {
        tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(15)
    }
    val localError = remember(
        justification,
        title,
        description,
        parsedTags,
        resourceType,
        audience,
        state,
    ) {
        validateAdminOverride(
            justification = justification,
            originalTitle = item.title,
            newTitle = title,
            originalDescription = item.description,
            newDescription = description,
            originalTags = item.tags,
            newTags = parsedTags,
            originalResourceType = item.resourceType,
            newResourceType = resourceType,
            originalAudience = item.audience.name,
            newAudience = audience,
            originalState = item.state.name,
            newState = state,
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Override Resource",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${item.college?.name ?: "Platform"} · ${item.department.name} · ${item.course.name}",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text("Tags (comma-separated)") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Resource Type",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ResourceType.entries.forEach { type ->
                    FilterChip(
                        selected = resourceType == type.name,
                        onClick = { resourceType = type.name },
                        label = { Text(type.label) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }

            Text(
                text = "Audience",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AudienceType.entries.forEach { aud ->
                    FilterChip(
                        selected = audience == aud.name,
                        onClick = { audience = aud.name },
                        label = { Text(aud.label) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }

            Text(
                text = "State",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    ResourceState.PENDING,
                    ResourceState.IN_REVIEW,
                    ResourceState.APPROVED,
                    ResourceState.REJECTED,
                ).forEach { st ->
                    FilterChip(
                        selected = state == st.name,
                        onClick = { state = st.name },
                        label = { Text(st.label) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }

            val trimmedJustLen = justification.trim().length
            OutlinedTextField(
                value = justification,
                onValueChange = { if (it.length <= 1000) justification = it },
                label = { Text("Audit Justification (required)") },
                placeholder = { Text("Explain why this override is being applied...") },
                minLines = 3,
                maxLines = 5,
                isError = justification.isNotEmpty() && trimmedJustLen < 10,
                supportingText = {
                    Text(
                        text = "$trimmedJustLen / 1000 chars (min 10) · Logged immutably",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            val displayError = inlineError ?: if (justification.isNotEmpty()) localError else null
            displayError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = {
                    onSubmit(
                        justification.trim(),
                        title.trim(),
                        description.trim().takeIf { it.isNotEmpty() },
                        parsedTags,
                        resourceType,
                        audience,
                        state,
                    )
                },
                enabled = !isMutating && localError == null,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
            ) {
                Text(if (isMutating) "Applying..." else "Apply Override")
            }
        }
    }
}

// =============================================================================
// 10. ADMIN_AUDIT_LOGS — Immutable Audit Logs
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAuditLogsScreen(
    state: AdminGovernanceUiState,
    onSearchChange: (String) -> Unit,
    onSelectTargetType: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AdminSearchField(
                query = state.auditSearch,
                onQueryChange = onSearchChange,
                placeholder = "Search by action (e.g. RESOURCE_OVERRIDE)...",
            )
        }

        AdminFilterChipRow(
            options = listOf(
                "ALL" to "All Types",
                "RESOURCE" to "Resource",
                "USER_ROLE" to "Roles",
                "STUDENT_PROFILE" to "Students",
                "TEACHER_PROFILE" to "Teachers",
            ),
            selectedKey = state.auditTargetTypeFilter,
            onSelect = onSelectTargetType,
        )

        when {
            state.isAuditLoading -> NoteKoiLoadingState("Loading audit logs...")
            state.auditError != null -> NoteKoiErrorState(state.auditError, onRetry = onRefresh)
            else -> {
                PullToRefreshBox(
                    isRefreshing = state.isAuditRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (state.auditLogs.isEmpty()) {
                        NoteKoiEmptyState(
                            title = "No audit logs found",
                            description = "No immutable governance logs match your current action or target filter.",
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(state.auditLogs, key = { it.id }) { log ->
                                AuditLogCard(log = log)
                            }

                            item(key = "audit_footer") {
                                PaginatedFooter(
                                    isLoading = state.isAuditLoadingMore,
                                    error = state.auditPaginationError,
                                    hasMore = state.auditHasMore,
                                    onRetry = onLoadMore,
                                    endOfListText = "End of audit logs (${state.auditTotal})",
                                )
                                LaunchedEffect(state.auditLogs.size, state.auditHasMore) {
                                    if (state.auditHasMore && !state.isAuditLoadingMore && state.auditPaginationError == null) {
                                        onLoadMore()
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

@Composable
private fun AuditLogCard(log: AuditLogItem) {
    var expanded by remember(log.id) { mutableStateOf(false) }
    val resolvedTargetType = log.targetType ?: log.entityType
    val resolvedTargetId = (log.targetId ?: log.entityId).take(12)
    val actorDisplay = log.actor?.let { "${it.name} (${it.email ?: it.id.take(8)})" }
        ?: log.actorId?.let { "Actor ${it.take(10)}" }
        ?: "System"
    val metadataText = remember(log.metadata) {
        log.metadata?.takeIf { it != JsonNull }?.toString()
    }
    val hasExpandableDetails = !log.justification.isNullOrBlank() || metadataText != null

    val tags = buildList {
        add(CompactRowTagSpec(resolvedTargetType, FileRowTagTone.SECONDARY))
        if (!log.justification.isNullOrBlank()) {
            add(CompactRowTagSpec("Justification", FileRowTagTone.PRIMARY))
        }
        if (metadataText != null) {
            add(
                CompactRowTagSpec(
                    label = if (expanded) "Hide metadata" else "Metadata",
                    tone = FileRowTagTone.NEUTRAL,
                ),
            )
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        NoteKoiCompactListRow(
            leadingBadge = log.action.take(3).uppercase().ifBlank { "LOG" },
            badgeTone = FileRowTagTone.PRIMARY,
            title = log.action,
            subtitle = listOfNotNull(
                "By $actorDisplay",
                resolvedTargetId.takeIf { it.isNotBlank() }?.let { "Target $it" },
                formatAdminShortDate(log.createdAt),
            ).joinToString(" · "),
            tags = tags,
            showDivider = !(expanded && hasExpandableDetails),
            onClick = if (hasExpandableDetails) { { expanded = !expanded } } else null,
            onMoreClick = if (hasExpandableDetails) { { expanded = !expanded } } else null,
        )

        if (expanded && hasExpandableDetails) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 68.dp, end = 16.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                log.justification?.takeIf { it.isNotBlank() }?.let { reason ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "\"$reason\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                if (metadataText != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = metadataText,
                            style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
        }
    }
}

// =============================================================================
// PREVIEWS
// =============================================================================
@Preview(
    name = "Appoint Sub Admin (Emergency Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun AdminAppointSubAdminLightPreview() {
    val sampleCollege = CollegeAdminItem(
        id = "col-1",
        name = "Rajshahi College",
        isActive = true,
        departmentCount = 14,
        studentCount = 1850,
    )
    val sampleTeacher = TeacherDirectoryItem(
        profileId = "tp-1",
        userId = "u-1",
        name = "Dr. Ananya Rahman",
        email = "ananya.cse@rajshahicollege.edu",
        college = EntityRef("col-1", "Rajshahi College"),
        departments = listOf(EntityRef("d-1", "CSE"), EntityRef("d-2", "ICT")),
    )

    NoteKoiTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            AppointSubAdminSheet(
                sheet = AppointSubAdminSheetState(
                    isOpen = true,
                    selectedCollege = EntityRef("col-1", "Rajshahi College"),
                    selectedTeacher = sampleTeacher,
                    emergency = true,
                    expiresAt = "2027-06-30",
                    reason = "Previous Sub Admin on medical leave; urgent moderation handover.",
                    teachers = listOf(sampleTeacher),
                ),
                colleges = listOf(sampleCollege),
                onSelectCollege = {},
                onTeacherSearchChange = {},
                onSelectTeacher = {},
                onSetEmergency = {},
                onSetExpiresAt = {},
                onSetReason = {},
                onSubmit = {},
                onDismiss = {},
            )
        }
    }
}

@Preview(
    name = "Override Resource Sheet (Dark)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun AdminOverrideResourceSheetDarkPreview() {
    val sampleResource = ResourceListItem(
        id = "res-1",
        title = "CSE-301 Operating Systems Mid-Term Question Bank",
        description = "Compiled question bank from 2019-2025.",
        tags = listOf("os", "midterm", "cse-301"),
        resourceType = "QUESTION_BANK",
        audience = AudienceType.COLLEGE,
        isProtected = true,
        state = ResourceState.PENDING,
        uploaderType = UploaderType.TEACHER,
        collegeId = "col-1",
        createdAt = "2026-11-28T10:00:00Z",
        updatedAt = "2026-11-28T10:00:00Z",
        uploader = EntityRef("u-1", "Prof. Kamal Uddin"),
        college = EntityRef("col-1", "Dhaka College"),
        department = EntityRef("d-1", "Computer Science"),
        course = EntityRef("c-1", "Operating Systems"),
        versionNo = 2,
        mimeType = "application/pdf",
        sizeBytes = 2_450_000L,
    )

    NoteKoiTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            AdminOverrideResourceSheet(
                item = sampleResource,
                isMutating = false,
                inlineError = null,
                onSubmit = { _, _, _, _, _, _, _ -> },
                onDismiss = {},
            )
        }
    }
}
