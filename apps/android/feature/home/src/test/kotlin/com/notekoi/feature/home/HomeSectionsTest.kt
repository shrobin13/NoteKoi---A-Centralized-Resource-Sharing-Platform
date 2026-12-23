package com.notekoi.feature.home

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
import com.notekoi.core.ui.components.NoteKoiSectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSectionsTest {

    private fun userSession(
        type: UserType = UserType.STUDENT,
        status: ProfileVerificationStatus = ProfileVerificationStatus.ACTIVE,
        roles: List<PublicRole> = emptyList(),
    ) = SessionState.Authenticated(
        user = MeResponse(
            id = "u1",
            name = "Nadia Islam",
            email = "nadia@rc.edu.bd",
            type = type,
            accountStatus = AccountStatus.ACTIVE,
            roles = roles,
            profile = UserProfileView(
                kind = if (type == UserType.TEACHER) "teacher" else "student",
                id = "p1",
                college = EntityRef("c1", "Rajshahi College"),
                department = EntityRef("d1", "CSE"),
                session = EntityRef("s1", "2023-24"),
                verificationStatus = status,
            ),
        ),
        isOffline = false,
    )

    private fun sampleCourses(count: Int): List<HomeCourseItem> = (1..count).map { i ->
        HomeCourseItem("c$i", "CSE-30$i", "Course $i", "Teacher", i)
    }

    @Test
    fun `student home orders status, hero header, continue reading, courses with no urgent row`() {
        val courses = sampleCourses(9)
        val sections = homeSectionsFor(
            session = userSession(),
            uiState = HomeUiState(
                hasNetworkFailure = true,
                courses = courses,
                coursesState = NoteKoiSectionState.Ready(courses),
            ),
            recent = emptyList(),
            savedOfflineCount = 3,
            failedUpload = null,
            activeUploads = emptyList(),
            urgentReviewCount = 0,
        )

        assertEquals(
            listOf(
                HomeSection.NetworkOfflineBanner::class,
                HomeSection.HeroHeader::class,
                HomeSection.ContinueReading::class,
                HomeSection.CoursesPreview::class,
            ),
            sections.map { it::class },
        )

        // All keys must be unique and stable
        assertEquals(sections.size, sections.map { it.key }.distinct().size)

        // Courses preview capped at STUDENT_COURSE_PREVIEW_LIMIT (6) with See all flag
        val preview = sections.last() as HomeSection.CoursesPreview
        val shown = (preview.state as NoteKoiSectionState.Ready).data
        assertEquals(STUDENT_COURSE_PREVIEW_LIMIT, shown.size)
        assertEquals(9, preview.totalCount)
        assertTrue(preview.hasMore)
    }

    @Test
    fun `pending student does not emit courses section or urgent row`() {
        val sections = homeSectionsFor(
            session = userSession(status = ProfileVerificationStatus.PENDING_VERIFICATION),
            uiState = HomeUiState(coursesState = NoteKoiSectionState.Loading),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = null,
            activeUploads = emptyList(),
            urgentReviewCount = 5,
        )

        assertEquals(
            listOf(
                HomeSection.VerificationPending::class,
                HomeSection.HeroHeader::class,
                HomeSection.ContinueReading::class,
            ),
            sections.map { it::class },
        )
        assertFalse(sections.any { it is HomeSection.CoursesPreview })
        assertFalse(sections.any { it is HomeSection.UrgentConsoleRow })
    }

    @Test
    fun `CR home uses unified layout with exactly one urgent console row and courses`() {
        val crSession = userSession(
            roles = listOf(PublicRole("r1", UserRoleType.CR, RoleScope.DEPARTMENT_SESSION)),
        )
        val sections = homeSectionsFor(
            session = crSession,
            uiState = HomeUiState(coursesState = NoteKoiSectionState.Ready(sampleCourses(2))),
            recent = emptyList(),
            savedOfflineCount = 1,
            failedUpload = null,
            activeUploads = emptyList(),
            urgentReviewCount = 7,
        )

        assertEquals(
            listOf(
                HomeSection.HeroHeader::class,
                HomeSection.UrgentConsoleRow::class,
                HomeSection.ContinueReading::class,
                HomeSection.CoursesPreview::class,
            ),
            sections.map { it::class },
        )
        val header = sections[0] as HomeSection.HeroHeader
        assertFalse(header.isAdminTone)
        val urgent = sections[1] as HomeSection.UrgentConsoleRow
        assertEquals(7, urgent.pendingCount)
        assertEquals("CR Controls", urgent.scopeLabel)
    }

    @Test
    fun `teacher plus sub-admin shows admin header tone, single urgent row, and linked courses`() {
        val dualSession = userSession(
            type = UserType.TEACHER,
            roles = listOf(PublicRole("r2", UserRoleType.SUB_ADMIN, RoleScope.COLLEGE)),
        )
        val sections = homeSectionsFor(
            session = dualSession,
            uiState = HomeUiState(coursesState = NoteKoiSectionState.Ready(sampleCourses(1))),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = null,
            activeUploads = emptyList(),
            urgentReviewCount = 4,
        )

        assertEquals(
            listOf(
                HomeSection.HeroHeader::class,
                HomeSection.UrgentConsoleRow::class,
                HomeSection.ContinueReading::class,
                HomeSection.CoursesPreview::class,
            ),
            sections.map { it::class },
        )
        val header = sections[0] as HomeSection.HeroHeader
        assertTrue(header.isAdminTone)
        assertEquals("My courses", header.primaryTabLabel)
        val urgent = sections[1] as HomeSection.UrgentConsoleRow
        assertEquals(4, urgent.pendingCount)
        assertEquals("Sub Admin Console", urgent.scopeLabel)
        val courses = sections[3] as HomeSection.CoursesPreview
        assertEquals("My linked courses", courses.title)
    }

    @Test
    fun `platform admin home shows admin tone, single urgent row, continue reading, and no course fetch`() {
        val adminSession = userSession(type = UserType.PLATFORM_ADMIN)
        val sections = homeSectionsFor(
            session = adminSession,
            uiState = HomeUiState(),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = null,
            activeUploads = emptyList(),
            urgentReviewCount = 0,
        )

        assertEquals(
            listOf(
                HomeSection.HeroHeader::class,
                HomeSection.UrgentConsoleRow::class,
                HomeSection.ContinueReading::class,
            ),
            sections.map { it::class },
        )
        assertTrue((sections[0] as HomeSection.HeroHeader).isAdminTone)
        assertEquals(1, sections.count { it is HomeSection.UrgentConsoleRow })
    }
}
