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

    private fun studentSession(
        status: ProfileVerificationStatus = ProfileVerificationStatus.ACTIVE,
        roles: List<PublicRole> = emptyList(),
    ) = SessionState.Authenticated(
        user = MeResponse(
            id = "u1",
            name = "Nadia Islam",
            email = "nadia@rc.edu.bd",
            type = UserType.STUDENT,
            accountStatus = AccountStatus.ACTIVE,
            roles = roles,
            profile = UserProfileView(
                kind = "student",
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
    fun `student home orders status, hero header, continue reading, courses with no shortcut grid`() {
        val courses = sampleCourses(9)
        val sections = homeSectionsFor(
            session = studentSession(),
            uiState = HomeUiState(
                hasNetworkFailure = true,
                courses = courses,
                coursesState = NoteKoiSectionState.Ready(courses),
            ),
            recent = emptyList(),
            savedOfflineCount = 3,
            failedUpload = null,
            activeUploads = emptyList(),
        )

        assertEquals(
            listOf(
                HomeSection.NetworkOfflineBanner::class,
                HomeSection.StudentHeroHeader::class,
                HomeSection.StudentContinueReading::class,
                HomeSection.StudentCoursesPreview::class,
            ),
            sections.map { it::class },
        )

        // All keys must be unique and stable
        assertEquals(sections.size, sections.map { it.key }.distinct().size)

        // Courses preview capped at STUDENT_COURSE_PREVIEW_LIMIT (6) with See all flag
        val preview = sections.last() as HomeSection.StudentCoursesPreview
        val shown = (preview.state as NoteKoiSectionState.Ready).data
        assertEquals(STUDENT_COURSE_PREVIEW_LIMIT, shown.size)
        assertEquals(9, preview.totalCount)
        assertTrue(preview.hasMore)
    }

    @Test
    fun `pending student does not emit courses section`() {
        val sections = homeSectionsFor(
            session = studentSession(status = ProfileVerificationStatus.PENDING_VERIFICATION),
            uiState = HomeUiState(coursesState = NoteKoiSectionState.Loading),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = null,
            activeUploads = emptyList(),
        )

        assertEquals(
            listOf(
                HomeSection.VerificationPending::class,
                HomeSection.StudentHeroHeader::class,
                HomeSection.StudentContinueReading::class,
            ),
            sections.map { it::class },
        )
        assertFalse(sections.any { it is HomeSection.StudentCoursesPreview })
    }

    @Test
    fun `CR role keeps legacy sections until its rollout step`() {
        val crSession = studentSession(
            roles = listOf(PublicRole("r1", UserRoleType.CR, RoleScope.DEPARTMENT_SESSION)),
        )
        val sections = homeSectionsFor(
            session = crSession,
            uiState = HomeUiState(),
            recent = emptyList(),
            savedOfflineCount = 0,
            failedUpload = null,
            activeUploads = emptyList(),
        )

        assertTrue(sections.any { it is HomeSection.LegacyCrCard })
        assertTrue(sections.any { it is HomeSection.LegacyContinueReading })
        assertTrue(sections.any { it is HomeSection.LegacyCoursesList })
        assertFalse(sections.any { it is HomeSection.StudentHeroHeader })
    }
}
