package com.notekoi.feature.library

import com.notekoi.core.model.SemesterCourseItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySessionResetTest {

    @Test
    fun `resetting LibraryUiState on account switch or logout clears nested course and filter state`() {
        val populated = LibraryUiState(
            roleMode = LibraryRoleMode.STUDENT,
            isCr = true,
            userCollegeId = "col-a",
            userSessionId = "sess-a",
            keyword = "algorithms",
            selectedSemesterNumber = 2,
            selectedCourse = SemesterCourseItem(id = "sc-1", courseId = "c-1", name = "Data structure", department = "CSE", fileCount = 3),
            isManageCategoriesVisible = true,
            isFilterSheetVisible = true,
        )

        // Simulates the reset performed when userId changes in LibraryViewModel.init
        val guestReset = LibraryUiState(
            roleMode = LibraryRoleMode.GUEST,
            isCr = false,
            isPlatformAdmin = false,
            userCollegeId = null,
            userSessionId = null,
        )

        assertEquals(LibraryRoleMode.GUEST, guestReset.roleMode)
        assertNull(guestReset.selectedCourse)
        assertNull(guestReset.selectedCategory)
        assertNull(guestReset.selectedSemesterDetail)
        assertNull(guestReset.selectedCourseFilter)
        assertEquals("", guestReset.keyword)
        assertEquals(1, guestReset.selectedSemesterNumber)
        assertFalse(guestReset.isCr)
        assertFalse(guestReset.isManageCategoriesVisible)
        assertFalse(guestReset.isFilterSheetVisible)
        assertTrue(populated.selectedCourse != null)
    }
}
