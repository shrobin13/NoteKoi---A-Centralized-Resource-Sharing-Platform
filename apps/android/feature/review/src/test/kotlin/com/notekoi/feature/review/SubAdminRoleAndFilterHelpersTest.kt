package com.notekoi.feature.review

import com.notekoi.core.model.EntityRef
import com.notekoi.core.model.UserRoleType
import com.notekoi.core.network.RoleAssignmentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubAdminRoleAndFilterHelpersTest {

    private fun roleItem(id: String, role: UserRoleType) = RoleAssignmentItem(
        id = id,
        userId = "u-$id",
        name = "User $id",
        email = "$id@notekoi.local",
        role = role,
        scope = "COLLEGE",
        appointmentType = "APPOINTED",
        assignedAt = "2026-12-13T00:00:00Z",
    )

    @Test
    fun `filterBatchCrRoles keeps CR and CO_CR and excludes SUB_ADMIN and PLATFORM_ADMIN`() {
        val allRoles = listOf(
            roleItem("1", UserRoleType.CR),
            roleItem("2", UserRoleType.CO_CR),
            roleItem("3", UserRoleType.SUB_ADMIN),
            roleItem("4", UserRoleType.PLATFORM_ADMIN),
        )

        val filtered = filterBatchCrRoles(allRoles)
        assertEquals(listOf("1", "2"), filtered.map { it.id })
    }

    @Test
    fun `roleBadgeLabel never mislabels SUB_ADMIN as COCR`() {
        assertEquals("CR", roleBadgeLabel(UserRoleType.CR))
        assertEquals("COCR", roleBadgeLabel(UserRoleType.CO_CR))
        assertEquals("SA", roleBadgeLabel(UserRoleType.SUB_ADMIN))
        assertEquals("PA", roleBadgeLabel(UserRoleType.PLATFORM_ADMIN))
    }

    @Test
    fun `isBatchCrRole returns true only for CR and CO_CR`() {
        assertTrue(isBatchCrRole(UserRoleType.CR))
        assertTrue(isBatchCrRole(UserRoleType.CO_CR))
        assertFalse(isBatchCrRole(UserRoleType.SUB_ADMIN))
        assertFalse(isBatchCrRole(UserRoleType.PLATFORM_ADMIN))
    }

    @Test
    fun `soleDepartmentOrNull only auto-selects when exactly one department exists`() {
        val cse = EntityRef(id = "d1", name = "CSE")
        val eee = EntityRef(id = "d2", name = "EEE")

        assertNull(soleDepartmentOrNull(emptyList()))
        assertEquals(cse, soleDepartmentOrNull(listOf(cse)))
        assertNull(soleDepartmentOrNull(listOf(cse, eee)))
    }
}
