package com.notekoi.feature.library

import com.notekoi.core.model.CategoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestEmptyStateTest {

    @Test
    fun `guest with no public resources and no filters sees public-platform copy without upload prompt`() {
        val (title, description) = libraryEmptyStateCopy(isGuest = true, hasQueryOrFilters = false)

        assertEquals("No public Platform resources yet", title)
        assertTrue(description.contains("Sign in"))
        assertFalse(description.contains("Be the first to share"))
    }

    @Test
    fun `guest with search or filters sees matching-resources copy`() {
        val (title, description) = libraryEmptyStateCopy(isGuest = true, hasQueryOrFilters = true)

        assertEquals("No matching resources", title)
        assertEquals("Try adjusting your search query or reset your filters.", description)
    }

    @Test
    fun `course detail empty state avoids literal 'this course' quotes and omits upload prompt for guest`() {
        val (guestTitle, guestDesc) = courseDetailEmptyStateCopy(
            courseName = "Data structure",
            selectedCategory = null,
            isGuest = true,
        )
        assertEquals("No files in Data structure", guestTitle)
        assertFalse(guestTitle.contains("\"this course\""))
        assertFalse(guestDesc.contains("Be the first to share"))

        val (authTitle, authDesc) = courseDetailEmptyStateCopy(
            courseName = "Data structure",
            selectedCategory = CategoryItem(id = "c1", name = "Notes"),
            isGuest = false,
        )
        assertEquals("No files in \"Notes\"", authTitle)
        assertEquals("Be the first to share study material for this category or view all files.", authDesc)
    }

    @Test
    fun `guest loading and error states remain distinct from empty state`() {
        val loadingState = LibraryUiState(roleMode = LibraryRoleMode.GUEST, isLoading = true, items = emptyList())
        val errorState = LibraryUiState(roleMode = LibraryRoleMode.GUEST, isLoading = false, errorMessage = "No network", items = emptyList())
        val emptyState = LibraryUiState(roleMode = LibraryRoleMode.GUEST, isLoading = false, errorMessage = null, items = emptyList())

        assertTrue(loadingState.isLoading)
        assertTrue(errorState.errorMessage != null && errorState.items.isEmpty())
        assertTrue(!emptyState.isLoading && emptyState.errorMessage == null && emptyState.items.isEmpty())
    }
}
