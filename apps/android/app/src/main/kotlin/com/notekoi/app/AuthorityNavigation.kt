package com.notekoi.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notekoi.core.model.*
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.ui.components.GlassSurface
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.core.ui.theme.NoteKoiTokens
import com.notekoi.core.ui.theme.noteKoiCardContainerColor
import com.notekoi.feature.admin.AdminDestination
import com.notekoi.feature.review.ReviewDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthorityTier {
    CR,
    SUB_ADMIN,
    PLATFORM_ADMIN,
}

enum class AuthorityDestination(
    val tier: AuthorityTier,
    val groupTitle: String,
    val label: String,
    val icon: ImageVector,
) {
    // CR / Co-CR (8 destinations)
    CR_UPLOAD_QUEUE(AuthorityTier.CR, "Moderation", "Upload Queue", Icons.AutoMirrored.Outlined.FactCheck),
    CR_MODERATION_HISTORY(AuthorityTier.CR, "Moderation", "Moderation History", Icons.Outlined.History),
    CR_BULK_PROMOTE(AuthorityTier.CR, "Moderation", "Bulk Promote Notes", Icons.Outlined.Upgrade),
    CR_STUDENT_VERIFICATION(AuthorityTier.CR, "Batch", "Student Verification", Icons.Outlined.HowToReg),
    CR_BATCH_DIRECTORY(AuthorityTier.CR, "Batch", "Batch Directory", Icons.Outlined.Groups),
    CR_BATCH_REPORTS(AuthorityTier.CR, "Governance", "Batch Reports", Icons.Outlined.Flag),
    CR_COURSE_CATEGORIES(AuthorityTier.CR, "Governance", "Course Categories", Icons.Outlined.Category),
    CR_PROMOTION_REQUESTS(AuthorityTier.CR, "Governance", "Promotion Requests", Icons.Outlined.Campaign),

    // Sub Admin (7 destinations)
    SUBADMIN_TEACHER_VERIFICATION(AuthorityTier.SUB_ADMIN, "People & Roles", "Teacher Verification", Icons.Outlined.VerifiedUser),
    SUBADMIN_ROLES(AuthorityTier.SUB_ADMIN, "People & Roles", "CR / Co-CR Roles", Icons.Outlined.AdminPanelSettings),
    SUBADMIN_STUDENTS(AuthorityTier.SUB_ADMIN, "People & Roles", "College Students", Icons.Outlined.School),
    SUBADMIN_TEACHERS(AuthorityTier.SUB_ADMIN, "People & Roles", "College Teachers", Icons.Outlined.Badge),
    SUBADMIN_REPORTS(AuthorityTier.SUB_ADMIN, "Resolution", "Reports", Icons.Outlined.ReportProblem),
    SUBADMIN_DELETIONS(AuthorityTier.SUB_ADMIN, "Resolution", "Deletion Requests", Icons.Outlined.DeleteSweep),
    SUBADMIN_ESCALATIONS(AuthorityTier.SUB_ADMIN, "Resolution", "CR Escalations", Icons.Outlined.Gavel),

    // Platform Admin (ADMIN_HEALTH is merged into the top card of ConsoleHubScreen, leaving 9 hub rows)
    ADMIN_HEALTH(AuthorityTier.PLATFORM_ADMIN, "Overview", "System Health", Icons.Outlined.MonitorHeart),
    ADMIN_COLLEGES(AuthorityTier.PLATFORM_ADMIN, "Academic Structure", "Colleges", Icons.Outlined.AccountBalance),
    ADMIN_DEPARTMENTS(AuthorityTier.PLATFORM_ADMIN, "Academic Structure", "Departments", Icons.Outlined.Apartment),
    ADMIN_SESSIONS(AuthorityTier.PLATFORM_ADMIN, "Academic Structure", "Sessions (100+)", Icons.Outlined.DateRange),
    ADMIN_COURSES(AuthorityTier.PLATFORM_ADMIN, "Academic Structure", "Courses", Icons.AutoMirrored.Outlined.MenuBook),
    ADMIN_SEMESTERS(AuthorityTier.PLATFORM_ADMIN, "Academic Structure", "Semesters 1–8", Icons.AutoMirrored.Outlined.ViewList),
    ADMIN_CATALOG(AuthorityTier.PLATFORM_ADMIN, "Academic Structure", "Global Catalog", Icons.Outlined.Public),
    ADMIN_SUBADMINS(AuthorityTier.PLATFORM_ADMIN, "Governance", "Sub Admins", Icons.Outlined.SupervisorAccount),
    ADMIN_OVERRIDES(AuthorityTier.PLATFORM_ADMIN, "Governance", "Resource Overrides", Icons.Outlined.Tune),
    ADMIN_AUDIT_LOGS(AuthorityTier.PLATFORM_ADMIN, "Governance", "Audit Logs", Icons.AutoMirrored.Outlined.ReceiptLong),
}

data class AuthorityGroup(
    val title: String,
    val items: List<AuthorityDestination>,
)

data class AuthoritySection(
    val tier: AuthorityTier,
    val title: String,
    val scopeSubtitle: String,
    val groups: List<AuthorityGroup>,
)

fun authoritySectionsFor(user: MeResponse?): List<AuthoritySection> {
    if (user == null) return emptyList()

    val roleTypes = user.roles.map { it.role }.toSet()
    val sections = mutableListOf<AuthoritySection>()

    if (user.type == UserType.PLATFORM_ADMIN || UserRoleType.PLATFORM_ADMIN in roleTypes) {
        val adminItems = AuthorityDestination.entries.filter { it.tier == AuthorityTier.PLATFORM_ADMIN }
        sections.add(
            AuthoritySection(
                tier = AuthorityTier.PLATFORM_ADMIN,
                title = "Platform Admin",
                scopeSubtitle = "Global Platform",
                groups = adminItems.groupBy { it.groupTitle }.map { (title, items) ->
                    AuthorityGroup(title = title, items = items)
                },
            ),
        )
    }

    if (UserRoleType.SUB_ADMIN in roleTypes) {
        val subAdminRole = user.roles.firstOrNull { it.role == UserRoleType.SUB_ADMIN }
        val collegeName = subAdminRole?.college?.name
            ?: user.profile?.college?.name
            ?: "College Scope"
        val subAdminItems = AuthorityDestination.entries.filter { it.tier == AuthorityTier.SUB_ADMIN }
        sections.add(
            AuthoritySection(
                tier = AuthorityTier.SUB_ADMIN,
                title = "Sub Admin Console",
                scopeSubtitle = collegeName,
                groups = subAdminItems.groupBy { it.groupTitle }.map { (title, items) ->
                    AuthorityGroup(title = title, items = items)
                },
            ),
        )
    }

    if (UserRoleType.CR in roleTypes || UserRoleType.CO_CR in roleTypes) {
        val crRole = user.roles.firstOrNull { it.role == UserRoleType.CR || it.role == UserRoleType.CO_CR }
        val collegeName = crRole?.college?.name ?: user.profile?.college?.name
        val deptName = crRole?.department?.name ?: user.profile?.department?.name
        val sessionName = crRole?.session?.name ?: user.profile?.session?.name
        val scope = listOfNotNull(collegeName, deptName, sessionName)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { "Department & Batch" }

        val crItems = AuthorityDestination.entries.filter { it.tier == AuthorityTier.CR }
        sections.add(
            AuthoritySection(
                tier = AuthorityTier.CR,
                title = "CR Controls",
                scopeSubtitle = scope,
                groups = crItems.groupBy { it.groupTitle }.map { (title, items) ->
                    AuthorityGroup(title = title, items = items)
                },
            ),
        )
    }

    return sections
}

/** Destinations shown as clickable rows inside ConsoleHubScreen (excludes ADMIN_HEALTH, merged into top card). */
fun consoleHubItemsFor(section: AuthoritySection): List<AuthorityDestination> =
    section.groups
        .flatMap { it.items }
        .filterNot { it == AuthorityDestination.ADMIN_HEALTH }

/** Computes total unique pending queue items without double-counting shared queues (e.g. Reports on CR + Sub-Admin). */
fun deduplicatedPendingTotal(counts: Map<AuthorityDestination, Int>): Int {
    val hasSubReports = AuthorityDestination.SUBADMIN_REPORTS in counts
    return counts.entries.sumOf { (dest, count) ->
        if (dest == AuthorityDestination.CR_BATCH_REPORTS && hasSubReports) 0 else count
    }
}

fun defaultAuthorityDestinationFor(user: MeResponse?): AuthorityDestination? {
    return authoritySectionsFor(user)
        .firstOrNull()
        ?.let { consoleHubItemsFor(it).firstOrNull() }
}

fun reviewDestinationFor(destination: AuthorityDestination): ReviewDestination? = when (destination) {
    AuthorityDestination.CR_UPLOAD_QUEUE -> ReviewDestination.CR_UPLOAD_QUEUE
    AuthorityDestination.CR_MODERATION_HISTORY -> ReviewDestination.CR_MODERATION_HISTORY
    AuthorityDestination.CR_BULK_PROMOTE -> ReviewDestination.CR_BULK_PROMOTE
    AuthorityDestination.CR_STUDENT_VERIFICATION -> ReviewDestination.CR_STUDENT_VERIFICATION
    AuthorityDestination.CR_BATCH_DIRECTORY -> ReviewDestination.CR_BATCH_DIRECTORY
    AuthorityDestination.CR_BATCH_REPORTS -> ReviewDestination.CR_BATCH_REPORTS
    AuthorityDestination.CR_COURSE_CATEGORIES -> ReviewDestination.CR_COURSE_CATEGORIES
    AuthorityDestination.CR_PROMOTION_REQUESTS -> ReviewDestination.CR_PROMOTION_REQUESTS
    AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION -> ReviewDestination.SUBADMIN_TEACHER_VERIFICATION
    AuthorityDestination.SUBADMIN_ROLES -> ReviewDestination.SUBADMIN_ROLES
    AuthorityDestination.SUBADMIN_STUDENTS -> ReviewDestination.SUBADMIN_STUDENTS
    AuthorityDestination.SUBADMIN_TEACHERS -> ReviewDestination.SUBADMIN_TEACHERS
    AuthorityDestination.SUBADMIN_REPORTS -> ReviewDestination.SUBADMIN_REPORTS
    AuthorityDestination.SUBADMIN_DELETIONS -> ReviewDestination.SUBADMIN_DELETIONS
    AuthorityDestination.SUBADMIN_ESCALATIONS -> ReviewDestination.SUBADMIN_ESCALATIONS
    else -> null
}

fun adminDestinationFor(destination: AuthorityDestination): AdminDestination? = when (destination) {
    AuthorityDestination.ADMIN_HEALTH -> AdminDestination.ADMIN_HEALTH
    AuthorityDestination.ADMIN_COLLEGES -> AdminDestination.ADMIN_COLLEGES
    AuthorityDestination.ADMIN_DEPARTMENTS -> AdminDestination.ADMIN_DEPARTMENTS
    AuthorityDestination.ADMIN_SESSIONS -> AdminDestination.ADMIN_SESSIONS
    AuthorityDestination.ADMIN_COURSES -> AdminDestination.ADMIN_COURSES
    AuthorityDestination.ADMIN_SEMESTERS -> AdminDestination.ADMIN_SEMESTERS
    AuthorityDestination.ADMIN_CATALOG -> AdminDestination.ADMIN_CATALOG
    AuthorityDestination.ADMIN_SUBADMINS -> AdminDestination.ADMIN_SUBADMINS
    AuthorityDestination.ADMIN_OVERRIDES -> AdminDestination.ADMIN_OVERRIDES
    AuthorityDestination.ADMIN_AUDIT_LOGS -> AdminDestination.ADMIN_AUDIT_LOGS
    else -> null
}

fun authorityDestinationFor(destination: AdminDestination): AuthorityDestination = when (destination) {
    AdminDestination.ADMIN_HEALTH -> AuthorityDestination.ADMIN_HEALTH
    AdminDestination.ADMIN_COLLEGES -> AuthorityDestination.ADMIN_COLLEGES
    AdminDestination.ADMIN_DEPARTMENTS -> AuthorityDestination.ADMIN_DEPARTMENTS
    AdminDestination.ADMIN_SESSIONS -> AuthorityDestination.ADMIN_SESSIONS
    AdminDestination.ADMIN_COURSES -> AuthorityDestination.ADMIN_COURSES
    AdminDestination.ADMIN_SEMESTERS -> AuthorityDestination.ADMIN_SEMESTERS
    AdminDestination.ADMIN_CATALOG -> AuthorityDestination.ADMIN_CATALOG
    AdminDestination.ADMIN_SUBADMINS -> AuthorityDestination.ADMIN_SUBADMINS
    AdminDestination.ADMIN_OVERRIDES -> AuthorityDestination.ADMIN_OVERRIDES
    AdminDestination.ADMIN_AUDIT_LOGS -> AuthorityDestination.ADMIN_AUDIT_LOGS
}

data class ConsoleHealthState(
    val isChecking: Boolean = false,
    val isHealthy: Boolean? = null,
    val statusText: String = "Checking system health…",
)

@HiltViewModel
class AuthorityBadgeViewModel @Inject constructor(
    private val api: NoteKoiApi,
) : ViewModel() {

    private val _pendingCounts = MutableStateFlow<Map<AuthorityDestination, Int>>(emptyMap())
    val pendingCounts: StateFlow<Map<AuthorityDestination, Int>> = _pendingCounts.asStateFlow()

    private val _healthState = MutableStateFlow(ConsoleHealthState())
    val healthState: StateFlow<ConsoleHealthState> = _healthState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun refresh(user: MeResponse?, isOffline: Boolean, isUserRefresh: Boolean = false) {
        if (user == null || isOffline) {
            if (user == null) {
                _pendingCounts.value = emptyMap()
                _healthState.value = ConsoleHealthState()
            }
            return
        }

        val sections = authoritySectionsFor(user)
        if (sections.isEmpty()) {
            _pendingCounts.value = emptyMap()
            _healthState.value = ConsoleHealthState()
            return
        }

        viewModelScope.launch {
            if (isUserRefresh) _isRefreshing.value = true
            val tiers = sections.map { it.tier }.toSet()
            if (AuthorityTier.PLATFORM_ADMIN in tiers) {
                _healthState.update { it.copy(isChecking = true) }
            }

            val counts = mutableMapOf<AuthorityDestination, Int>()

            coroutineScope {
                val crQueueDeferred = if (AuthorityTier.CR in tiers) {
                    async {
                        runCatching { api.listModerationQueue(pageSize = 1) }
                            .getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0
                    }
                } else null
                val crStudentsDeferred = if (AuthorityTier.CR in tiers) {
                    async {
                        runCatching { api.listPendingStudents(status = "PENDING_VERIFICATION", limit = 50) }
                            .getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0
                    }
                } else null

                // Deduplicate /api/v1/reports: fetch once when user holds CR, Sub-Admin, or both.
                val sharedReportsDeferred = if (AuthorityTier.CR in tiers || AuthorityTier.SUB_ADMIN in tiers) {
                    async {
                        runCatching { api.listReports(status = "PENDING", pageSize = 1) }
                            .getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0
                    }
                } else null

                val subTeachersDeferred = if (AuthorityTier.SUB_ADMIN in tiers) {
                    async {
                        runCatching { api.listPendingTeachers(status = "PENDING_VERIFICATION", limit = 50) }
                            .getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0
                    }
                } else null
                val subDeletionsDeferred = if (AuthorityTier.SUB_ADMIN in tiers) {
                    async {
                        runCatching { api.listDeletionRequests(status = "PENDING", pageSize = 1) }
                            .getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0
                    }
                } else null
                val subEscalationsDeferred = if (AuthorityTier.SUB_ADMIN in tiers) {
                    async {
                        runCatching { api.listEscalations(status = "OPEN", pageSize = 1) }
                            .getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0
                    }
                } else null

                val healthDeferred = if (AuthorityTier.PLATFORM_ADMIN in tiers) {
                    async {
                        runCatching {
                            val body = api.health().string()
                            val ok = body.contains("ok", ignoreCase = true) ||
                                body.contains("true", ignoreCase = true) ||
                                body.contains("healthy", ignoreCase = true)
                            ConsoleHealthState(
                                isChecking = false,
                                isHealthy = ok,
                                statusText = if (ok) "All systems operational" else "Service degraded",
                            )
                        }.getOrElse {
                            ConsoleHealthState(
                                isChecking = false,
                                isHealthy = false,
                                statusText = "Unable to reach health endpoint",
                            )
                        }
                    }
                } else null

                val crUploads = crQueueDeferred?.await() ?: 0
                val crStudents = crStudentsDeferred?.await() ?: 0
                val reportsCount = sharedReportsDeferred?.await() ?: 0
                val subTeachers = subTeachersDeferred?.await() ?: 0
                val subDeletions = subDeletionsDeferred?.await() ?: 0
                val subEscalations = subEscalationsDeferred?.await() ?: 0

                if (crUploads > 0) counts[AuthorityDestination.CR_UPLOAD_QUEUE] = crUploads
                if (crStudents > 0) counts[AuthorityDestination.CR_STUDENT_VERIFICATION] = crStudents
                if (AuthorityTier.CR in tiers && reportsCount > 0) {
                    counts[AuthorityDestination.CR_BATCH_REPORTS] = reportsCount
                }

                if (subTeachers > 0) counts[AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION] = subTeachers
                if (AuthorityTier.SUB_ADMIN in tiers && reportsCount > 0) {
                    counts[AuthorityDestination.SUBADMIN_REPORTS] = reportsCount
                }
                if (subDeletions > 0) counts[AuthorityDestination.SUBADMIN_DELETIONS] = subDeletions
                if (subEscalations > 0) counts[AuthorityDestination.SUBADMIN_ESCALATIONS] = subEscalations

                healthDeferred?.await()?.let { _healthState.value = it }
            }

            _pendingCounts.value = counts
            _isRefreshing.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsoleHubScreen(
    sections: List<AuthoritySection>,
    activeDestination: AuthorityDestination?,
    pendingCounts: Map<AuthorityDestination, Int>,
    healthState: ConsoleHealthState,
    unreadNotificationCount: Int,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onNotificationClick: () -> Unit,
    onSelectDestination: (AuthorityDestination) -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: androidx.compose.ui.unit.Dp = 116.dp,
) {
    val ext = NoteKoiTokens.colors
    val colors = MaterialTheme.colorScheme
    val spacing = NoteKoiTokens.spacing
    val sizes = NoteKoiTokens.sizes
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f
    val hasPlatformAdmin = sections.any { it.tier == AuthorityTier.PLATFORM_ADMIN }
    val primarySection = sections.firstOrNull()
    val totalUrgent = deduplicatedPendingTotal(pendingCounts)

    val view = LocalView.current
    DisposableEffect(view, ext.adminHeader) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousLight = controller?.isAppearanceLightStatusBars
        @Suppress("DEPRECATION")
        val previousStatusColor = window?.statusBarColor
        @Suppress("DEPRECATION")
        window?.statusBarColor = ext.adminHeader.toArgb()
        controller?.isAppearanceLightStatusBars = false
        onDispose {
            if (previousLight != null) controller.isAppearanceLightStatusBars = previousLight
            if (previousStatusColor != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = previousStatusColor
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentPadding = PaddingValues(bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            // Monochrome black header with 1px bottom border
            item(key = "console_header") {
                val headerShape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(headerShape)
                        .background(ext.adminHeader)
                        .border(
                            width = androidx.compose.ui.unit.Dp.Hairline,
                            color = ext.headerBorder,
                            shape = headerShape,
                        )
                        .statusBarsPadding()
                        .padding(horizontal = spacing.lg, vertical = spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Console",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (sections.size > 1) {
                                    sections.joinToString(" · ") { it.title }
                                } else {
                                    primarySection?.scopeSubtitle ?: "Authority tools"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(Modifier.width(spacing.sm))

                        val bellDesc = if (unreadNotificationCount > 0) {
                            "Inbox, $unreadNotificationCount unread"
                        } else {
                            "Inbox"
                        }
                        val badgeLabel = if (unreadNotificationCount > 99) "99+" else unreadNotificationCount.toString()

                        if (unreadNotificationCount > 0 && isLargeFont) {
                            Surface(
                                onClick = onNotificationClick,
                                shape = RoundedCornerShape(NoteKoiTokens.radii.pill),
                                color = colors.surfaceContainerLowest.copy(alpha = 0.92f),
                                contentColor = colors.onSurface,
                                modifier = Modifier.defaultMinSize(minHeight = sizes.minTouchTarget),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = bellDesc,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(NoteKoiTokens.radii.pill),
                                        color = ext.gold,
                                        contentColor = ext.adminHeader,
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                onClick = onNotificationClick,
                                shape = CircleShape,
                                color = colors.surfaceContainerLowest.copy(alpha = 0.92f),
                                contentColor = colors.onSurface,
                                modifier = Modifier.size(sizes.minTouchTarget),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (unreadNotificationCount > 0) {
                                            Icons.Outlined.Notifications
                                        } else {
                                            Icons.Outlined.NotificationsNone
                                        },
                                        contentDescription = bellDesc,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                    if (unreadNotificationCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 6.dp, end = 6.dp)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(ext.gold),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (unreadNotificationCount > 9) "9+" else unreadNotificationCount.toString(),
                                                style = NoteKoiMonoStyle.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = ext.adminHeader,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Merged Platform Health card for Platform Admin (replaces standalone AdminHealthScreen entry)
                    if (hasPlatformAdmin) {
                        val statusDotColor = when (healthState.isHealthy) {
                            true -> ext.onSuccessContainer
                            false -> colors.error
                            null -> ext.gold
                        }
                        GlassSurface(
                            cornerRadius = NoteKoiTokens.radii.lg,
                            elevation = 4.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(statusDotColor),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = when (healthState.isHealthy) {
                                            true -> "System Health: Healthy"
                                            false -> "System Health: Issue detected"
                                            null -> "System Health"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.onSurface,
                                    )
                                    Text(
                                        text = if (healthState.isChecking) "Checking API health…" else healthState.statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.size(sizes.minTouchTarget),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Refresh system health",
                                        tint = colors.onSurface,
                                    )
                                }
                            }
                        }
                    } else {
                        // Compact summary pill showing total pending items strictly inside Console
                        Surface(
                            shape = RoundedCornerShape(NoteKoiTokens.radii.md),
                            color = Color.White.copy(alpha = 0.12f),
                            contentColor = Color.White,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = when (totalUrgent) {
                                    0 -> "All review queues are clear"
                                    1 -> "1 item waiting across your queues"
                                    else -> "$totalUrgent items waiting across your queues"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                            )
                        }
                    }
                }
            }

            // One compact grouped card per role tier
            items(
                items = sections,
                key = { it.tier.name },
            ) { section ->
                val hubItems = consoleHubItemsFor(section)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.onBackground,
                        )
                        Text(
                            text = section.scopeSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Surface(
                        color = noteKoiCardContainerColor(),
                        shape = RoundedCornerShape(NoteKoiTokens.radii.lg),
                        border = BorderStroke(sizes.hairline, colors.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            hubItems.forEachIndexed { idx, destination ->
                                val count = pendingCounts[destination] ?: 0
                                val isSelected = destination == activeDestination
                                val rowSemantics = if (count > 0) {
                                    "${destination.label}, $count pending"
                                } else {
                                    destination.label
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 56.dp)
                                        .background(
                                            if (isSelected) colors.primaryContainer.copy(alpha = 0.45f)
                                            else Color.Transparent,
                                        )
                                        .semantics { contentDescription = rowSemantics }
                                        .clickable { onSelectDestination(destination) }
                                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                                ) {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = null,
                                        tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                    Text(
                                        text = destination.label,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (isSelected || count > 0) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = colors.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (count > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(NoteKoiTokens.radii.pill),
                                            color = ext.warningContainer,
                                            contentColor = ext.onWarningContainer,
                                        ) {
                                            Text(
                                                text = count.toString(),
                                                style = NoteKoiMonoStyle.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                }
                                if (idx < hubItems.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 52.dp, end = spacing.md),
                                        color = colors.outlineVariant.copy(alpha = 0.5f),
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
// PREVIEWS
// =============================================================================

private fun previewAuthorityUser(
    type: UserType,
    roles: List<PublicRole>,
): MeResponse = MeResponse(
    id = "preview-u1",
    name = "Preview Authority",
    email = "authority@notekoi.edu",
    type = type,
    accountStatus = AccountStatus.ACTIVE,
    profile = UserProfileView(
        kind = "student",
        id = "preview-p1",
        college = EntityRef("col-1", "Rajshahi College"),
        department = EntityRef("dept-1", "CSE"),
        session = EntityRef("sess-1", "2023-24"),
        verificationStatus = ProfileVerificationStatus.ACTIVE,
    ),
    roles = roles,
)

@Preview(name = "Console Hub - CR (Light)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun ConsoleHubCrLightPreview() {
    val user = previewAuthorityUser(
        type = UserType.STUDENT,
        roles = listOf(
            PublicRole(
                id = "r1",
                role = UserRoleType.CR,
                scope = RoleScope.DEPARTMENT_SESSION,
                college = EntityRef("c1", "Rajshahi College"),
                department = EntityRef("d1", "CSE"),
                session = EntityRef("s1", "2023-24"),
            ),
        ),
    )
    NoteKoiTheme(darkTheme = false) {
        ConsoleHubScreen(
            sections = authoritySectionsFor(user),
            activeDestination = null,
            pendingCounts = mapOf(
                AuthorityDestination.CR_UPLOAD_QUEUE to 4,
                AuthorityDestination.CR_STUDENT_VERIFICATION to 6,
                AuthorityDestination.CR_BATCH_REPORTS to 1,
            ),
            healthState = ConsoleHealthState(),
            unreadNotificationCount = 2,
            isRefreshing = false,
            onRefresh = {},
            onNotificationClick = {},
            onSelectDestination = {},
        )
    }
}

@Preview(name = "Console Hub - Platform Admin (Dark)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun ConsoleHubPlatformAdminDarkPreview() {
    val user = previewAuthorityUser(
        type = UserType.PLATFORM_ADMIN,
        roles = emptyList(),
    )
    NoteKoiTheme(darkTheme = true) {
        ConsoleHubScreen(
            sections = authoritySectionsFor(user),
            activeDestination = null,
            pendingCounts = emptyMap(),
            healthState = ConsoleHealthState(isHealthy = true, statusText = "All systems operational"),
            unreadNotificationCount = 1,
            isRefreshing = false,
            onRefresh = {},
            onNotificationClick = {},
            onSelectDestination = {},
        )
    }
}
