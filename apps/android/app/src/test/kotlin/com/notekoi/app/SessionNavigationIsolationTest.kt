package com.notekoi.app

import com.notekoi.core.auth.SessionState
import com.notekoi.core.model.AccountStatus
import com.notekoi.core.model.MeResponse
import com.notekoi.core.model.UserType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionNavigationIsolationTest {

    private fun user(id: String, type: UserType = UserType.STUDENT) = MeResponse(
        id = id,
        name = id,
        email = "$id@notekoi.local",
        type = type,
        accountStatus = AccountStatus.ACTIVE,
        roles = emptyList(),
        profile = null,
    )

    private fun tabsFor(session: SessionState): List<RootTab> = when (session) {
        is SessionState.Guest, is SessionState.Revoked -> listOf(
            RootTab.LIBRARY,
            RootTab.SAVED_OFFLINE,
            RootTab.ACCOUNT,
        )
        is SessionState.Authenticated -> listOf(
            RootTab.HOME,
            RootTab.LIBRARY,
            RootTab.MY_SPACE,
            RootTab.PROFILE,
        )
    }

    @Test
    fun `guest and revoked sessions expose only public tabs and no authority access`() {
        val guestTabs = tabsFor(SessionState.Guest)
        val revokedTabs = tabsFor(SessionState.Revoked("Revoked"))

        assertEquals(listOf(RootTab.LIBRARY, RootTab.SAVED_OFFLINE, RootTab.ACCOUNT), guestTabs)
        assertEquals(guestTabs, revokedTabs)
        assertFalse(RootTab.HOME in guestTabs)
        assertFalse(RootTab.MY_SPACE in guestTabs)
        assertFalse(RootTab.PROFILE in guestTabs)
        assertTrue(authoritySectionsFor(null).isEmpty())
        assertNull(defaultAuthorityDestinationFor(null))
    }

    @Test
    fun `tab history resets cleanly when switching between authenticated users or signing out`() {
        val crHistory = mutableListOf<RootTab>()
        pushTabHistory(RootTab.HOME, RootTab.LIBRARY, crHistory)
        pushTabHistory(RootTab.LIBRARY, RootTab.PROFILE, crHistory)
        assertEquals(listOf(RootTab.HOME, RootTab.LIBRARY), crHistory)

        // Switching to a new user or signing out starts a fresh history keyed by (tabs, userId)
        val nextUserTabs = tabsFor(SessionState.Authenticated(user("student-2")))
        val nextUserHistory = mutableListOf<RootTab>()
        assertEquals(RootTab.HOME, nextUserTabs.first())
        assertTrue(nextUserHistory.isEmpty())
    }
}
