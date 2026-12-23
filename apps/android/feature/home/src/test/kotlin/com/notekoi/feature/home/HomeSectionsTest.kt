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
import java.util.UUID

class HomeSectionsTest {

    private fun userSession(
        type: UserType = UserType.STUDENT,
        status: ProfileVerificationStatus = ProfileVerificationStatus.ACTIVE,
        rejectedReason: String? = null,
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
                rejectedReason = rejectedReason,
            ),
        ),
        isOffline = false,
    )

    private fun sampleCourses(count: Int): List<HomeCourseItem> = (1..count).map { i ->
        HomeCourseItem("c$i", "CSE-30$i", "Course $i", "Teacher", i)
    }

    @Test
    fun `hero header always sits first and offline status strip sits directly underneath`() {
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
                HomeSection.HeroHeader::class,
                HomeSection.NetworkOfflineBanner::class,
                HomeSection.ContinueReading::class,
                HomeSection.CoursesPreview::class,
            ),
            sections.map { it::class },
        )

        assertEquals(sections.size, sections.map { it.key }.distinct().size)

        val preview = sections.last() as HomeSection.CoursesPreview
        val shown = (preview.state as NoteKoiSectionState.Ready).data
        assertEquals(STUDENT_COURSE_PREVIEW_LIMIT, shown.size)
        assertEquals(9, preview.totalCount)
        assertTrue(preview.hasMore)
    }

    @Test
    fun `pending student keeps header at top and places pending strip below summary card with no courses`() {
        val sections = homeSectionsFor(
            session = userSession(status = ProfileVerificationStatus.PENDING_VERIFICATION),
            uiState = HomeUiState(hasNetworkFailure = true, coursesState = NoteKoiSectionState.Loading),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = null,
            activeUploads = listOf(
                ActiveUploadBanner(UUID.randomUUID(), "Slides", "slides.pdf", 40, "Uploading", false),
            ),
            urgentReviewCount = 5,
        )

        assertEquals(
            listOf(
                HomeSection.HeroHeader::class,
                HomeSection.VerificationPending::class,
                HomeSection.ContinueReading::class,
            ),
            sections.map { it::class },
        )
        assertFalse(sections.any { it is HomeSection.CoursesPreview })
        assertFalse(sections.any { it is HomeSection.UrgentConsoleRow })
    }

    @Test
    fun `status priority is rejected then pending then offline then upload with only one status shown`() {
        val active = listOf(
            ActiveUploadBanner(UUID.randomUUID(), "A", "a.pdf", 10, "Uploading", false),
            ActiveUploadBanner(UUID.randomUUID(), "B", "b.pdf", 50, "Uploading", false),
        )
        val failed = FailedUploadBanner("Failed PDF", "Network error", androidx.work.Data.EMPTY)

        // Rejected beats pending/offline/failed/active
        val rejectedSections = homeSectionsFor(
            session = userSession(status = ProfileVerificationStatus.REJECTED, rejectedReason = "ID mismatch"),
            uiState = HomeUiState(hasNetworkFailure = true),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = failed,
            activeUploads = active,
        )
        assertEquals(HomeSection.HeroHeader::class, rejectedSections[0]::class)
        assertEquals(HomeSection.VerificationRejected::class, rejectedSections[1]::class)
        assertEquals("ID mismatch", (rejectedSections[1] as HomeSection.VerificationRejected).reason)
        assertEquals(1, rejectedSections.count { it is HomeSection.VerificationRejected || it is HomeSection.VerificationPending || it is HomeSection.NetworkOfflineBanner || it is HomeSection.FailedUpload || it is HomeSection.ActiveUpload })

        // Offline beats failed/active
        val offlineSections = homeSectionsFor(
            session = userSession(),
            uiState = HomeUiState(hasNetworkFailure = true),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = failed,
            activeUploads = active,
        )
        assertEquals(HomeSection.NetworkOfflineBanner::class, offlineSections[1]::class)
        assertFalse(offlineSections.any { it is HomeSection.FailedUpload || it is HomeSection.ActiveUpload })

        // Failed upload beats active upload
        val failedSections = homeSectionsFor(
            session = userSession(),
            uiState = HomeUiState(),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = failed,
            activeUploads = active,
        )
        assertEquals(HomeSection.FailedUpload::class, failedSections[1]::class)
        assertFalse(failedSections.any { it is HomeSection.ActiveUpload })

        // Active uploads collapse to at most one row
        val activeSections = homeSectionsFor(
            session = userSession(),
            uiState = HomeUiState(),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = null,
            activeUploads = active,
        )
        assertEquals(1, activeSections.count { it is HomeSection.ActiveUpload })
        assertEquals("B", (activeSections[1] as HomeSection.ActiveUpload).banner.title)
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
