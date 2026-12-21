package com.notekoi.feature.library

import com.notekoi.core.model.CategoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseCategoryChipTest {

    @Test
    fun `system Sir's slides entry from backend is excluded so it renders once`() {
        val backendCategories = listOf(
            CategoryItem(id = null, name = "Sir's slides", isSystem = true, fileCount = 0),
            CategoryItem(id = "cat-1", name = "Handwritten Notes", isSystem = false, fileCount = 2),
            CategoryItem(id = "cat-2", name = "Question Bank", isSystem = false, fileCount = 1),
        )

        val custom = customCourseCategories(backendCategories)

        assertEquals(2, custom.size)
        assertEquals(listOf("cat-1", "cat-2"), custom.map { it.id })
        assertEquals(listOf("Handwritten Notes", "Question Bank"), custom.map { it.name })
    }

    @Test
    fun `distinct categories with similar names and distinct IDs remain distinct and ordered`() {
        val categories = listOf(
            CategoryItem(id = "cat-a", name = "Midterm", isSystem = false),
            CategoryItem(id = "cat-b", name = "Midterm", isSystem = false),
            CategoryItem(id = "cat-c", name = "Midterm 2", isSystem = false),
        )

        val custom = customCourseCategories(categories)

        assertEquals(listOf("cat-a", "cat-b", "cat-c"), custom.map { it.id })
    }

    @Test
    fun `duplicate category emissions with same ID do not create duplicate chips`() {
        val categories = listOf(
            CategoryItem(id = "cat-1", name = "Notes", isSystem = false),
            CategoryItem(id = "cat-1", name = "Notes", isSystem = false),
        )

        val custom = customCourseCategories(categories)

        assertEquals(1, custom.size)
        assertEquals("cat-1", custom.first().id)
    }

    @Test
    fun `category selection does not match null IDs when All or Sir's slides is selected`() {
        val systemSlides = CategoryItem(id = null, name = "Sir's slides", isSystem = true)
        val customCat = CategoryItem(id = "cat-1", name = "Notes", isSystem = false)

        assertFalse(isCustomCategorySelected(null, systemSlides))
        assertFalse(isCustomCategorySelected(null, customCat))
        assertFalse(isCustomCategorySelected(systemSlides, systemSlides))
        assertFalse(isCustomCategorySelected(systemSlides, customCat))
        assertTrue(isCustomCategorySelected(customCat, customCat))
    }
}
