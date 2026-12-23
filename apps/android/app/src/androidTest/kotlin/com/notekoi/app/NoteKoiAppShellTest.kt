package com.notekoi.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.notekoi.core.auth.SessionState
import com.notekoi.core.model.*
import com.notekoi.core.ui.theme.NoteKoiTheme
import org.junit.Rule
import org.junit.Test

class NoteKoiAppShellTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleUser(
        type: UserType = UserType.STUDENT,
        verificationStatus: ProfileVerificationStatus = ProfileVerificationStatus.ACTIVE,
        roles: List<PublicRole> = emptyList(),
    ): MeResponse = MeResponse(
        id = "user-1",
        name = "Test User",
        email = "test@notekoi.edu",
        type = type,
        accountStatus = AccountStatus.ACTIVE,
        emailVerifiedAt = "2026-11-29T00:00:00Z",
        profile = UserProfileView(
            kind = if (type == UserType.TEACHER) "teacher" else "student",
            id = "prof-1",
            college = EntityRef("col-1", "Test College"),
            department = EntityRef("dept-1", "CSE"),
            session = EntityRef("sess-1", "2022-23"),
            regNo = "2022-001",
            verificationStatus = verificationStatus,
        ),
        roles = roles,
    )

    @Test
    fun guestSession_showsLibrarySavedOfflineAndSignIn_hidesUploadFab() {
        composeRule.setContent {
            NoteKoiTheme {
                NoteKoiAppShell(
                    session = SessionState.Guest,
                    useRail = false,
                    onAcknowledgeRevocation = {},
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
        composeRule.onNodeWithText("Saved offline").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertDoesNotExist()
        composeRule.onNodeWithText("Upload").assertDoesNotExist()
    }

    @Test
    fun activeStudentOffline_hidesUploadFabAndShowsOfflineChip() {
        composeRule.setContent {
            NoteKoiTheme {
                NoteKoiAppShell(
                    session = SessionState.Authenticated(
                        user = sampleUser(),
                        isOffline = true,
                    ),
                    useRail = false,
                    onAcknowledgeRevocation = {},
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithText("Offline").assertIsDisplayed()
        composeRule.onNodeWithText("My Space").assertIsDisplayed()
        composeRule.onNodeWithText("Profile").assertIsDisplayed()
        composeRule.onNodeWithText("Upload").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Open authority menu").assertDoesNotExist()
    }

    @Test
    fun crSession_showsAuthorityMenuButtonAndUploadFabWhenOnline() {
        val crRole = PublicRole(
            id = "role-1",
            role = UserRoleType.CR,
            scope = RoleScope.DEPARTMENT_SESSION,
        )
        composeRule.setContent {
            NoteKoiTheme {
                NoteKoiAppShell(
                    session = SessionState.Authenticated(
                        user = sampleUser(roles = listOf(crRole)),
                        isOffline = false,
                    ),
                    useRail = false,
                    onAcknowledgeRevocation = {},
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithText("Console").assertIsDisplayed()
        composeRule.onNodeWithText("Upload").assertIsDisplayed()
        composeRule.onNodeWithText("Manage").assertDoesNotExist()
    }

    @Test
    fun platformAdminSession_showsConsoleTabAndFiveTabs() {
        composeRule.setContent {
            NoteKoiTheme {
                NoteKoiAppShell(
                    session = SessionState.Authenticated(
                        user = sampleUser(type = UserType.PLATFORM_ADMIN),
                        isOffline = false,
                    ),
                    useRail = false,
                    onAcknowledgeRevocation = {},
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithText("Console").assertIsDisplayed()
        composeRule.onNodeWithText("Profile").assertIsDisplayed()
        composeRule.onNodeWithText("Manage").assertDoesNotExist()
    }

    @Test
    fun revokedSession_showsRecoveryDialog() {
        composeRule.setContent {
            NoteKoiTheme {
                NoteKoiAppShell(
                    session = SessionState.Revoked("Token revoked."),
                    useRail = false,
                    onAcknowledgeRevocation = {},
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithText("Session Revoked").assertIsDisplayed()
    }
}
