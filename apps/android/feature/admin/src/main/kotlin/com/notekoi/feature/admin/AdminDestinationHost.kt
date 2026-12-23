package com.notekoi.feature.admin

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
fun AdminDestinationHost(
    destination: AdminDestination,
    onOpenResource: (String) -> Unit,
    onDataMutated: () -> Unit,
    onNavigate: (AdminDestination) -> Unit = {},
    structureViewModel: AdminStructureViewModel = hiltViewModel(),
    governanceViewModel: AdminGovernanceViewModel = hiltViewModel(),
) {
    val structureState by structureViewModel.uiState.collectAsStateWithLifecycle()
    val governanceState by governanceViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val isGovernanceDest = destination == AdminDestination.ADMIN_SUBADMINS ||
        destination == AdminDestination.ADMIN_OVERRIDES ||
        destination == AdminDestination.ADMIN_AUDIT_LOGS

    LaunchedEffect(destination) {
        if (isGovernanceDest) {
            governanceViewModel.ensureLoaded(destination)
        } else {
            structureViewModel.ensureLoaded(destination)
        }
    }

    LaunchedEffect(structureViewModel, governanceViewModel) {
        merge(structureViewModel.mutationEvents, governanceViewModel.mutationEvents).collect {
            onDataMutated()
        }
    }

    val activeSnackbar = if (isGovernanceDest) {
        governanceState.snackbarMessage
    } else {
        structureState.snackbarMessage
    }

    LaunchedEffect(activeSnackbar, destination) {
        if (!activeSnackbar.isNullOrBlank()) {
            snackbarHostState.showSnackbar(activeSnackbar)
            if (isGovernanceDest) {
                governanceViewModel.clearSnackbar()
            } else {
                structureViewModel.clearSnackbar()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (destination) {
                AdminDestination.ADMIN_HEALTH -> AdminHealthScreen(
                    state = structureState,
                    onRefresh = { structureViewModel.loadHealth(refreshing = true) },
                    onNavigate = onNavigate,
                )

                AdminDestination.ADMIN_COLLEGES -> AdminCollegesScreen(
                    state = structureState,
                    onSearchChange = structureViewModel::onCollegeSearchChange,
                    onSelectStatus = structureViewModel::setCollegeStatusFilter,
                    onRefresh = { structureViewModel.loadColleges(refreshing = true) },
                    onLoadMore = structureViewModel::loadMoreColleges,
                    onCreateCollege = structureViewModel::createCollege,
                    onUpdateCollege = structureViewModel::updateCollege,
                    onDeleteCollege = structureViewModel::deleteCollege,
                    onOpenDepartments = structureViewModel::openManageCollegeDepartments,
                    onDismissDepartments = structureViewModel::dismissManageCollegeDepartments,
                    onAdoptDepartment = structureViewModel::adoptDepartment,
                    onRemoveCollegeDepartment = structureViewModel::removeCollegeDepartment,
                )

                AdminDestination.ADMIN_DEPARTMENTS -> AdminDepartmentsScreen(
                    state = structureState,
                    onSearchChange = structureViewModel::onDepartmentSearchChange,
                    onSelectStatus = structureViewModel::setDepartmentStatusFilter,
                    onRefresh = { structureViewModel.loadDepartments(refreshing = true) },
                    onLoadMore = structureViewModel::loadMoreDepartments,
                    onCreateDepartment = structureViewModel::createDepartment,
                    onUpdateDepartment = structureViewModel::updateDepartment,
                    onDeleteDepartment = structureViewModel::deleteDepartment,
                )

                AdminDestination.ADMIN_SESSIONS -> AdminSessionsScreen(
                    state = structureState,
                    onSearchChange = structureViewModel::onSessionSearchChange,
                    onSelectDepartmentFilter = structureViewModel::setSessionDeptFilter,
                    onSelectStatus = structureViewModel::setSessionStatusFilter,
                    onRefresh = { structureViewModel.loadSessions(reset = true, refreshing = true) },
                    onLoadMore = { structureViewModel.loadSessions(reset = false) },
                    onCreateSession = structureViewModel::createSession,
                    onUpdateSession = structureViewModel::updateSession,
                    onDeleteSession = structureViewModel::deleteSession,
                )

                AdminDestination.ADMIN_COURSES -> AdminCoursesScreen(
                    state = structureState,
                    onSearchChange = structureViewModel::onCourseSearchChange,
                    onSelectDepartmentFilter = structureViewModel::setCourseDeptFilter,
                    onSelectSemesterFilter = structureViewModel::setCourseSemesterFilter,
                    onSelectStatus = structureViewModel::setCourseStatusFilter,
                    onRefresh = { structureViewModel.loadCourses(refreshing = true) },
                    onLoadMore = structureViewModel::loadMoreCourses,
                    onCreateCourse = structureViewModel::createCourse,
                    onUpdateCourse = structureViewModel::updateCourse,
                    onDeleteCourse = structureViewModel::deleteCourse,
                )

                AdminDestination.ADMIN_SEMESTERS -> AdminSemestersScreen(
                    state = structureState,
                    onRefresh = { structureViewModel.loadSemesters(refreshing = true) },
                    onRenameSemester = structureViewModel::renameSemester,
                )

                AdminDestination.ADMIN_CATALOG -> AdminCatalogScreen(
                    state = structureState,
                    onSelectSemester = structureViewModel::selectCatalogSemester,
                    onSelectDepartment = structureViewModel::selectCatalogDepartment,
                    onRefresh = structureViewModel::refreshCatalog,
                    onAddCatalogCourse = structureViewModel::addCatalogCourse,
                    onRenameCatalogCourse = structureViewModel::renameCatalogCourse,
                    onDeleteCatalogCourse = structureViewModel::deleteCatalogCourse,
                )

                AdminDestination.ADMIN_SUBADMINS -> AdminSubAdminsScreen(
                    state = governanceState,
                    onSelectCollegeFilter = governanceViewModel::setSubAdminCollegeFilter,
                    onRefresh = { governanceViewModel.loadSubAdmins(refreshing = true) },
                    onLoadMore = governanceViewModel::loadMoreSubAdmins,
                    onRevokeSubAdmin = governanceViewModel::revokeSubAdmin,
                    onOpenAppointSheet = governanceViewModel::openAppointSubAdminSheet,
                    onDismissAppointSheet = governanceViewModel::dismissAppointSubAdminSheet,
                    onSelectAppointCollege = governanceViewModel::selectAppointCollege,
                    onAppointTeacherSearchChange = governanceViewModel::onAppointTeacherSearchChange,
                    onSelectAppointTeacher = governanceViewModel::selectAppointTeacher,
                    onSetAppointEmergency = governanceViewModel::setAppointEmergency,
                    onSetAppointExpiresAt = governanceViewModel::setAppointExpiresAt,
                    onSetAppointReason = governanceViewModel::setAppointReason,
                    onSubmitAppoint = governanceViewModel::submitAppointSubAdmin,
                )

                AdminDestination.ADMIN_OVERRIDES -> AdminOverridesScreen(
                    state = governanceState,
                    onSearchChange = governanceViewModel::onResourceSearchChange,
                    onSelectCollegeFilter = governanceViewModel::setResourceCollegeFilter,
                    onSelectDepartmentFilter = governanceViewModel::setResourceDepartmentFilter,
                    onSelectAudienceFilter = governanceViewModel::setResourceAudienceFilter,
                    onSelectStateFilter = governanceViewModel::setResourceStateFilter,
                    onRefresh = { governanceViewModel.loadResources(reset = true, refreshing = true) },
                    onLoadMore = { governanceViewModel.loadResources(reset = false) },
                    onOpenResource = onOpenResource,
                    onClearOverrideError = governanceViewModel::clearOverrideInlineError,
                    onOverrideResource = governanceViewModel::overrideResource,
                    onForceDeleteResource = governanceViewModel::forceDeleteResource,
                )

                AdminDestination.ADMIN_AUDIT_LOGS -> AdminAuditLogsScreen(
                    state = governanceState,
                    onSearchChange = governanceViewModel::onAuditSearchChange,
                    onSelectTargetType = governanceViewModel::setAuditTargetTypeFilter,
                    onRefresh = { governanceViewModel.loadAuditLogs(reset = true, refreshing = true) },
                    onLoadMore = { governanceViewModel.loadAuditLogs(reset = false) },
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
