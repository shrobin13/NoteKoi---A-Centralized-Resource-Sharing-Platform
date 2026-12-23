package com.notekoi.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.core.ui.theme.NoteKoiTokens

private val sampleTabs = listOf(
    BottomBarTabItem("home", "Home", Icons.Outlined.Home),
    BottomBarTabItem("library", "Library", Icons.AutoMirrored.Outlined.MenuBook),
    BottomBarTabItem("myspace", "My space", Icons.Outlined.BookmarkBorder),
    BottomBarTabItem("profile", "Profile", Icons.Outlined.PersonOutline),
)

private val sampleRoleActions = listOf(
    ShortcutActionItem("colleges", "Colleges", Icons.Outlined.AccountBalance, badgeCount = 0, onClick = {}),
    ShortcutActionItem("depts", "Departments", Icons.Outlined.FolderOpen, badgeCount = 0, onClick = {}),
    ShortcutActionItem("sessions", "Sessions", Icons.Outlined.CalendarMonth, badgeCount = 0, onClick = {}),
    ShortcutActionItem("courses", "Courses", Icons.AutoMirrored.Outlined.MenuBook, badgeCount = 0, onClick = {}),
    ShortcutActionItem("semesters", "Semesters", Icons.Outlined.Description, badgeCount = 0, onClick = {}),
    ShortcutActionItem("subadmins", "Sub-admins", Icons.Outlined.AdminPanelSettings, badgeCount = 2, onClick = {}),
    ShortcutActionItem("overrides", "Overrides", Icons.Outlined.Tune, badgeCount = 0, onClick = {}),
    ShortcutActionItem("logs", "Audit logs", Icons.Outlined.History, badgeCount = 12, onClick = {}),
)

@Composable
private fun RedesignComponentsShowcase(
    isAdminHeader: Boolean = false,
    longText: Boolean = false,
    includeStates: Boolean = false,
) {
    var selectedSegment by remember { mutableIntStateOf(0) }
    var selectedTab by remember { mutableStateOf("home") }
    var inlineQuery by remember { mutableStateOf("") }
    val spacing = NoteKoiTokens.spacing

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                BookHeader(
                    title = when {
                        longText -> "Hi, Farhana Siddiqua Chowdhury"
                        isAdminHeader -> "Platform admin"
                        else -> "Hi, Nadia"
                    },
                    subtitle = when {
                        longText -> "Department of Computer Science and Engineering · Rajshahi College"
                        isAdminHeader -> "API, database and\ncache are running"
                        else -> "3 new files in your\ncourses today"
                    },
                    searchPlaceholder = if (isAdminHeader) "Search users and resources" else "Search notes and courses",
                    onSearchClick = {},
                    onNotificationClick = {},
                    isAdminTone = isAdminHeader,
                    unreadNotificationCount = if (isAdminHeader) 0 else 4,
                    animateBook = false,
                )

                // Overlapping GlassSurface SegmentedSummaryCard
                Column(
                    modifier = Modifier
                        .offset(y = (-42).dp)
                        .padding(horizontal = spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.section),
                ) {
                    SegmentedSummaryCard(
                        state = NoteKoiSectionState.Ready(
                            if (isAdminHeader) {
                                SegmentedSummaryData(
                                    leftTabLabel = "System health",
                                    rightTabLabel = "Colleges",
                                    valueText = "3/3",
                                    description = "services up: API, PostgreSQL, Redis",
                                    actionLabel = "View",
                                )
                            } else {
                                SegmentedSummaryData(
                                    leftTabLabel = if (longText) "Current semester courses" else "This semester",
                                    rightTabLabel = if (longText) "Saved offline vault" else "Saved offline",
                                    valueText = "6",
                                    description = if (longText) {
                                        "courses in Semester 4, Computer Science & Engineering"
                                    } else {
                                        "courses in Semester 4, CSE department"
                                    },
                                    actionLabel = "Open",
                                )
                            },
                        ),
                        selectedIndex = selectedSegment,
                        onSelectTab = { selectedSegment = it },
                        onActionClick = {},
                    )

                    if (isAdminHeader || includeStates) {
                        ShortcutGrid(
                            title = if (longText) "Governance & Management Actions" else "Manage",
                            state = NoteKoiSectionState.Ready(
                                if (longText) {
                                    sampleRoleActions.map {
                                        it.copy(label = "${it.label} Console")
                                    }
                                } else {
                                    sampleRoleActions
                                },
                            ),
                        )
                    }

                    ContinueCard(
                        state = NoteKoiSectionState.Ready(
                            ContinueCardData(
                                title = if (longText) {
                                    "Data Structures and Algorithms: Balanced Search Trees & Heaps (Lecture 12)"
                                } else {
                                    "Data Structures: Trees"
                                },
                                subtitle = "Page 12 of 30",
                                progressFraction = 0.40f,
                                isProtected = longText,
                            ),
                        ),
                        onClick = {},
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Text(
                            text = "Recent files",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        NoteKoiRedesignedFileRow(
                            state = NoteKoiSectionState.Ready(
                                FileRowData(
                                    id = "f1",
                                    title = if (longText) {
                                        "Operating Systems Synchronization & Deadlock Avoidance Complete Lecture Slides"
                                    } else {
                                        "OS Lab Manual — Synchronization"
                                    },
                                    metadata = if (longText) {
                                        "CSE-3103 · Dr. Mahmudul Hasan Chowdhury · v3 · 12.4 MB"
                                    } else {
                                        "CSE-3103 · v2 · 4.2 MB"
                                    },
                                    fileTypeLabel = "PDF",
                                    badges = listOf(
                                        FileRowBadge("Protected", isProtected = true),
                                        FileRowBadge("Saved offline", isSuccess = true),
                                    ),
                                ),
                            ),
                            onClick = {},
                            onMoreClick = {},
                        )
                    }

                    NoteKoiSearchBar(
                        query = inlineQuery,
                        placeholder = "Editable Library search…",
                        onQueryChange = { inlineQuery = it },
                        showLeadingIcon = true,
                    )

                    if (includeStates) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            Text(
                                text = "Component States",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            NoteKoiRedesignedFileRow(
                                state = NoteKoiSectionState.Loading,
                                onClick = {},
                            )
                            NoteKoiRedesignedFileRow(
                                state = NoteKoiSectionState.Empty(
                                    title = "No matching notes",
                                    message = "Try a different keyword or filter.",
                                    actionLabel = "Reset",
                                ),
                                onClick = {},
                            )
                            NoteKoiRedesignedFileRow(
                                state = NoteKoiSectionState.Error(
                                    title = "Couldn't load files",
                                    message = "Server returned an unexpected error.",
                                ),
                                onClick = {},
                                onRetry = {},
                            )
                            NoteKoiRedesignedFileRow(
                                state = NoteKoiSectionState.Offline(),
                                onClick = {},
                                onRetry = {},
                            )
                        }
                    }
                }
            }

            NoteKoiBottomBar(
                tabs = sampleTabs,
                selectedTabId = selectedTab,
                onSelectTab = { selectedTab = it },
            )
        }
    }
}

@Preview(name = "Components - Light (Student)", showBackground = true, widthDp = 390, heightDp = 960)
@Composable
private fun ComponentsLightStudentPreview() {
    NoteKoiTheme(darkTheme = false) {
        RedesignComponentsShowcase(isAdminHeader = false)
    }
}

@Preview(name = "Components - Dark (Admin + ShortcutGrid)", showBackground = true, widthDp = 390, heightDp = 1120)
@Composable
private fun ComponentsDarkAdminPreview() {
    NoteKoiTheme(darkTheme = true) {
        RedesignComponentsShowcase(isAdminHeader = true)
    }
}

@Preview(name = "Components - Long Text (Light)", showBackground = true, widthDp = 390, heightDp = 1180)
@Composable
private fun ComponentsLongTextPreview() {
    NoteKoiTheme(darkTheme = false) {
        RedesignComponentsShowcase(isAdminHeader = false, longText = true, includeStates = true)
    }
}

@Preview(name = "Components - 2x Font Scale (Light)", showBackground = true, widthDp = 390, heightDp = 1500, fontScale = 2.0f)
@Composable
private fun Components2xFontLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        RedesignComponentsShowcase(isAdminHeader = true, longText = false, includeStates = false)
    }
}

@Preview(name = "Components - States (Dark)", showBackground = true, widthDp = 390, heightDp = 1400)
@Composable
private fun ComponentsStatesDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        RedesignComponentsShowcase(isAdminHeader = false, includeStates = true)
    }
}

@Preview(name = "Server Search Picker & Pagination (Light)", showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun ServerSearchPickerLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            NoteKoiServerSearchPickerContent(
                title = "Select session",
                query = "2023",
                placeholder = "Search sessions…",
                selectedId = "s1",
                isSearching = false,
                state = NoteKoiSectionState.Ready(
                    listOf(
                        NoteKoiPickerOption("s1", "2023-24", "Computer Science & Engineering"),
                        NoteKoiPickerOption("s2", "2022-23", "Computer Science & Engineering"),
                        NoteKoiPickerOption("s3", "2021-22", "Electrical & Electronic Engineering"),
                    ),
                ),
                pagination = NoteKoiPaginationState(
                    loadedCount = 3,
                    total = null, // total unknown -> renders "Showing 3+"
                    hasMore = true,
                ),
                onQueryChange = {},
                onSelect = {},
                onLoadMore = {},
                onRetry = {},
            )
        }
    }
}

@Preview(name = "Pagination States (Dark)", showBackground = true, widthDp = 390, heightDp = 420)
@Composable
private fun PaginationStatesDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(NoteKoiTokens.spacing.lg)) {
                NoteKoiPaginationFooter(
                    state = NoteKoiPaginationState(loadedCount = 20, total = 142, hasMore = true),
                    onLoadMore = {},
                )
                NoteKoiPaginationFooter(
                    state = NoteKoiPaginationState(loadedCount = 20, total = null, isLoadingMore = true),
                    onLoadMore = {},
                )
                NoteKoiPaginationFooter(
                    state = NoteKoiPaginationState(
                        loadedCount = 20,
                        total = 142,
                        hasMore = true,
                        errorMessage = "Network timeout while loading page 2.",
                    ),
                    onLoadMore = {},
                )
            }
        }
    }
}

@Preview(name = "Segmented Summary - Tab 0 (Light)", showBackground = true, widthDp = 390)
@Composable
private fun SegmentedSummaryTab0LightPreview() {
    NoteKoiTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.primary) {
            SegmentedSummaryCard(
                state = NoteKoiSectionState.Ready(
                    SegmentedSummaryData(
                        leftTabLabel = "Semester 1",
                        rightTabLabel = "Saved offline",
                        valueText = "6",
                        description = "courses in Semester 1",
                        actionLabel = "Open",
                    ),
                ),
                selectedIndex = 0,
                onSelectTab = {},
                onActionClick = {},
                modifier = Modifier.padding(NoteKoiTokens.spacing.lg),
            )
        }
    }
}

@Preview(name = "Segmented Summary - Tab 1 (Light)", showBackground = true, widthDp = 390)
@Composable
private fun SegmentedSummaryTab1LightPreview() {
    NoteKoiTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.primary) {
            SegmentedSummaryCard(
                state = NoteKoiSectionState.Ready(
                    SegmentedSummaryData(
                        leftTabLabel = "Semester 1",
                        rightTabLabel = "Saved offline",
                        valueText = "4",
                        description = "files saved on this device for offline reading",
                        actionLabel = "Open",
                    ),
                ),
                selectedIndex = 1,
                onSelectTab = {},
                onActionClick = {},
                modifier = Modifier.padding(NoteKoiTokens.spacing.lg),
            )
        }
    }
}

@Preview(name = "Segmented Summary - Tab 1 2x Font (Dark)", showBackground = true, widthDp = 390, fontScale = 2.0f)
@Composable
private fun SegmentedSummaryTab1Dark2xFontPreview() {
    NoteKoiTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SegmentedSummaryCard(
                state = NoteKoiSectionState.Ready(
                    SegmentedSummaryData(
                        leftTabLabel = "Current Semester 1",
                        rightTabLabel = "Saved offline vault",
                        valueText = "4",
                        description = "files saved on this device",
                        actionLabel = "Open",
                    ),
                ),
                selectedIndex = 1,
                onSelectTab = {},
                onActionClick = {},
                modifier = Modifier.padding(NoteKoiTokens.spacing.lg),
            )
        }
    }
}

