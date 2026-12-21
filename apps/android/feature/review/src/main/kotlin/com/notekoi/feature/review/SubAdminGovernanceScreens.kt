package com.notekoi.feature.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.network.DeletionRequestItem
import com.notekoi.core.network.EscalationItem
import com.notekoi.core.network.EscalationResourceRef
import com.notekoi.core.network.EscalationSourceRef
import com.notekoi.core.network.ReportItem
import com.notekoi.core.network.RoleAssignmentItem
import com.notekoi.core.network.StudentDirectoryItem
import com.notekoi.core.network.TeacherDirectoryItem
import com.notekoi.core.network.VerificationCandidateItem
import com.notekoi.core.ui.components.CompactRowTagSpec
import com.notekoi.core.ui.components.FileRowAction
import com.notekoi.core.ui.components.FileRowTagTone
import com.notekoi.core.ui.components.NoteKoiCompactListRow
import com.notekoi.core.ui.components.NoteKoiEmptyState
import com.notekoi.core.ui.components.NoteKoiErrorState
import com.notekoi.core.ui.components.NoteKoiLoadingState
import com.notekoi.core.ui.components.NoteKoiModalBottomSheet
import com.notekoi.core.ui.components.NoteKoiRowActionsSheet
import com.notekoi.core.ui.components.NoteKoiSelectorField
import com.notekoi.core.ui.components.PaginatedFooter
import com.notekoi.core.ui.components.PickerGroup
import com.notekoi.core.ui.components.PickerOption
import com.notekoi.core.ui.components.SearchableMultiSelectSheet
import com.notekoi.core.ui.components.SearchableSingleSelectSheet
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme

// =============================================================================
// 1. SUBADMIN_TEACHER_VERIFICATION
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubAdminTeacherVerificationScreen(
    state: SubAdminGovernanceUiState,
    onRefresh: () -> Unit,
    onApproveTeacher: (String, List<String>) -> Unit,
    onRejectTeacher: (String, String) -> Unit,
) {
    var verifyTarget by remember { mutableStateOf<VerificationCandidateItem?>(null) }
    var rejectTarget by remember { mutableStateOf<VerificationCandidateItem?>(null) }

    verifyTarget?.let { teacher ->
        TeacherVerifySheet(
            teacher = teacher,
            collegeDepartments = state.collegeDepartments,
            onApprove = { selectedIds ->
                onApproveTeacher(teacher.profileId, selectedIds)
                verifyTarget = null
            },
            onRequestReject = {
                verifyTarget = null
                rejectTarget = teacher
            },
            onDismiss = { verifyTarget = null },
        )
    }

    rejectTarget?.let { teacher ->
        RejectReasonBottomSheet(
            title = "Reject Teacher",
            targetName = teacher.name,
            minLength = 5,
            onConfirm = { reason ->
                onRejectTeacher(teacher.profileId, reason)
                rejectTarget = null
            },
            onDismiss = { rejectTarget = null },
        )
    }

    PullToRefreshBox(
        isRefreshing = state.isPendingTeachersRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            state.isPendingTeachersLoading -> NoteKoiLoadingState("Loading pending teachers...")
            state.pendingTeachersError != null && state.pendingTeachers.isEmpty() -> NoteKoiErrorState(
                message = state.pendingTeachersError,
                onRetry = onRefresh,
            )
            state.pendingTeachers.isEmpty() -> NoteKoiEmptyState(
                title = "No pending teachers",
                description = "All teacher registrations for ${state.scope.collegeName ?: "your college"} have been reviewed.",
                icon = Icons.Outlined.VerifiedUser,
            )
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.pendingTeachers, key = { it.profileId }) { teacher ->
                        GovernanceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GovernancePillBadge(
                                    text = "TEACHER",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = formatShortDate(teacher.registeredAt),
                                    style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Text(
                                text = teacher.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )

                            Text(
                                text = teacher.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            val deptText = if (teacher.departments.isNotEmpty()) {
                                "Requested: ${teacher.departments.joinToString(", ") { it.name }}"
                            } else {
                                "Requested: No department specified"
                            }
                            Text(
                                text = deptText,
                                style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.primary,
                            )

                            Button(
                                onClick = { verifyTarget = teacher },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Review & Verify")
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
private fun TeacherVerifySheet(
    teacher: VerificationCandidateItem,
    collegeDepartments: List<EntityRef>,
    onApprove: (List<String>) -> Unit,
    onRequestReject: () -> Unit,
    onDismiss: () -> Unit,
) {
    val allDepts = remember(collegeDepartments, teacher.departments) {
        (collegeDepartments + teacher.departments).distinctBy { it.id }
    }
    var selectedDeptIds by remember(teacher.profileId) {
        mutableStateOf(teacher.departments.map { it.id }.toSet())
    }
    var showDeptMultiSheet by remember { mutableStateOf(false) }

    if (showDeptMultiSheet) {
        SearchableMultiSelectSheet(
            title = "College Departments",
            groups = listOf(
                PickerGroup(
                    title = teacher.college?.name ?: "College Departments",
                    items = allDepts.map { PickerOption(id = it.id, title = it.name) },
                ),
            ),
            selectedIds = selectedDeptIds,
            onSelectionChanged = { selectedDeptIds = it },
            onApply = { selectedDeptIds = it },
            onDismiss = { showDeptMultiSheet = false },
        )
    }

    val selectedDeptNames = remember(selectedDeptIds, allDepts) {
        allDepts.filter { it.id in selectedDeptIds }.map { it.name }
    }

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Verify Teacher",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "${teacher.name} • ${teacher.email}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            NoteKoiSelectorField(
                label = "Assigned Departments",
                selectedTitle = if (selectedDeptNames.isEmpty()) null else "${selectedDeptNames.size} departments assigned",
                placeholder = "Select 1 or more departments",
                selectedPills = selectedDeptNames,
                onRemovePill = { pillName ->
                    val idToRemove = allDepts.firstOrNull { it.name == pillName }?.id
                    if (idToRemove != null) {
                        selectedDeptIds = selectedDeptIds - idToRemove
                    }
                },
                onClick = { showDeptMultiSheet = true },
                isError = selectedDeptIds.isEmpty(),
                errorMessage = if (selectedDeptIds.isEmpty()) "Assign at least one department to approve." else null,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onRequestReject,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Reject")
                }
                Button(
                    onClick = { onApprove(selectedDeptIds.toList()) },
                    enabled = selectedDeptIds.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.4f).defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Approve Teacher")
                }
            }
        }
    }
}

// =============================================================================
// 2. SUBADMIN_ROLES (CR / Co-CR Roles + Appoint CR Sheet)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubAdminRolesScreen(
    state: SubAdminGovernanceUiState,
    onSelectRoleType: (String?) -> Unit,
    onSelectDeptFilter: (EntityRef?) -> Unit,
    onSelectSessionFilter: (EntityRef?) -> Unit,
    onRoleSessionSearchChange: (String) -> Unit,
    onLoadMoreRoleSessions: () -> Unit,
    onRefresh: () -> Unit,
    onRevokeRole: (String, String) -> Unit,
    onOpenAppointSheet: () -> Unit,
    onDismissAppointSheet: () -> Unit,
    onSelectAppointDept: (EntityRef) -> Unit,
    onAppointSessionSearchChange: (String) -> Unit,
    onLoadMoreAppointSessions: () -> Unit,
    onSelectAppointSession: (EntityRef) -> Unit,
    onAppointStudentSearchChange: (String) -> Unit,
    onSelectAppointStudent: (StudentDirectoryItem) -> Unit,
    onSelectAppointRoleType: (String) -> Unit,
    onAppointReasonChange: (String) -> Unit,
    onSubmitAppoint: () -> Unit,
) {
    var revokeTarget by remember { mutableStateOf<RoleAssignmentItem?>(null) }
    var actionTarget by remember { mutableStateOf<RoleAssignmentItem?>(null) }
    var detailTarget by remember { mutableStateOf<RoleAssignmentItem?>(null) }
    var showDeptFilterSheet by remember { mutableStateOf(false) }
    var showSessionFilterSheet by remember { mutableStateOf(false) }

    actionTarget?.let { role ->
        val badgeTone = when (role.role) {
            UserRoleType.CR -> FileRowTagTone.PRIMARY
            UserRoleType.CO_CR -> FileRowTagTone.SECONDARY
            else -> FileRowTagTone.NEUTRAL
        }
        val batchLabel = listOfNotNull(role.department?.name, role.session?.name)
            .joinToString(" · ")
            .ifBlank { role.scope }
        val rowActions = buildList {
            add(
                FileRowAction(
                    id = "details",
                    label = "Details",
                    icon = Icons.Outlined.Info,
                    onClick = { detailTarget = role },
                ),
            )
            if (isBatchCrRole(role.role)) {
                add(
                    FileRowAction(
                        id = "revoke",
                        label = "Revoke Role",
                        icon = Icons.Outlined.PersonRemove,
                        isDestructive = true,
                        onClick = { revokeTarget = role },
                    ),
                )
            }
        }
        NoteKoiRowActionsSheet(
            title = role.name,
            subtitle = "$batchLabel · ${role.email}",
            leadingBadge = roleBadgeLabel(role.role),
            badgeTone = badgeTone,
            actions = rowActions,
            onDismiss = { actionTarget = null },
        )
    }

    detailTarget?.let { role ->
        val batchLabel = listOfNotNull(role.department?.name, role.session?.name)
            .joinToString(" · ")
            .ifBlank { role.scope }
        AlertDialog(
            onDismissRequest = { detailTarget = null },
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = role.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(role.email, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Role: ${role.role.name.replace("_", "-")} (${role.appointmentType.replace("_", " ")})",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Batch: $batchLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Assigned: ${formatShortDate(role.assignedAt)}",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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

    revokeTarget?.let { role ->
        RejectReasonBottomSheet(
            title = "Revoke ${role.role.name.replace("_", "-")} Role",
            targetName = role.name,
            minLength = 5,
            confirmLabel = "Revoke",
            promptDescription = "Provide a clear reason for revoking ${role.name}'s ${role.role.name.replace("_", "-")} role.",
            onConfirm = { reason ->
                onRevokeRole(role.id, reason)
                revokeTarget = null
            },
            onDismiss = { revokeTarget = null },
        )
    }

    if (showDeptFilterSheet) {
        SearchableSingleSelectSheet(
            title = "Filter by Department",
            groups = listOf(
                PickerGroup(
                    title = state.scope.collegeName ?: "Departments",
                    items = state.collegeDepartments.map { PickerOption(id = it.id, title = it.name) },
                ),
            ),
            selectedId = state.roleDeptFilter?.id,
            onSelect = { opt ->
                state.collegeDepartments.firstOrNull { it.id == opt.id }?.let(onSelectDeptFilter)
            },
            onDismiss = { showDeptFilterSheet = false },
        )
    }

    if (showSessionFilterSheet) {
        SearchableSingleSelectSheet(
            title = "Filter by Session",
            groups = listOf(
                PickerGroup(
                    title = state.roleDeptFilter?.name ?: "Sessions",
                    items = state.roleSessionOptions.map { PickerOption(id = it.id, title = it.name) },
                ),
            ),
            selectedId = state.roleSessionFilter?.id,
            onSelect = { opt ->
                state.roleSessionOptions.firstOrNull { it.id == opt.id }?.let(onSelectSessionFilter)
            },
            onDismiss = { showSessionFilterSheet = false },
            searchQuery = state.roleSessionSearchQuery,
            onQueryChange = onRoleSessionSearchChange,
            onLoadMore = onLoadMoreRoleSessions,
            hasMore = state.roleSessionHasMore,
            isLoadingMore = state.isRoleSessionLoadingMore,
        )
    }

    if (state.appointSheet.isOpen) {
        AppointCrSheet(
            collegeName = state.scope.collegeName,
            collegeDepartments = state.collegeDepartments,
            sheetState = state.appointSheet,
            onDismiss = onDismissAppointSheet,
            onSelectDept = onSelectAppointDept,
            onSessionSearchChange = onAppointSessionSearchChange,
            onLoadMoreSessions = onLoadMoreAppointSessions,
            onSelectSession = onSelectAppointSession,
            onStudentSearchChange = onAppointStudentSearchChange,
            onSelectStudent = onSelectAppointStudent,
            onSelectRoleType = onSelectAppointRoleType,
            onReasonChange = onAppointReasonChange,
            onSubmit = onSubmitAppoint,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Active Representatives (${state.roles.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Button(
                onClick = onOpenAppointSheet,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Icon(Icons.Outlined.PersonAddAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Appoint CR / Co-CR")
            }
        }

        GovernanceFilterRow(
            options = listOf("ALL" to "All", "CR" to "CR", "CO_CR" to "Co-CR"),
            selectedKey = state.roleTypeFilter ?: "ALL",
            onSelect = { key -> onSelectRoleType(if (key == "ALL") null else key) },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NoteKoiSelectorField(
                    label = "Department",
                    selectedTitle = state.roleDeptFilter?.name,
                    placeholder = "All departments",
                    onClick = { showDeptFilterSheet = true },
                    enabled = state.collegeDepartments.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
                NoteKoiSelectorField(
                    label = "Session",
                    selectedTitle = state.roleSessionFilter?.name,
                    placeholder = if (state.roleDeptFilter == null) "Pick dept" else "All sessions",
                    onClick = { showSessionFilterSheet = true },
                    enabled = state.roleDeptFilter != null,
                    modifier = Modifier.weight(1f),
                )
            }
            val filterHint = when {
                state.collegeDepartments.isEmpty() -> "No departments available for this college yet."
                state.collegeDepartments.size == 1 -> "Single department adopted — session filter is ready."
                state.roleDeptFilter == null -> "Select a department to enable session filtering."
                else -> null
            }
            if (filterHint != null) {
                Text(
                    text = filterHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if ((state.roleDeptFilter != null && state.collegeDepartments.size > 1) || state.roleSessionFilter != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = { onSelectDeptFilter(if (state.collegeDepartments.size == 1) state.collegeDepartments.first() else null) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Clear filters")
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isRolesRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isRolesLoading -> NoteKoiLoadingState("Loading CR & Co-CR roles...")
                state.rolesError != null && state.roles.isEmpty() -> NoteKoiErrorState(
                    message = state.rolesError,
                    onRetry = onRefresh,
                )
                state.roles.isEmpty() -> NoteKoiEmptyState(
                    title = "No active batch roles",
                    description = "Tap \"Appoint CR / Co-CR\" above to assign a verified student.",
                    icon = Icons.Outlined.AdminPanelSettings,
                )
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.roles, key = { it.id }) { role ->
                            val badgeTone = when (role.role) {
                                UserRoleType.CR -> FileRowTagTone.PRIMARY
                                UserRoleType.CO_CR -> FileRowTagTone.SECONDARY
                                else -> FileRowTagTone.NEUTRAL
                            }
                            val batchLabel = listOfNotNull(role.department?.name, role.session?.name)
                                .joinToString(" · ")
                                .ifBlank { role.scope }
                            NoteKoiCompactListRow(
                                leadingBadge = roleBadgeLabel(role.role),
                                badgeTone = badgeTone,
                                title = role.name,
                                subtitle = "$batchLabel · ${formatShortDate(role.assignedAt)}",
                                tags = listOf(
                                    CompactRowTagSpec(
                                        label = role.appointmentType.replace("_", " "),
                                        tone = FileRowTagTone.NEUTRAL,
                                    ),
                                ),
                                onClick = { detailTarget = role },
                                onMoreClick = { actionTarget = role },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointCrSheet(
    collegeName: String?,
    collegeDepartments: List<EntityRef>,
    sheetState: AppointCrSheetState,
    onDismiss: () -> Unit,
    onSelectDept: (EntityRef) -> Unit,
    onSessionSearchChange: (String) -> Unit,
    onLoadMoreSessions: () -> Unit,
    onSelectSession: (EntityRef) -> Unit,
    onStudentSearchChange: (String) -> Unit,
    onSelectStudent: (StudentDirectoryItem) -> Unit,
    onSelectRoleType: (String) -> Unit,
    onReasonChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    var showDeptSheet by remember { mutableStateOf(false) }
    var showSessionSheet by remember { mutableStateOf(false) }
    var showStudentSheet by remember { mutableStateOf(false) }

    if (showDeptSheet) {
        SearchableSingleSelectSheet(
            title = "Select Department",
            groups = listOf(
                PickerGroup(
                    title = collegeName ?: "Departments",
                    items = collegeDepartments.map { PickerOption(id = it.id, title = it.name) },
                ),
            ),
            selectedId = sheetState.department?.id,
            onSelect = { opt ->
                collegeDepartments.firstOrNull { it.id == opt.id }?.let(onSelectDept)
            },
            onDismiss = { showDeptSheet = false },
        )
    }

    if (showSessionSheet) {
        SearchableSingleSelectSheet(
            title = "Select Session",
            groups = listOf(
                PickerGroup(
                    title = sheetState.department?.name ?: "Sessions",
                    items = sheetState.sessionOptions.map { PickerOption(id = it.id, title = it.name) },
                ),
            ),
            selectedId = sheetState.session?.id,
            onSelect = { opt ->
                sheetState.sessionOptions.firstOrNull { it.id == opt.id }?.let(onSelectSession)
            },
            onDismiss = { showSessionSheet = false },
            searchQuery = sheetState.sessionSearchQuery,
            onQueryChange = onSessionSearchChange,
            totalCount = sheetState.sessionTotal.takeIf { it > 0 },
            onLoadMore = onLoadMoreSessions,
            hasMore = sheetState.sessionHasMore,
            isLoadingMore = sheetState.isSessionsLoadingMore,
        )
    }

    if (showStudentSheet) {
        SearchableSingleSelectSheet(
            title = "Select Verified Student",
            groups = listOf(
                PickerGroup(
                    title = "${sheetState.department?.name ?: ""} · ${sheetState.session?.name ?: ""}",
                    items = sheetState.studentOptions.map { st ->
                        PickerOption(
                            id = st.userId,
                            title = st.name,
                            subtitle = st.email,
                            badge = "Reg ${st.regNo}",
                        )
                    },
                ),
            ),
            selectedId = sheetState.student?.userId,
            onSelect = { opt ->
                sheetState.studentOptions.firstOrNull { it.userId == opt.id }?.let(onSelectStudent)
            },
            onDismiss = { showStudentSheet = false },
            searchQuery = sheetState.studentSearchQuery,
            onQueryChange = onStudentSearchChange,
        )
    }

    val modalSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = modalSheetState,
    ) {
        AppointCrSheetContent(
            collegeName = collegeName,
            sheetState = sheetState,
            onOpenDeptPicker = { showDeptSheet = true },
            onOpenSessionPicker = { showSessionSheet = true },
            onOpenStudentPicker = { showStudentSheet = true },
            onSelectRoleType = onSelectRoleType,
            onReasonChange = onReasonChange,
            onDismiss = onDismiss,
            onSubmit = onSubmit,
            departmentsAvailable = collegeDepartments.isNotEmpty(),
        )
    }
}

@Composable
internal fun AppointCrSheetContent(
    collegeName: String?,
    sheetState: AppointCrSheetState,
    onOpenDeptPicker: () -> Unit,
    onOpenSessionPicker: () -> Unit,
    onOpenStudentPicker: () -> Unit,
    onSelectRoleType: (String) -> Unit,
    onReasonChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    departmentsAvailable: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Appoint CR / Co-CR",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "Assign a verified student from ${collegeName ?: "your college"} to moderate a specific batch.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        NoteKoiSelectorField(
            label = "1. Department",
            selectedTitle = sheetState.department?.name,
            placeholder = if (departmentsAvailable) "Select department" else "Loading departments...",
            onClick = onOpenDeptPicker,
            enabled = departmentsAvailable,
        )

        NoteKoiSelectorField(
            label = "2. Session (100+ scale)",
            selectedTitle = sheetState.session?.name,
            placeholder = if (sheetState.department == null) "Select department first" else "Select batch session",
            onClick = onOpenSessionPicker,
            enabled = sheetState.department != null,
        )

        NoteKoiSelectorField(
            label = "3. Student",
            selectedTitle = sheetState.student?.let { "${it.name} (Reg ${it.regNo})" },
            placeholder = when {
                sheetState.session == null -> "Select session first"
                sheetState.isStudentsLoading -> "Loading students..."
                else -> "Select verified student"
            },
            onClick = onOpenStudentPicker,
            enabled = sheetState.session != null && !sheetState.isStudentsLoading,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Role",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth(),
            ) {
                SegmentedButton(
                    selected = sheetState.roleType == "CR",
                    onClick = { onSelectRoleType("CR") },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("CR (Primary)")
                }
                SegmentedButton(
                    selected = sheetState.roleType == "CO_CR",
                    onClick = { onSelectRoleType("CO_CR") },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Co-CR (Deputy)")
                }
            }
        }

        OutlinedTextField(
            value = sheetState.reason,
            onValueChange = onReasonChange,
            label = { Text("Appointment note (optional)") },
            placeholder = { Text("e.g. Elected batch representative for 2023-24") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        if (!sheetState.inlineError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = sheetState.inlineError,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 52.dp),
            ) {
                Text("Cancel")
            }
            Button(
                onClick = onSubmit,
                enabled = sheetState.department != null &&
                    sheetState.session != null &&
                    sheetState.student != null &&
                    !sheetState.isSubmitting,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.4f).defaultMinSize(minHeight = 52.dp),
            ) {
                if (sheetState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Appoint Role", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

// =============================================================================
// 3. SUBADMIN_STUDENTS (College Students Directory)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubAdminStudentsScreen(
    state: SubAdminGovernanceUiState,
    onSearchChange: (String) -> Unit,
    onSelectDeptFilter: (EntityRef?) -> Unit,
    onSelectSessionFilter: (EntityRef?) -> Unit,
    onClearFilters: () -> Unit,
    onSessionSearchChange: (String) -> Unit,
    onLoadMoreSessions: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
) {
    var showDeptSheet by remember { mutableStateOf(false) }
    var showSessionSheet by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<StudentDirectoryItem?>(null) }
    var detailTarget by remember { mutableStateOf<StudentDirectoryItem?>(null) }

    actionTarget?.let { student ->
        NoteKoiRowActionsSheet(
            title = student.name,
            subtitle = "${student.department.name} · ${student.session.name} · Reg ${student.regNo}",
            leadingBadge = student.name.trim().take(2).uppercase().ifBlank { "ST" },
            actions = listOf(
                FileRowAction(
                    id = "details",
                    label = "View Details",
                    icon = Icons.Outlined.Badge,
                    onClick = { detailTarget = student },
                ),
            ),
            onDismiss = { actionTarget = null },
        )
    }

    detailTarget?.let { student ->
        AlertDialog(
            onDismissRequest = { detailTarget = null },
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(student.email, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Registration No: ${student.regNo}",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "${student.department.name} · ${student.session.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (student.roles.isNotEmpty()) {
                        Text(
                            text = "Roles: ${student.roles.joinToString(", ") { it.role.name.replace("_", "-") }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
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

    if (showDeptSheet) {
        SearchableSingleSelectSheet(
            title = "Filter by Department",
            groups = listOf(
                PickerGroup(
                    title = state.scope.collegeName ?: "Departments",
                    items = state.collegeDepartments.map { PickerOption(id = it.id, title = it.name) },
                ),
            ),
            selectedId = state.studentDeptFilter?.id,
            onSelect = { opt ->
                state.collegeDepartments.firstOrNull { it.id == opt.id }?.let(onSelectDeptFilter)
            },
            onDismiss = { showDeptSheet = false },
        )
    }

    if (showSessionSheet) {
        SearchableSingleSelectSheet(
            title = "Filter by Session",
            groups = listOf(
                PickerGroup(
                    title = state.studentDeptFilter?.name ?: "Sessions",
                    items = state.studentSessionOptions.map { PickerOption(id = it.id, title = it.name) },
                ),
            ),
            selectedId = state.studentSessionFilter?.id,
            onSelect = { opt ->
                state.studentSessionOptions.firstOrNull { it.id == opt.id }?.let(onSelectSessionFilter)
            },
            onDismiss = { showSessionSheet = false },
            searchQuery = state.studentSessionSearchQuery,
            onQueryChange = onSessionSearchChange,
            onLoadMore = onLoadMoreSessions,
            hasMore = state.studentSessionHasMore,
            isLoadingMore = state.isStudentSessionLoadingMore,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GovernanceSearchField(
                query = state.studentSearchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Search students by name, email, or RegNo...",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NoteKoiSelectorField(
                    label = "Department",
                    selectedTitle = state.studentDeptFilter?.name,
                    placeholder = "All departments",
                    onClick = { showDeptSheet = true },
                    enabled = state.collegeDepartments.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
                NoteKoiSelectorField(
                    label = "Session",
                    selectedTitle = state.studentSessionFilter?.name,
                    placeholder = if (state.studentDeptFilter == null) "Pick dept" else "All sessions",
                    onClick = { showSessionSheet = true },
                    enabled = state.studentDeptFilter != null,
                    modifier = Modifier.weight(1f),
                )
            }

            val studentFilterHint = when {
                state.collegeDepartments.isEmpty() -> "No departments available for this college yet."
                state.collegeDepartments.size == 1 -> "Single department adopted — session filter is ready."
                state.studentDeptFilter == null -> "Select a department to enable session filtering."
                else -> null
            }
            if (studentFilterHint != null) {
                Text(
                    text = studentFilterHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if ((state.studentDeptFilter != null && state.collegeDepartments.size > 1) || state.studentSessionFilter != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onClearFilters,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Clear filters")
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isStudentsRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isStudentsLoading -> NoteKoiLoadingState("Loading college students...")
                state.studentsError != null && state.students.isEmpty() -> NoteKoiErrorState(
                    message = state.studentsError,
                    onRetry = onRefresh,
                )
                state.students.isEmpty() -> NoteKoiEmptyState(
                    title = "No students found",
                    description = "Try clearing your search or department/session filters.",
                    icon = Icons.Outlined.School,
                )
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.students, key = { it.profileId }) { student ->
                            val tags = buildList {
                                add(CompactRowTagSpec("Reg ${student.regNo}", FileRowTagTone.NEUTRAL))
                                student.roles.forEach { roleSummary ->
                                    add(
                                        CompactRowTagSpec(
                                            label = roleSummary.role.name.replace("_", "-"),
                                            tone = FileRowTagTone.SECONDARY,
                                        ),
                                    )
                                }
                            }
                            NoteKoiCompactListRow(
                                leadingBadge = student.name.trim().take(2).uppercase().ifBlank { "ST" },
                                title = student.name,
                                subtitle = "${student.department.name} · ${student.session.name} · ${student.email}",
                                tags = tags,
                                onClick = { detailTarget = student },
                                onMoreClick = { actionTarget = student },
                            )
                        }

                        item(key = "students_footer") {
                            PaginatedFooter(
                                isLoading = state.isStudentsLoadingMore,
                                hasMore = state.studentsHasMore,
                                onRetry = onLoadMore,
                            )
                            LaunchedEffect(state.students.size, state.studentsHasMore) {
                                if (state.studentsHasMore && !state.isStudentsLoadingMore) {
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

// =============================================================================
// 4. SUBADMIN_TEACHERS (College Teachers Directory + Manage Departments)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubAdminTeachersScreen(
    state: SubAdminGovernanceUiState,
    onSearchChange: (String) -> Unit,
    onSelectDeptFilter: (EntityRef?) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onUpdateTeacherDepartments: (String, List<String>) -> Unit,
) {
    var showDeptFilterSheet by remember { mutableStateOf(false) }
    var manageTarget by remember { mutableStateOf<TeacherDirectoryItem?>(null) }
    var actionTarget by remember { mutableStateOf<TeacherDirectoryItem?>(null) }
    var detailTarget by remember { mutableStateOf<TeacherDirectoryItem?>(null) }

    actionTarget?.let { teacher ->
        val deptNames = teacher.departments.joinToString(", ") { it.name }
            .ifBlank { "No departments assigned" }
        NoteKoiRowActionsSheet(
            title = teacher.name,
            subtitle = "${teacher.email} · $deptNames",
            leadingBadge = teacher.name.trim().take(2).uppercase().ifBlank { "TR" },
            badgeTone = FileRowTagTone.SECONDARY,
            actions = listOf(
                FileRowAction(
                    id = "manage_depts",
                    label = "Manage Departments",
                    icon = Icons.Outlined.Edit,
                    onClick = { manageTarget = teacher },
                ),
                FileRowAction(
                    id = "details",
                    label = "View Details",
                    icon = Icons.Outlined.Info,
                    onClick = { detailTarget = teacher },
                ),
            ),
            onDismiss = { actionTarget = null },
        )
    }

    detailTarget?.let { teacher ->
        val deptNames = teacher.departments.joinToString(", ") { it.name }
            .ifBlank { "No departments assigned" }
        AlertDialog(
            onDismissRequest = { detailTarget = null },
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = teacher.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(teacher.email, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Departments: $deptNames",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (teacher.roles.isNotEmpty()) {
                        Text(
                            text = "Roles: ${teacher.roles.joinToString(", ") { it.role.name.replace("_", " ") }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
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

    if (showDeptFilterSheet) {
        SearchableSingleSelectSheet(
            title = "Filter by Department",
            groups = listOf(
                PickerGroup(
                    title = state.scope.collegeName ?: "Departments",
                    items = state.collegeDepartments.map { PickerOption(id = it.id, title = it.name) },
                ),
            ),
            selectedId = state.teacherDeptFilter?.id,
            onSelect = { opt ->
                state.collegeDepartments.firstOrNull { it.id == opt.id }?.let(onSelectDeptFilter)
            },
            onDismiss = { showDeptFilterSheet = false },
        )
    }

    manageTarget?.let { teacher ->
        ManageTeacherDepartmentsSheet(
            teacher = teacher,
            collegeDepartments = state.collegeDepartments,
            onApply = { updatedDeptIds ->
                onUpdateTeacherDepartments(teacher.profileId, updatedDeptIds)
                manageTarget = null
            },
            onDismiss = { manageTarget = null },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GovernanceSearchField(
                query = state.teacherSearchQuery,
                onQueryChange = onSearchChange,
                placeholder = "Search teachers by name or email...",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                NoteKoiSelectorField(
                    label = "Department",
                    selectedTitle = state.teacherDeptFilter?.name,
                    placeholder = "All departments",
                    onClick = { showDeptFilterSheet = true },
                    enabled = state.collegeDepartments.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
                if (state.teacherDeptFilter != null && state.collegeDepartments.size > 1) {
                    TextButton(
                        onClick = { onSelectDeptFilter(null) },
                        modifier = Modifier.defaultMinSize(minHeight = 56.dp),
                    ) {
                        Text("Clear")
                    }
                }
            }
            val teacherFilterHint = when {
                state.collegeDepartments.isEmpty() -> "No departments available for this college yet."
                state.collegeDepartments.size == 1 -> "Single department adopted."
                else -> null
            }
            if (teacherFilterHint != null) {
                Text(
                    text = teacherFilterHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isTeachersRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isTeachersLoading -> NoteKoiLoadingState("Loading college teachers...")
                state.teachersError != null && state.teachers.isEmpty() -> NoteKoiErrorState(
                    message = state.teachersError,
                    onRetry = onRefresh,
                )
                state.teachers.isEmpty() -> NoteKoiEmptyState(
                    title = "No teachers found",
                    description = "Try clearing your search or department filter.",
                    icon = Icons.Outlined.Badge,
                )
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.teachers, key = { it.profileId }) { teacher ->
                            val deptNames = teacher.departments.joinToString(", ") { it.name }
                                .ifBlank { "No departments assigned" }
                            val tags = teacher.roles.map { roleSummary ->
                                CompactRowTagSpec(
                                    label = roleSummary.role.name.replace("_", " "),
                                    tone = FileRowTagTone.PRIMARY,
                                )
                            }
                            NoteKoiCompactListRow(
                                leadingBadge = teacher.name.trim().take(2).uppercase().ifBlank { "TR" },
                                badgeTone = FileRowTagTone.SECONDARY,
                                title = teacher.name,
                                subtitle = "${teacher.email} · $deptNames",
                                tags = tags,
                                onClick = { manageTarget = teacher },
                                onMoreClick = { actionTarget = teacher },
                            )
                        }

                        item(key = "teachers_footer") {
                            PaginatedFooter(
                                isLoading = state.isTeachersLoadingMore,
                                hasMore = state.teachersHasMore,
                                onRetry = onLoadMore,
                            )
                            LaunchedEffect(state.teachers.size, state.teachersHasMore) {
                                if (state.teachersHasMore && !state.isTeachersLoadingMore) {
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

@Composable
private fun ManageTeacherDepartmentsSheet(
    teacher: TeacherDirectoryItem,
    collegeDepartments: List<EntityRef>,
    onApply: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val allDepts = remember(collegeDepartments, teacher.departments) {
        (collegeDepartments + teacher.departments).distinctBy { it.id }
    }
    var selectedIds by remember(teacher.profileId) {
        mutableStateOf(teacher.departments.map { it.id }.toSet())
    }

    SearchableMultiSelectSheet(
        title = "Departments · ${teacher.name}",
        groups = listOf(
            PickerGroup(
                title = teacher.college.name,
                items = allDepts.map { PickerOption(id = it.id, title = it.name) },
            ),
        ),
        selectedIds = selectedIds,
        onSelectionChanged = { selectedIds = it },
        onApply = { finalIds ->
            if (finalIds.isNotEmpty()) {
                onApply(finalIds.toList())
            }
        },
        onDismiss = onDismiss,
    )
}

// =============================================================================
// 5. SUBADMIN_REPORTS (College Reports)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubAdminReportsScreen(
    state: SubAdminGovernanceUiState,
    onSelectStatus: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenResource: (String) -> Unit,
    onRequestDecision: (ReportItem, ReportDecisionAction) -> Unit,
    onDecisionNoteChange: (String) -> Unit,
    onConfirmDecision: () -> Unit,
    onDismissDecisionDialog: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        GovernanceFilterRow(
            options = listOf("PENDING" to "Pending", "RESOLVED" to "Resolved", "DISMISSED" to "Dismissed"),
            selectedKey = state.reportStatusFilter,
            onSelect = onSelectStatus,
        )

        PullToRefreshBox(
            isRefreshing = state.isReportsRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isReportsLoading -> NoteKoiLoadingState("Loading college reports...")
                state.reportsError != null && state.reports.isEmpty() -> NoteKoiErrorState(
                    message = state.reportsError,
                    onRetry = onRefresh,
                )
                state.reports.isEmpty() -> NoteKoiEmptyState(
                    title = "No ${state.reportStatusFilter.lowercase()} reports",
                    description = "College reports matching this status will appear here.",
                    icon = Icons.Outlined.ReportProblem,
                )
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.reports, key = { it.id }) { rep ->
                            GovernanceCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        GovernancePillBadge(
                                            text = rep.resource?.course?.name ?: "COURSE",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        rep.resource?.session?.name?.let { sess ->
                                            GovernancePillBadge(
                                                text = sess,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatShortDate(rep.createdAt),
                                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Text(
                                    text = rep.resource?.title ?: "Resource #${rep.resourceId.take(8)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )

                                rep.reporter?.name?.let {
                                    Text(
                                        text = "Reported by $it",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "\"${rep.reason}\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }

                                if (rep.status == "PENDING") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onOpenResource(rep.resourceId) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            modifier = Modifier.weight(0.9f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Open", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { onRequestDecision(rep, ReportDecisionAction.DISMISS) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Dismiss", maxLines = 1)
                                        }
                                        Button(
                                            onClick = { onRequestDecision(rep, ReportDecisionAction.RESOLVE) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Resolve", maxLines = 1)
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onOpenResource(rep.resourceId) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Open Resource")
                                    }
                                }
                            }
                        }

                        item(key = "subadmin_reports_footer") {
                            PaginatedFooter(
                                isLoading = state.isReportsLoadingMore,
                                error = state.reportsPaginationError,
                                hasMore = state.reportsHasMore,
                                onRetry = onLoadMore,
                            )
                            LaunchedEffect(state.reports.size, state.reportsHasMore) {
                                if (state.reportsHasMore && !state.isReportsLoadingMore && state.reportsPaginationError == null) {
                                    onLoadMore()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.reportDecisionPrompt?.let { prompt ->
        ReportDecisionNoteDialog(
            prompt = prompt,
            note = state.reportDecisionNote,
            isSubmitting = state.isReportDecisionSubmitting,
            apiError = state.reportDecisionError,
            onNoteChange = onDecisionNoteChange,
            onConfirm = onConfirmDecision,
            onDismiss = onDismissDecisionDialog,
        )
    }
}

@Composable
private fun ReportDecisionNoteDialog(
    prompt: ReportDecisionPrompt,
    note: String,
    isSubmitting: Boolean,
    apiError: String?,
    onNoteChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isResolve = prompt.action == ReportDecisionAction.RESOLVE
    val validationError = validateReportDecisionNote(note)
    val canSubmit = !isSubmitting && validationError == null

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = if (isResolve) "Resolve report" else "Dismiss report",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${prompt.resourceTitle} — Add a decision note (at least 5 characters) for the audit trail.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = onNoteChange,
                    label = { Text("Decision note *") },
                    placeholder = { Text("Explain your moderation decision...") },
                    enabled = !isSubmitting,
                    isError = (note.isNotEmpty() && validationError != null) || apiError != null,
                    supportingText = {
                        val helper = when {
                            apiError != null -> apiError
                            note.isNotEmpty() && validationError != null -> validationError
                            else -> "${note.trim().length}/500 characters (min 5)"
                        }
                        Text(helper)
                    },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = canSubmit,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(if (isResolve) "Confirm resolve" else "Confirm dismiss")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    )
}

// =============================================================================
// 6. SUBADMIN_DELETIONS (Deletion Requests)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubAdminDeletionsScreen(
    state: SubAdminGovernanceUiState,
    onSelectStatus: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenResource: (String) -> Unit,
    onApproveDeletion: (String) -> Unit,
    onDenyDeletion: (String, String) -> Unit,
) {
    var approveTarget by remember { mutableStateOf<DeletionRequestItem?>(null) }
    var denyTarget by remember { mutableStateOf<DeletionRequestItem?>(null) }

    approveTarget?.let { req ->
        ConfirmActionDialog(
            title = "Approve Deletion?",
            message = "Approving this request will permanently remove \"${req.resource?.title ?: "this resource"}\" from NoteKoi.",
            confirmLabel = "Approve Delete",
            isDestructive = true,
            onConfirm = {
                onApproveDeletion(req.id)
                approveTarget = null
            },
            onDismiss = { approveTarget = null },
        )
    }

    denyTarget?.let { req ->
        RejectReasonBottomSheet(
            title = "Deny Deletion Request",
            targetName = req.resource?.title ?: "Resource",
            minLength = 5,
            confirmLabel = "Deny",
            promptDescription = "Explain why this deletion request is being denied.",
            onConfirm = { reason ->
                onDenyDeletion(req.id, reason)
                denyTarget = null
            },
            onDismiss = { denyTarget = null },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GovernanceFilterRow(
            options = listOf("PENDING" to "Pending", "APPROVED" to "Approved", "DENIED" to "Denied"),
            selectedKey = state.deletionStatusFilter,
            onSelect = onSelectStatus,
        )

        PullToRefreshBox(
            isRefreshing = state.isDeletionsRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isDeletionsLoading -> NoteKoiLoadingState("Loading deletion requests...")
                state.deletionsError != null && state.deletions.isEmpty() -> NoteKoiErrorState(
                    message = state.deletionsError,
                    onRetry = onRefresh,
                )
                state.deletions.isEmpty() -> NoteKoiEmptyState(
                    title = "No ${state.deletionStatusFilter.lowercase()} deletion requests",
                    description = "Deletion requests submitted within your college will appear here.",
                    icon = Icons.Outlined.DeleteSweep,
                )
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.deletions, key = { it.id }) { req ->
                            GovernanceCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        GovernancePillBadge(
                                            text = req.resource?.course?.name ?: "DELETION",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        GovernancePillBadge(
                                            text = req.status,
                                            containerColor = when (req.status) {
                                                "APPROVED" -> MaterialTheme.colorScheme.primaryContainer
                                                "DENIED" -> MaterialTheme.colorScheme.errorContainer
                                                else -> MaterialTheme.colorScheme.tertiaryContainer
                                            },
                                            contentColor = when (req.status) {
                                                "APPROVED" -> MaterialTheme.colorScheme.onPrimaryContainer
                                                "DENIED" -> MaterialTheme.colorScheme.onErrorContainer
                                                else -> MaterialTheme.colorScheme.onTertiaryContainer
                                            },
                                        )
                                    }
                                    Text(
                                        text = formatShortDate(req.createdAt),
                                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Text(
                                    text = req.resource?.title ?: "Resource #${req.resourceId.take(8)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )

                                req.requester?.name?.let {
                                    Text(
                                        text = "Requested by $it",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "\"${req.reason}\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }

                                if (req.status == "PENDING") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onOpenResource(req.resourceId) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.weight(0.85f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Open", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { denyTarget = req },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.weight(0.85f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Deny", maxLines = 1)
                                        }
                                        Button(
                                            onClick = { approveTarget = req },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError,
                                            ),
                                            modifier = Modifier.weight(1.4f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Approve Delete", maxLines = 1)
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onOpenResource(req.resourceId) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Open Resource")
                                    }
                                }
                            }
                        }

                        item(key = "subadmin_deletions_footer") {
                            PaginatedFooter(
                                isLoading = state.isDeletionsLoadingMore,
                                error = state.deletionsPaginationError,
                                hasMore = state.deletionsHasMore,
                                onRetry = onLoadMore,
                            )
                            LaunchedEffect(state.deletions.size, state.deletionsHasMore) {
                                if (state.deletionsHasMore && !state.isDeletionsLoadingMore && state.deletionsPaginationError == null) {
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

// =============================================================================
// 7. SUBADMIN_ESCALATIONS (CR Escalations)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubAdminEscalationsScreen(
    state: SubAdminGovernanceUiState,
    onSelectStatus: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenResource: (String) -> Unit,
    onDecideEscalation: (String, String) -> Unit,
) {
    var confirmDeletionEscalation by remember { mutableStateOf<Pair<EscalationItem, EscalationDecisionSpec>?>(null) }

    confirmDeletionEscalation?.let { (esc, spec) ->
        ConfirmActionDialog(
            title = "Approve Escalated Deletion?",
            message = "Approving this deletion escalation will remove \"${esc.resource?.title ?: "this resource"}\" from NoteKoi.",
            confirmLabel = spec.primaryLabel,
            isDestructive = true,
            onConfirm = {
                onDecideEscalation(esc.id, spec.primaryDecision)
                confirmDeletionEscalation = null
            },
            onDismiss = { confirmDeletionEscalation = null },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GovernanceFilterRow(
            options = listOf("OPEN" to "Open", "RESOLVED" to "Resolved", "DISMISSED" to "Dismissed"),
            selectedKey = state.escalationStatusFilter,
            onSelect = onSelectStatus,
        )

        PullToRefreshBox(
            isRefreshing = state.isEscalationsRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isEscalationsLoading -> NoteKoiLoadingState("Loading CR escalations...")
                state.escalationsError != null && state.escalations.isEmpty() -> NoteKoiErrorState(
                    message = state.escalationsError,
                    onRetry = onRefresh,
                )
                state.escalations.isEmpty() -> NoteKoiEmptyState(
                    title = "No ${state.escalationStatusFilter.lowercase()} escalations",
                    description = "Cases escalated by CRs or Co-CRs in your college will appear here.",
                    icon = Icons.Outlined.Gavel,
                )
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.escalations, key = { it.id }) { esc ->
                            val spec = escalationDecisionSpecFor(esc)
                            val isDeletion = spec.kind == EscalationKind.DELETION_REQUEST

                            GovernanceCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        GovernancePillBadge(
                                            text = if (isDeletion) "DELETION ESCALATION" else "REPORT ESCALATION",
                                            containerColor = if (isDeletion) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = if (isDeletion) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        GovernancePillBadge(
                                            text = esc.status,
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = formatShortDate(esc.createdAt),
                                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Text(
                                    text = esc.resource?.title ?: "Resource #${esc.resourceId.take(8)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )

                                val metaLine = listOfNotNull(
                                    esc.resource?.course?.name,
                                    esc.resource?.session?.name,
                                    esc.escalatedBy?.name?.let { "Escalated by $it" },
                                ).joinToString(" • ")
                                if (metaLine.isNotBlank()) {
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                val sourceReason = esc.deletionRequest?.reason ?: esc.report?.reason
                                if (!sourceReason.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = if (isDeletion) "Original deletion reason:" else "Original report:",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = "\"$sourceReason\"",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "CR escalation note:",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                        Text(
                                            text = esc.reason,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                    }
                                }

                                if (esc.status == "OPEN") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onOpenResource(esc.resourceId) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.weight(0.85f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Open", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { onDecideEscalation(esc.id, spec.secondaryDecision) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.weight(0.95f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text(spec.secondaryLabel, maxLines = 1)
                                        }
                                        Button(
                                            onClick = {
                                                if (isDeletion) {
                                                    confirmDeletionEscalation = esc to spec
                                                } else {
                                                    onDecideEscalation(esc.id, spec.primaryDecision)
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            colors = if (isDeletion) {
                                                ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.error,
                                                    contentColor = MaterialTheme.colorScheme.onError,
                                                )
                                            } else {
                                                ButtonDefaults.buttonColors()
                                            },
                                            modifier = Modifier.weight(1.35f).defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text(spec.primaryLabel, maxLines = 1)
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onOpenResource(esc.resourceId) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Open Resource")
                                    }
                                }
                            }
                        }

                        item(key = "subadmin_escalations_footer") {
                            PaginatedFooter(
                                isLoading = state.isEscalationsLoadingMore,
                                error = state.escalationsPaginationError,
                                hasMore = state.escalationsHasMore,
                                onRetry = onLoadMore,
                            )
                            LaunchedEffect(state.escalations.size, state.escalationsHasMore) {
                                if (state.escalationsHasMore && !state.isEscalationsLoadingMore && state.escalationsPaginationError == null) {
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

// =============================================================================
// STRESS-TEST PREVIEWS
// =============================================================================

@Preview(
    name = "SubAdmin Appoint CR Scale - Dark",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun SubAdminAppointCrScaleDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AppointCrSheetContent(
                collegeName = "Rajshahi College",
                sheetState = AppointCrSheetState(
                    isOpen = true,
                    department = EntityRef("dept-cse", "Computer Science & Engineering"),
                    session = EntityRef("sess-2324", "2023-24"),
                    student = StudentDirectoryItem(
                        profileId = "sp-1",
                        userId = "u-1",
                        name = "Nadia Rahman",
                        email = "nadia.cse23@college.edu",
                        regNo = "2023-114029",
                        college = EntityRef("col-1", "Rajshahi College"),
                        department = EntityRef("dept-cse", "CSE"),
                        session = EntityRef("sess-2324", "2023-24"),
                    ),
                    roleType = "CR",
                    reason = "Elected class representative for Fall semester",
                    sessionTotal = 124,
                    inlineError = "An active CR already holds this batch slot. Revoke the current CR first.",
                ),
                onOpenDeptPicker = {},
                onOpenSessionPicker = {},
                onOpenStudentPicker = {},
                onSelectRoleType = {},
                onReasonChange = {},
                onDismiss = {},
                onSubmit = {},
            )
        }
    }
}

@Preview(
    name = "SubAdmin Escalations - Light",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun SubAdminEscalationsLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SubAdminEscalationsScreen(
                state = SubAdminGovernanceUiState(
                    escalationStatusFilter = "OPEN",
                    escalations = listOf(
                        EscalationItem(
                            id = "esc-1",
                            resourceId = "res-1",
                            reportId = "rep-1",
                            reason = "Uploaded exam script includes restricted answer key from faculty.",
                            status = "OPEN",
                            createdAt = "2026-11-28T09:15:00Z",
                            escalatedBy = EntityRef("u-cr", "Tanvir Ahmed (CR)"),
                            resource = EscalationResourceRef(
                                id = "res-1",
                                title = "CSE-301 Operating Systems Mid-Term Key",
                                course = EntityRef("c-1", "CSE-301"),
                                session = EntityRef("s-1", "2023-24"),
                            ),
                            report = EscalationSourceRef(
                                id = "rep-1",
                                reason = "Unauthorized answer key shared publicly.",
                                status = "ESCALATED",
                            ),
                        ),
                        EscalationItem(
                            id = "esc-2",
                            resourceId = "res-2",
                            deletionRequestId = "del-1",
                            reason = "Author requested permanent removal due to personal draft data.",
                            status = "OPEN",
                            createdAt = "2026-11-29T14:20:00Z",
                            escalatedBy = EntityRef("u-cocr", "Sadia Islam (Co-CR)"),
                            resource = EscalationResourceRef(
                                id = "res-2",
                                title = "MAT-204 Linear Algebra Rough Notes",
                                course = EntityRef("c-2", "MAT-204"),
                                session = EntityRef("s-2", "2022-23"),
                            ),
                            deletionRequest = EscalationSourceRef(
                                id = "del-1",
                                reason = "Accidentally uploaded personal notebook scan.",
                                status = "PENDING",
                            ),
                        ),
                    ),
                ),
                onSelectStatus = {},
                onRefresh = {},
                onLoadMore = {},
                onOpenResource = {},
                onDecideEscalation = { _, _ -> },
            )
        }
    }
}

@Preview(
    name = "SubAdmin Roles Drive List (Dark)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun SubAdminRolesDriveListDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SubAdminRolesScreen(
                state = SubAdminGovernanceUiState(
                    scope = SubAdminScopeInfo("col-1", "Rajshahi College"),
                    roles = listOf(
                        RoleAssignmentItem(
                            id = "role-1",
                            userId = "u-1",
                            name = "Tanvir Ahmed",
                            email = "tanvir.cse@rc.edu",
                            role = UserRoleType.CR,
                            scope = "CSE · 2023-24",
                            appointmentType = "ELECTED",
                            assignedAt = "2026-09-12T00:00:00Z",
                            department = EntityRef("d-1", "CSE"),
                            session = EntityRef("s-1", "2023-24"),
                        ),
                        RoleAssignmentItem(
                            id = "role-2",
                            userId = "u-2",
                            name = "Sadia Islam",
                            email = "sadia.cse@rc.edu",
                            role = UserRoleType.CO_CR,
                            scope = "CSE · 2023-24",
                            appointmentType = "APPOINTED",
                            assignedAt = "2026-09-14T00:00:00Z",
                            department = EntityRef("d-1", "CSE"),
                            session = EntityRef("s-1", "2023-24"),
                        ),
                        RoleAssignmentItem(
                            id = "role-3",
                            userId = "u-3",
                            name = "Mehedi Hasan",
                            email = "mehedi.eee@rc.edu",
                            role = UserRoleType.CR,
                            scope = "EEE · 2024-25",
                            appointmentType = "ELECTED",
                            assignedAt = "2026-10-01T00:00:00Z",
                            department = EntityRef("d-2", "EEE"),
                            session = EntityRef("s-2", "2024-25"),
                        ),
                    ),
                ),
                onSelectRoleType = {},
                onSelectDeptFilter = {},
                onSelectSessionFilter = {},
                onRoleSessionSearchChange = {},
                onLoadMoreRoleSessions = {},
                onRefresh = {},
                onRevokeRole = { _, _ -> },
                onOpenAppointSheet = {},
                onDismissAppointSheet = {},
                onSelectAppointDept = {},
                onAppointSessionSearchChange = {},
                onLoadMoreAppointSessions = {},
                onSelectAppointSession = {},
                onAppointStudentSearchChange = {},
                onSelectAppointStudent = {},
                onSelectAppointRoleType = {},
                onAppointReasonChange = {},
                onSubmitAppoint = {},
            )
        }
    }
}
