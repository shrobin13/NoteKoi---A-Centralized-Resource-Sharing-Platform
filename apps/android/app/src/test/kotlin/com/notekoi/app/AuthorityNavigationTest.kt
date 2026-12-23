package com.notekoi.app

import com.notekoi.core.auth.SessionState
import com.notekoi.core.model.AccountStatus
import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.MeResponse
import com.notekoi.core.model.ProfileVerificationStatus
import com.notekoi.core.model.PublicRole
import com.notekoi.core.model.RoleScope
import com.notekoi.core.model.UserProfileView
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.model.UserType
import com.notekoi.feature.admin.AdminDestination
import com.notekoi.feature.review.ReviewDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthorityNavigationTest {

    private fun makeUser(
        type: UserType = UserType.STUDENT,
        roles: List<PublicRole> = emptyList(),
        collegeName: String = "Rajshahi College",
        deptName: String = "CSE",
        sessionName: String = "2023-24",
    ): MeResponse = MeResponse(
        id = "u1",
        name = "Test User",
        email = "user@notekoi.edu",
        type = type,
        accountStatus = AccountStatus.ACTIVE,
        profile = UserProfileView(
            kind = if (type == UserType.TEACHER) "teacher" else "student",
            id = "p1",
            college = EntityRef("col-1", collegeName),
            department = EntityRef("dept-1", deptName),
            session = EntityRef("sess-1", sessionName),
            verificationStatus = ProfileVerificationStatus.ACTIVE,
        ),
        roles = roles,
    )

    @Test
    fun `guest or null user has no authority sections`() {
        assertTrue(authoritySectionsFor(null).isEmpty())
    }

    @Test
    fun `plain student and plain teacher have no authority sections`() {
        val student = makeUser(type = UserType.STUDENT, roles = emptyList())
        val teacher = makeUser(type = UserType.TEACHER, roles = emptyList())

        assertTrue(authoritySectionsFor(student).isEmpty())
        assertTrue(authoritySectionsFor(teacher).isEmpty())
    }

    @Test
    fun `cr and co-cr receive CR Controls section with institutional scope`() {
        val cr = makeUser(
            type = UserType.STUDENT,
            roles = listOf(
                PublicRole(
                    id = "r-cr",
                    role = UserRoleType.CR,
                    scope = RoleScope.DEPARTMENT_SESSION,
                    college = EntityRef("col-1", "Rajshahi College"),
                    department = EntityRef("dept-1", "CSE"),
                    session = EntityRef("sess-1", "2023-24"),
                ),
            ),
        )

        val sections = authoritySectionsFor(cr)
        assertEquals(1, sections.size)
        val section = sections.first()
        assertEquals(AuthorityTier.CR, section.tier)
        assertEquals("CR Controls", section.title)
        assertEquals("Rajshahi College · CSE · 2023-24", section.scopeSubtitle)
        val allDestinations = section.groups.flatMap { it.items }
        assertTrue(AuthorityDestination.CR_UPLOAD_QUEUE in allDestinations)
        assertTrue(AuthorityDestination.CR_STUDENT_VERIFICATION in allDestinations)
        assertTrue(AuthorityDestination.CR_PROMOTION_REQUESTS in allDestinations)
        assertEquals(8, allDestinations.size)

        val coCr = cr.copy(
            roles = listOf(cr.roles.first().copy(role = UserRoleType.CO_CR)),
        )
        assertEquals(AuthorityTier.CR, authoritySectionsFor(coCr).single().tier)
    }

    @Test
    fun `sub admin receives Sub Admin Console section with college scope`() {
        val subAdmin = makeUser(
            type = UserType.STUDENT,
            roles = listOf(
                PublicRole(
                    id = "r-sub",
                    role = UserRoleType.SUB_ADMIN,
                    scope = RoleScope.COLLEGE,
                    college = EntityRef("col-2", "Dhaka College"),
                ),
            ),
        )

        val sections = authoritySectionsFor(subAdmin)
        assertEquals(1, sections.size)
        val section = sections.first()
        assertEquals(AuthorityTier.SUB_ADMIN, section.tier)
        assertEquals("Sub Admin Console", section.title)
        assertEquals("Dhaka College", section.scopeSubtitle)
        val allDestinations = section.groups.flatMap { it.items }
        assertTrue(AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION in allDestinations)
        assertTrue(AuthorityDestination.SUBADMIN_ROLES in allDestinations)
        assertTrue(AuthorityDestination.SUBADMIN_ESCALATIONS in allDestinations)
        assertEquals(7, allDestinations.size)
    }

    @Test
    fun `platform admin receives Platform Admin section with Global Platform scope`() {
        val admin = makeUser(type = UserType.PLATFORM_ADMIN)

        val sections = authoritySectionsFor(admin)
        assertEquals(1, sections.size)
        val section = sections.first()
        assertEquals(AuthorityTier.PLATFORM_ADMIN, section.tier)
        assertEquals("Platform Admin", section.title)
        assertEquals("Global Platform", section.scopeSubtitle)
        val allDestinations = section.groups.flatMap { it.items }
        assertTrue(AuthorityDestination.ADMIN_HEALTH in allDestinations)
        assertTrue(AuthorityDestination.ADMIN_SESSIONS in allDestinations)
        assertTrue(AuthorityDestination.ADMIN_AUDIT_LOGS in allDestinations)
        assertEquals(10, allDestinations.size)
    }

    @Test
    fun `dual-role user receives both Sub Admin and CR sections in priority order`() {
        val dualRole = makeUser(
            type = UserType.STUDENT,
            roles = listOf(
                PublicRole(
                    id = "r-cr",
                    role = UserRoleType.CR,
                    scope = RoleScope.DEPARTMENT_SESSION,
                    college = EntityRef("col-1", "Rajshahi College"),
                    department = EntityRef("dept-1", "CSE"),
                    session = EntityRef("sess-1", "2023-24"),
                ),
                PublicRole(
                    id = "r-sub",
                    role = UserRoleType.SUB_ADMIN,
                    scope = RoleScope.COLLEGE,
                    college = EntityRef("col-1", "Rajshahi College"),
                ),
            ),
        )

        val sections = authoritySectionsFor(dualRole)
        assertEquals(listOf(AuthorityTier.SUB_ADMIN, AuthorityTier.CR), sections.map { it.tier })
        assertEquals(AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION, defaultAuthorityDestinationFor(dualRole))
    }

    @Test
    fun `every CR and Sub Admin destination maps 1-to-1 to ReviewDestination`() {
        val reviewDestinations = AuthorityDestination.entries
            .filter { it.tier == AuthorityTier.CR || it.tier == AuthorityTier.SUB_ADMIN }
            .mapNotNull { reviewDestinationFor(it) }

        assertEquals(15, reviewDestinations.size)
        assertEquals(ReviewDestination.entries.toSet(), reviewDestinations.toSet())

        AuthorityDestination.entries
            .filter { it.tier == AuthorityTier.PLATFORM_ADMIN }
            .forEach { adminDest ->
                assertNull(reviewDestinationFor(adminDest))
            }
    }

    @Test
    fun `every Platform Admin destination maps 1-to-1 to AdminDestination`() {
        val adminDestinations = AuthorityDestination.entries
            .filter { it.tier == AuthorityTier.PLATFORM_ADMIN }
            .mapNotNull { authorityDest ->
                val mapped = adminDestinationFor(authorityDest)
                if (mapped != null) {
                    assertEquals(authorityDest, authorityDestinationFor(mapped))
                }
                mapped
            }

        assertEquals(10, adminDestinations.size)
        assertEquals(AdminDestination.entries.toSet(), adminDestinations.toSet())

        AuthorityDestination.entries
            .filter { it.tier != AuthorityTier.PLATFORM_ADMIN }
            .forEach { nonAdminDest ->
                assertNull(adminDestinationFor(nonAdminDest))
            }
    }

    @Test
    fun `consoleHubItemsFor excludes ADMIN_HEALTH so Platform Admin shows 9 rows`() {
        val admin = makeUser(type = UserType.PLATFORM_ADMIN)
        val section = authoritySectionsFor(admin).single()
        val hubItems = consoleHubItemsFor(section)
        assertEquals(9, hubItems.size)
        assertTrue(AuthorityDestination.ADMIN_HEALTH !in hubItems)
        assertEquals(AuthorityDestination.ADMIN_COLLEGES, defaultAuthorityDestinationFor(admin))
    }

    @Test
    fun `deduplicatedPendingTotal does not double-count reports for dual-role CR plus Sub Admin`() {
        val counts = mapOf(
            AuthorityDestination.CR_UPLOAD_QUEUE to 2,
            AuthorityDestination.CR_STUDENT_VERIFICATION to 1,
            AuthorityDestination.CR_BATCH_REPORTS to 3,
            AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION to 1,
            AuthorityDestination.SUBADMIN_REPORTS to 3,
            AuthorityDestination.SUBADMIN_DELETIONS to 1,
            AuthorityDestination.SUBADMIN_ESCALATIONS to 1,
        )
        assertEquals(9, deduplicatedPendingTotal(counts))
    }

    @Test
    fun `rootTabsFor shows Console tab strictly for authority roles`() {
        assertEquals(
            listOf(RootTab.LIBRARY, RootTab.SAVED_OFFLINE, RootTab.ACCOUNT),
            rootTabsFor(SessionState.Guest),
        )
        assertEquals(
            listOf(RootTab.HOME, RootTab.LIBRARY, RootTab.MY_SPACE, RootTab.PROFILE),
            rootTabsFor(SessionState.Authenticated(makeUser(type = UserType.STUDENT))),
        )
        assertEquals(
            listOf(RootTab.HOME, RootTab.LIBRARY, RootTab.MY_SPACE, RootTab.PROFILE),
            rootTabsFor(SessionState.Authenticated(makeUser(type = UserType.TEACHER))),
        )
        val cr = makeUser(
            roles = listOf(PublicRole("r1", UserRoleType.CR, RoleScope.DEPARTMENT_SESSION)),
        )
        assertEquals(
            listOf(RootTab.HOME, RootTab.LIBRARY, RootTab.MY_SPACE, RootTab.CONSOLE, RootTab.PROFILE),
            rootTabsFor(SessionState.Authenticated(cr)),
        )
        val teacherSubAdmin = makeUser(
            type = UserType.TEACHER,
            roles = listOf(PublicRole("r2", UserRoleType.SUB_ADMIN, RoleScope.COLLEGE)),
        )
        assertEquals(
            listOf(RootTab.HOME, RootTab.LIBRARY, RootTab.MY_SPACE, RootTab.CONSOLE, RootTab.PROFILE),
            rootTabsFor(SessionState.Authenticated(teacherSubAdmin)),
        )
        assertEquals(
            listOf(RootTab.HOME, RootTab.LIBRARY, RootTab.MY_SPACE, RootTab.CONSOLE, RootTab.PROFILE),
            rootTabsFor(SessionState.Authenticated(makeUser(type = UserType.PLATFORM_ADMIN))),
        )
    }
}
