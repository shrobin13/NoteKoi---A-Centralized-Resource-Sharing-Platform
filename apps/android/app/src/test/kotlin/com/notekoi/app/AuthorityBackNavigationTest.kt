package com.notekoi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthorityBackNavigationTest {

    @Test
    fun `pushAuthorityHistory and popAuthorityHistory navigate back through console screens to Home`() {
        val history = mutableListOf<AuthorityDestination>()

        pushAuthorityHistory(null, AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION, history)
        assertTrue(history.isEmpty())

        pushAuthorityHistory(
            AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION,
            AuthorityDestination.SUBADMIN_REPORTS,
            history,
        )
        pushAuthorityHistory(
            AuthorityDestination.SUBADMIN_REPORTS,
            AuthorityDestination.SUBADMIN_ESCALATIONS,
            history,
        )

        assertEquals(
            listOf(
                AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION,
                AuthorityDestination.SUBADMIN_REPORTS,
            ),
            history,
        )

        assertEquals(AuthorityDestination.SUBADMIN_REPORTS, popAuthorityHistory(history))
        assertEquals(AuthorityDestination.SUBADMIN_TEACHER_VERIFICATION, popAuthorityHistory(history))
        assertNull(popAuthorityHistory(history))
    }

    @Test
    fun `pushAuthorityHistory ignores duplicate consecutive entries`() {
        val history = mutableListOf<AuthorityDestination>()
        pushAuthorityHistory(
            AuthorityDestination.ADMIN_HEALTH,
            AuthorityDestination.ADMIN_HEALTH,
            history,
        )
        assertTrue(history.isEmpty())
    }
}
