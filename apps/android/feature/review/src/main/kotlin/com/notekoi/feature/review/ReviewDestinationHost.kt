package com.notekoi.feature.review

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.merge

@Composable
fun ReviewDestinationHost(
    destination: ReviewDestination,
    onOpenResource: (String) -> Unit,
    onDataMutated: () -> Unit,
    crViewModel: CrGovernanceViewModel = hiltViewModel(),
    subAdminViewModel: SubAdminGovernanceViewModel = hiltViewModel(),
) {
    val crState by crViewModel.uiState.collectAsStateWithLifecycle()
    val subAdminState by subAdminViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(destination) {
        if (destination.isSubAdmin) {
            subAdminViewModel.ensureLoaded(destination)
        } else {
            crViewModel.ensureLoaded(destination)
        }
    }

    LaunchedEffect(crViewModel, subAdminViewModel) {
        merge(crViewModel.mutationEvents, subAdminViewModel.mutationEvents).collect {
            onDataMutated()
        }
    }

    val activeSnackbar = if (destination.isSubAdmin) subAdminState.snackbarMessage else crState.snackbarMessage
    LaunchedEffect(activeSnackbar, destination) {
        if (!activeSnackbar.isNullOrBlank()) {
            snackbarHostState.showSnackbar(activeSnackbar)
            if (destination.isSubAdmin) {
                subAdminViewModel.clearSnackbar()
            } else {
                crViewModel.clearSnackbar()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (destination) {
                ReviewDestination.CR_UPLOAD_QUEUE -> CrUploadQueueScreen(
                    state = crState,
                    onSelectFilter = crViewModel::setQueueFilter,
                    onRefresh = { crViewModel.loadQueue(reset = true, refreshing = true) },
                    onLoadMore = { crViewModel.loadQueue(reset = false) },
                    onOpenResource = onOpenResource,
                    onClaimReview = crViewModel::claimReview,
                    onApprove = crViewModel::approveResource,
                    onReject = crViewModel::rejectResource,
                )

                ReviewDestination.CR_MODERATION_HISTORY -> CrModerationHistoryScreen(
                    state = crState,
                    onRefresh = { crViewModel.loadHistory(reset = true, refreshing = true) },
                    onLoadMore = { crViewModel.loadHistory(reset = false) },
                    onOpenResource = onOpenResource,
                )

                ReviewDestination.CR_BULK_PROMOTE -> CrBulkPromoteScreen(
                    state = crState,
                    onSearchChange = crViewModel::onBulkSearchChange,
                    onToggleSelect = crViewModel::toggleBulkSelection,
                    onSelectAllLoaded = crViewModel::selectAllLoadedBulk,
                    onClearSelection = crViewModel::clearBulkSelection,
                    onConfirmPromote = crViewModel::confirmBulkPromote,
                    onRefresh = { crViewModel.loadBulkPromote(reset = true, refreshing = true) },
                    onLoadMore = { crViewModel.loadBulkPromote(reset = false) },
                    onOpenResource = onOpenResource,
                )

                ReviewDestination.CR_STUDENT_VERIFICATION -> CrStudentVerificationScreen(
                    state = crState,
                    onRefresh = { crViewModel.loadPendingStudents(refreshing = true) },
                    onLoadMore = { crViewModel.loadPendingStudents(loadMore = true) },
                    onApprove = crViewModel::approveStudent,
                    onReject = crViewModel::rejectStudent,
                )

                ReviewDestination.CR_BATCH_DIRECTORY -> CrBatchDirectoryScreen(
                    state = crState,
                    onSearchChange = crViewModel::onBatchSearchChange,
                    onRefresh = { crViewModel.loadBatchDirectory(refreshing = true) },
                )

                ReviewDestination.CR_BATCH_REPORTS -> CrBatchReportsScreen(
                    state = crState,
                    onSelectStatus = crViewModel::setReportStatus,
                    onRefresh = { crViewModel.loadReports(reset = true, refreshing = true) },
                    onLoadMore = { crViewModel.loadReports(reset = false) },
                    onOpenResource = onOpenResource,
                    onResolve = crViewModel::resolveReport,
                    onDismissReport = crViewModel::dismissReport,
                    onEscalate = crViewModel::escalateReport,
                )

                ReviewDestination.CR_COURSE_CATEGORIES -> CrCourseCategoriesScreen(
                    state = crState,
                    onSelectSemester = crViewModel::selectSemester,
                    onSelectCourse = crViewModel::selectCatalogCourse,
                    onCreateCategory = crViewModel::createCategory,
                    onRenameCategory = crViewModel::renameCategory,
                    onDeleteCategory = crViewModel::deleteCategory,
                    onRetry = crViewModel::refreshCatalog,
                )

                ReviewDestination.CR_PROMOTION_REQUESTS -> CrPromotionRequestsScreen(
                    state = crState,
                    onSelectStatus = crViewModel::setPromoStatus,
                    onRefresh = { crViewModel.loadPromotionRequests(reset = true, refreshing = true) },
                    onLoadMore = { crViewModel.loadPromotionRequests(reset = false) },
                    onOpenResource = onOpenResource,
                )

                ReviewDestination.SUBADMIN_TEACHER_VERIFICATION -> SubAdminTeacherVerificationScreen(
                    state = subAdminState,
                    onRefresh = { subAdminViewModel.loadPendingTeachers(refreshing = true) },
                    onApproveTeacher = subAdminViewModel::approveTeacher,
                    onRejectTeacher = subAdminViewModel::rejectTeacher,
                )

                ReviewDestination.SUBADMIN_ROLES -> SubAdminRolesScreen(
                    state = subAdminState,
                    onSelectRoleType = subAdminViewModel::setRoleTypeFilter,
                    onSelectDeptFilter = subAdminViewModel::setRoleDeptFilter,
                    onSelectSessionFilter = subAdminViewModel::setRoleSessionFilter,
                    onRoleSessionSearchChange = subAdminViewModel::onRoleSessionSearchChange,
                    onLoadMoreRoleSessions = subAdminViewModel::loadMoreRoleSessions,
                    onRefresh = { subAdminViewModel.loadRoles(refreshing = true) },
                    onRevokeRole = subAdminViewModel::revokeRole,
                    onOpenAppointSheet = subAdminViewModel::openAppointCrSheet,
                    onDismissAppointSheet = subAdminViewModel::dismissAppointCrSheet,
                    onSelectAppointDept = subAdminViewModel::selectAppointDepartment,
                    onAppointSessionSearchChange = subAdminViewModel::onAppointSessionSearchChange,
                    onLoadMoreAppointSessions = subAdminViewModel::loadMoreAppointSessions,
                    onSelectAppointSession = subAdminViewModel::selectAppointSession,
                    onAppointStudentSearchChange = subAdminViewModel::onAppointStudentSearchChange,
                    onSelectAppointStudent = subAdminViewModel::selectAppointStudent,
                    onSelectAppointRoleType = subAdminViewModel::setAppointRoleType,
                    onAppointReasonChange = subAdminViewModel::setAppointReason,
                    onSubmitAppoint = subAdminViewModel::submitAppointCr,
                )

                ReviewDestination.SUBADMIN_STUDENTS -> SubAdminStudentsScreen(
                    state = subAdminState,
                    onSearchChange = subAdminViewModel::onStudentSearchChange,
                    onSelectDeptFilter = subAdminViewModel::setStudentDeptFilter,
                    onSelectSessionFilter = subAdminViewModel::setStudentSessionFilter,
                    onClearFilters = subAdminViewModel::clearStudentFilters,
                    onSessionSearchChange = subAdminViewModel::onStudentFilterSessionSearchChange,
                    onLoadMoreSessions = subAdminViewModel::loadMoreStudentFilterSessions,
                    onRefresh = { subAdminViewModel.loadStudents(refreshing = true) },
                    onLoadMore = { subAdminViewModel.loadStudents(loadMore = true) },
                )

                ReviewDestination.SUBADMIN_TEACHERS -> SubAdminTeachersScreen(
                    state = subAdminState,
                    onSearchChange = subAdminViewModel::onTeacherSearchChange,
                    onSelectDeptFilter = subAdminViewModel::setTeacherDeptFilter,
                    onRefresh = { subAdminViewModel.loadTeachers(refreshing = true) },
                    onLoadMore = { subAdminViewModel.loadTeachers(loadMore = true) },
                    onUpdateTeacherDepartments = subAdminViewModel::updateTeacherDepartments,
                )

                ReviewDestination.SUBADMIN_REPORTS -> SubAdminReportsScreen(
                    state = subAdminState,
                    onSelectStatus = subAdminViewModel::setReportStatus,
                    onRefresh = { subAdminViewModel.loadReports(reset = true, refreshing = true) },
                    onLoadMore = { subAdminViewModel.loadReports(reset = false) },
                    onOpenResource = onOpenResource,
                    onRequestDecision = subAdminViewModel::openReportDecisionDialog,
                    onDecisionNoteChange = subAdminViewModel::onReportDecisionNoteChange,
                    onConfirmDecision = subAdminViewModel::confirmReportDecision,
                    onDismissDecisionDialog = subAdminViewModel::dismissReportDecisionDialog,
                )

                ReviewDestination.SUBADMIN_DELETIONS -> SubAdminDeletionsScreen(
                    state = subAdminState,
                    onSelectStatus = subAdminViewModel::setDeletionStatus,
                    onRefresh = { subAdminViewModel.loadDeletions(reset = true, refreshing = true) },
                    onLoadMore = { subAdminViewModel.loadDeletions(reset = false) },
                    onOpenResource = onOpenResource,
                    onApproveDeletion = subAdminViewModel::approveDeletion,
                    onDenyDeletion = subAdminViewModel::denyDeletion,
                )

                ReviewDestination.SUBADMIN_ESCALATIONS -> SubAdminEscalationsScreen(
                    state = subAdminState,
                    onSelectStatus = subAdminViewModel::setEscalationStatus,
                    onRefresh = { subAdminViewModel.loadEscalations(reset = true, refreshing = true) },
                    onLoadMore = { subAdminViewModel.loadEscalations(reset = false) },
                    onOpenResource = onOpenResource,
                    onDecideEscalation = subAdminViewModel::decideEscalation,
                )
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        )
    }
}
