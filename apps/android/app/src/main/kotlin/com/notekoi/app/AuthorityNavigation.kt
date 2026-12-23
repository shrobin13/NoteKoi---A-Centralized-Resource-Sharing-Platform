package com.notekoi.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notekoi.core.model.*
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.ui.R as UiR
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.feature.admin.AdminDestination
import com.notekoi.feature.review.ReviewDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    // CR / Co-CR
    CR_UPLOAD_QUEUE(AuthorityTier.CR, "Moderation", "Upload Queue", Icons.AutoMirrored.Outlined.FactCheck),
    CR_MODERATION_HISTORY(AuthorityTier.CR, "Moderation", "Moderation History", Icons.Outlined.History),
    CR_BULK_PROMOTE(AuthorityTier.CR, "Moderation", "Bulk Promote Notes", Icons.Outlined.Upgrade),
    CR_STUDENT_VERIFICATION(AuthorityTier.CR, "Batch", "Student Verification", Icons.Outlined.HowToReg),
    CR_BATCH_DIRECTORY(AuthorityTier.CR, "Batch", "Batch Directory", Icons.Outlined.Groups),
    CR_BATCH_REPORTS(AuthorityTier.CR, "Governance", "Batch Reports", Icons.Outlined.Flag),
    CR_COURSE_CATEGORIES(AuthorityTier.CR, "Governance", "Course Categories", Icons.Outlined.Category),
    CR_PROMOTION_REQUESTS(AuthorityTier.CR, "Governance", "Promotion Requests", Icons.Outlined.Campaign),

    // Sub Admin
    SUBADMIN_TEACHER_VERIFICATION(AuthorityTier.SUB_ADMIN, "People & Roles", "Teacher Verification", Icons.Outlined.VerifiedUser),
    SUBADMIN_ROLES(AuthorityTier.SUB_ADMIN, "People & Roles", "CR / Co-CR Roles", Icons.Outlined.AdminPanelSettings),
    SUBADMIN_STUDENTS(AuthorityTier.SUB_ADMIN, "People & Roles", "College Students", Icons.Outlined.School),
    SUBADMIN_TEACHERS(AuthorityTier.SUB_ADMIN, "People & Roles", "College Teachers", Icons.Outlined.Badge),
    SUBADMIN_REPORTS(AuthorityTier.SUB_ADMIN, "Resolution", "Reports", Icons.Outlined.ReportProblem),
    SUBADMIN_DELETIONS(AuthorityTier.SUB_ADMIN, "Resolution", "Deletion Requests", Icons.Outlined.DeleteSweep),
    SUBADMIN_ESCALATIONS(AuthorityTier.SUB_ADMIN, "Resolution", "CR Escalations", Icons.Outlined.Gavel),

    // Platform Admin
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

fun defaultAuthorityDestinationFor(user: MeResponse?): AuthorityDestination? {
    return authoritySectionsFor(user).firstOrNull()?.groups?.firstOrNull()?.items?.firstOrNull()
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

@HiltViewModel
class AuthorityBadgeViewModel @Inject constructor(
    private val api: NoteKoiApi,
) : ViewModel() {

    private val _pendingCounts = MutableStateFlow<Map<AuthorityDestination, Int>>(emptyMap())
    val pendingCounts: StateFlow<Map<AuthorityDestination, Int>> = _pendingCounts.asStateFlow()

    fun refresh(user: MeResponse?, isOffline: Boolean) {
        if (user == null || isOffline) {
            if (user == null) _pendingCounts.value = emptyMap()
            return
        }

        val sections = authoritySectionsFor(user)
        if (sections.isEmpty()) {
            _pendingCounts.value = emptyMap()
            return
        }

        viewModelScope.launch {
            val counts = mutableMapOf<AuthorityDestination, Int>()
            val tiers = sections.map { it.tier }.toSet()

            coroutineScope {
                val crQueueDeferred = if (AuthorityTier.CR in tiers) {
                    async { runCatching { api.listModerationQueue() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null
                val crStudentsDeferred = if (AuthorityTier.CR in tiers) {
                    async { runCatching { api.listPendingStudents() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null
                val crReportsDeferred = if (AuthorityTier.CR in tiers) {
                    async { runCatching { api.listReports() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null

                val subTeachersDeferred = if (AuthorityTier.SUB_ADMIN in tiers) {
                    async { runCatching { api.listPendingTeachers() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null
                val subReportsDeferred = if (AuthorityTier.SUB_ADMIN in tiers) {
                    async { runCatching { api.listReports() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null
                val subDeletionsDeferred = if (AuthorityTier.SUB_ADMIN in tiers) {
                    async { runCatching { api.listDeletionRequests() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null
                val subEscalationsDeferred = if (AuthorityTier.SUB_ADMIN in tiers) {
                    async { runCatching { api.listEscalations() }.getOrNull()?.let { it.meta?.total ?: it.data.size } ?: 0 }
                } else null

                crQueueDeferred?.await()?.takeIf { it > 0 }?.let { counts[AuthorityDestination.CR_UPLOAD_QUEUE] = it }
                crStudentsDeferred?.await()?.takeIf { it > 0 }?.let { counts[AuthorityDestination.CR_STUDENT_VERIFICATION] = it }
                crReportsDeferred?.await()?.takeIf { it > 0 }?.let { counts[AuthorityDestination.CR_BATCH_REPORTS] = it }

                subTeachersDeferred?.await()?.takeIf { it > 0 }?.let { counts[AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION] = it }
                subReportsDeferred?.await()?.takeIf { it > 0 }?.let { counts[AuthorityDestination.SUBADMIN_REPORTS] = it }
                subDeletionsDeferred?.await()?.takeIf { it > 0 }?.let { counts[AuthorityDestination.SUBADMIN_DELETIONS] = it }
                subEscalationsDeferred?.await()?.takeIf { it > 0 }?.let { counts[AuthorityDestination.SUBADMIN_ESCALATIONS] = it }
            }

            _pendingCounts.value = counts
        }
    }
}

@Composable
fun NoteKoiAuthorityDrawerContent(
    sections: List<AuthoritySection>,
    activeDestination: AuthorityDestination?,
    pendingCounts: Map<AuthorityDestination, Int>,
    onSelectDestination: (AuthorityDestination) -> Unit,
    onReturnToApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primarySection = sections.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Scope Header Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    Image(
                        painter = painterResource(id = UiR.drawable.notekoi_logo_mark),
                        contentDescription = "NoteKoi Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = 1.25f, scaleY = 1.25f),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = primarySection?.title ?: "Authority Console",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = primarySection?.scopeSubtitle ?: "Institutional Scope",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Prominent Return to App action when inside Governance Mode
        if (activeDestination != null) {
            NavigationDrawerItem(
                label = {
                    Text(
                        text = "Return to App",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = null,
                    )
                },
                selected = false,
                onClick = onReturnToApp,
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    unselectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .defaultMinSize(minHeight = 48.dp),
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )

        // Grouped Sections & Items
        sections.forEachIndexed { sectionIndex, section ->
            if (sections.size > 1) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${section.title} · ${section.scopeSubtitle}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            section.groups.forEach { group ->
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )

                group.items.forEach { destination ->
                    val count = pendingCounts[destination] ?: 0
                    val isSelected = destination == activeDestination
                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = destination.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null,
                            )
                        },
                        badge = if (count > 0) {
                            {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = count.toString(),
                                        style = NoteKoiMonoStyle.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        } else null,
                        selected = isSelected,
                        onClick = { onSelectDestination(destination) },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .defaultMinSize(minHeight = 48.dp),
                    )
                }
            }

            if (sectionIndex < sections.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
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

@Preview(
    name = "Authority Drawer - CR (Warm Paper Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun AuthorityDrawerCrLightPreview() {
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
        ModalDrawerSheet(
            drawerContainerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.width(320.dp),
        ) {
            NoteKoiAuthorityDrawerContent(
                sections = authoritySectionsFor(user),
                activeDestination = AuthorityDestination.CR_UPLOAD_QUEUE,
                pendingCounts = mapOf(
                    AuthorityDestination.CR_UPLOAD_QUEUE to 4,
                    AuthorityDestination.CR_STUDENT_VERIFICATION to 6,
                    AuthorityDestination.CR_BATCH_REPORTS to 1,
                ),
                onSelectDestination = {},
                onReturnToApp = {},
            )
        }
    }
}

@Preview(
    name = "Authority Drawer - Sub Admin (Pine Charcoal Dark)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun AuthorityDrawerSubAdminDarkPreview() {
    val user = previewAuthorityUser(
        type = UserType.STUDENT,
        roles = listOf(
            PublicRole(
                id = "r2",
                role = UserRoleType.SUB_ADMIN,
                scope = RoleScope.COLLEGE,
                college = EntityRef("c1", "Rajshahi College"),
            ),
        ),
    )
    NoteKoiTheme(darkTheme = true) {
        ModalDrawerSheet(
            drawerContainerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.width(320.dp),
        ) {
            NoteKoiAuthorityDrawerContent(
                sections = authoritySectionsFor(user),
                activeDestination = AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION,
                pendingCounts = mapOf(
                    AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION to 2,
                    AuthorityDestination.SUBADMIN_REPORTS to 3,
                    AuthorityDestination.SUBADMIN_DELETIONS to 1,
                ),
                onSelectDestination = {},
                onReturnToApp = {},
            )
        }
    }
}

@Preview(
    name = "Authority Drawer - Platform Admin (Warm Paper Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
fun AuthorityDrawerPlatformAdminLightPreview() {
    val user = previewAuthorityUser(
        type = UserType.PLATFORM_ADMIN,
        roles = emptyList(),
    )
    NoteKoiTheme(darkTheme = false) {
        ModalDrawerSheet(
            drawerContainerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.width(320.dp),
        ) {
            NoteKoiAuthorityDrawerContent(
                sections = authoritySectionsFor(user),
                activeDestination = AuthorityDestination.ADMIN_HEALTH,
                pendingCounts = emptyMap(),
                onSelectDestination = {},
                onReturnToApp = {},
            )
        }
    }
}
