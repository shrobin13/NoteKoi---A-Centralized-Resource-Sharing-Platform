package com.notekoi.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme

/**
 * Scale Primitives data model for 100+ items (Colleges, Departments, Sessions, Courses).
 */
data class PickerOption(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val badge: String? = null,
    val groupKey: String? = null,
)

data class PickerGroup(
    val title: String,
    val items: List<PickerOption>,
)

/**
 * Scalable Selector Field:
 * Clean 14.dp rounded outlined clickable field (minHeight = 56.dp, surface fill) showing label,
 * current selection (or placeholder / "N selected"), trailing dropdown chevron,
 * and optional max-3 removable summary pills + "+X more" pill underneath when multiple items are selected.
 * Never renders a giant inline chip cloud.
 */
@Composable
fun NoteKoiSelectorField(
    label: String,
    selectedTitle: String? = null,
    placeholder: String = "Select option",
    selectedPills: List<String> = emptyList(),
    onRemovePill: ((String) -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorMessage: String? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (enabled) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isError -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = enabled, onClick = onClick),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val hasSelection = !selectedTitle.isNullOrBlank() || selectedPills.isNotEmpty()
                val displayText = when {
                    !selectedTitle.isNullOrBlank() -> selectedTitle
                    selectedPills.isNotEmpty() -> "${selectedPills.size} selected"
                    else -> placeholder
                }

                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (hasSelection) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (hasSelection) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )

                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Expand options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        if (selectedPills.isNotEmpty()) {
            val visiblePills = selectedPills.take(3)
            val remainingCount = selectedPills.size - visiblePills.size

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                visiblePills.forEach { pill ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = pill,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (onRemovePill != null) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove $pill",
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onRemovePill(pill) },
                                )
                            }
                        }
                    }
                }

                if (remainingCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = "+$remainingCount more",
                            style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        if (isError && !errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/**
 * Standardized ModalBottomSheet wrapper across NoteKoi:
 * - Guaranteed status bar clearance (never touches or overflows top system bar).
 * - Content-adaptive max height (up to 78% of screen height; short lists wrap compactly).
 * - Extends sheet surface edge-to-edge behind navigation bar while padding inner content cleanly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteKoiModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    maxHeightFraction: Float = 0.78f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * maxHeightFraction).dp
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = { BottomSheetDefaults.DragHandle(width = 36.dp, height = 4.dp) },
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .navigationBarsPadding()
                .imePadding(),
            content = content,
        )
    }
}

/**
 * Content-adaptive ModalBottomSheet for single-item selection at 100+ scale.
 * Supports local filtering, sticky headers, deterministic key LazyColumn, total badge, and pagination.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SearchableSingleSelectSheet(
    title: String,
    groups: List<PickerGroup>,
    selectedId: String?,
    onSelect: (PickerOption) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    onQueryChange: ((String) -> Unit)? = null,
    totalCount: Int? = null,
    onLoadMore: (() -> Unit)? = null,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
) {
    var localQuery by remember(searchQuery) { mutableStateOf(searchQuery) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredGroups = remember(groups, localQuery) {
        if (localQuery.isBlank()) groups
        else groups.mapNotNull { group ->
            val matchingItems = group.items.filter {
                it.title.contains(localQuery, ignoreCase = true) ||
                    (it.subtitle?.contains(localQuery, ignoreCase = true) == true) ||
                    (it.badge?.contains(localQuery, ignoreCase = true) == true)
            }
            if (matchingItems.isNotEmpty()) group.copy(items = matchingItems) else null
        }
    }

    val calculatedTotal = remember(filteredGroups) { filteredGroups.sumOf { it.items.size } }
    val badgeCount = totalCount ?: calculatedTotal

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        SearchableSingleSelectSheetContent(
            title = title,
            filteredGroups = filteredGroups,
            selectedId = selectedId,
            badgeCount = badgeCount,
            localQuery = localQuery,
            onLocalQueryChange = { q ->
                localQuery = q
                onQueryChange?.invoke(q)
            },
            onSelect = onSelect,
            onDismiss = onDismiss,
            onLoadMore = onLoadMore,
            hasMore = hasMore,
            isLoadingMore = isLoadingMore,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SearchableSingleSelectSheetContent(
    title: String,
    filteredGroups: List<PickerGroup>,
    selectedId: String?,
    badgeCount: Int,
    localQuery: String,
    onLocalQueryChange: (String) -> Unit,
    onSelect: (PickerOption) -> Unit,
    onDismiss: () -> Unit,
    onLoadMore: (() -> Unit)? = null,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Sticky Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "$badgeCount",
                                style = NoteKoiMonoStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                // Search Pill Field
                OutlinedTextField(
                    value = localQuery,
                    onValueChange = onLocalQueryChange,
                    placeholder = { Text("Search $title...") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingIcon = {
                        if (localQuery.isNotEmpty()) {
                            IconButton(onClick = { onLocalQueryChange("") }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }

        // LazyColumn with deterministic key & contentType
        if (filteredGroups.isEmpty()) {
            NoteKoiEmptyState(
                title = "No matching items",
                description = "Try searching with a different keyword.",
                icon = Icons.Outlined.SearchOff,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                    filteredGroups.forEach { group ->
                        if (group.title.isNotBlank() && filteredGroups.size > 1) {
                            stickyHeader(key = "header_${group.title}") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = group.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        items(
                            items = group.items,
                            key = { it.id },
                            contentType = { "picker_option" },
                        ) { option ->
                            val isSelected = option.id == selectedId
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                    )
                                },
                                supportingContent = option.subtitle?.let { sub ->
                                    { Text(text = sub, style = MaterialTheme.typography.bodySmall) }
                                },
                                trailingContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        option.badge?.let { badge ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                            ) {
                                                Text(
                                                    text = badge,
                                                    style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    else Color.Transparent,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clickable {
                                        onSelect(option)
                                        onDismiss()
                                    },
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    }

                    if (onLoadMore != null) {
                        item(key = "pagination_footer") {
                            PaginatedFooter(
                                isLoading = isLoadingMore,
                                hasMore = hasMore,
                                onRetry = onLoadMore,
                            )
                        }
                    }
                }
            }
        }
    }

/**
 * Content-adaptive ModalBottomSheet for multi-item selection at 100+ scale.
 * Includes Segmented All/Selected tabs, group select all/deselect, sticky bottom Apply CTA, and pagination.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SearchableMultiSelectSheet(
    title: String,
    groups: List<PickerGroup>,
    selectedIds: Set<String>,
    onSelectionChanged: (Set<String>) -> Unit,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    onQueryChange: ((String) -> Unit)? = null,
    totalCount: Int? = null,
    onLoadMore: (() -> Unit)? = null,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
) {
    var localQuery by remember(searchQuery) { mutableStateOf(searchQuery) }
    var selectedFilterTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Selected
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredGroups = remember(groups, localQuery, selectedFilterTab, selectedIds) {
        groups.mapNotNull { group ->
            val matching = group.items.filter { item ->
                val matchesQuery = localQuery.isBlank() ||
                    item.title.contains(localQuery, ignoreCase = true) ||
                    (item.subtitle?.contains(localQuery, ignoreCase = true) == true)
                val matchesTab = if (selectedFilterTab == 1) item.id in selectedIds else true
                matchesQuery && matchesTab
            }
            if (matching.isNotEmpty()) group.copy(items = matching) else null
        }
    }

    val totalItemsCount = remember(groups) { groups.sumOf { it.items.size } }

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header + Search + Tabs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close")
                        }
                    }

                    // Search Pill
                    OutlinedTextField(
                        value = localQuery,
                        onValueChange = { q ->
                            localQuery = q
                            onQueryChange?.invoke(q)
                        },
                        placeholder = { Text("Search $title...") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingIcon = {
                            if (localQuery.isNotEmpty()) {
                                IconButton(onClick = {
                                    localQuery = ""
                                    onQueryChange?.invoke("")
                                }) {
                                    Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Segmented Filter Tabs + Clear All Action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = selectedFilterTab == 0,
                                onClick = { selectedFilterTab = 0 },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            ) {
                                Text("All (${totalCount ?: totalItemsCount})")
                            }
                            SegmentedButton(
                                selected = selectedFilterTab == 1,
                                onClick = { selectedFilterTab = 1 },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            ) {
                                Text("Selected (${selectedIds.size})")
                            }
                        }

                        if (selectedIds.isNotEmpty()) {
                            TextButton(
                                onClick = { onSelectionChanged(emptySet()) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Clear all", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            // List of Options
            if (filteredGroups.isEmpty()) {
                NoteKoiEmptyState(
                    title = if (selectedFilterTab == 1) "No items selected" else "No matching items",
                    description = if (selectedFilterTab == 1) "Select items from the 'All' tab to filter." else "Try searching with a different term.",
                    icon = Icons.Outlined.FilterList,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    filteredGroups.forEach { group ->
                        val groupItemIds = group.items.map { it.id }.toSet()
                        val isAllGroupSelected = groupItemIds.isNotEmpty() && groupItemIds.all { it in selectedIds }

                        stickyHeader(key = "header_${group.title}") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = group.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(
                                        onClick = {
                                            val updated = selectedIds.toMutableSet()
                                            if (isAllGroupSelected) {
                                                updated.removeAll(groupItemIds)
                                            } else {
                                                updated.addAll(groupItemIds)
                                            }
                                            onSelectionChanged(updated)
                                        },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text(
                                            text = if (isAllGroupSelected) "Deselect group" else "Select group",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                }
                            }
                        }

                        items(
                            items = group.items,
                            key = { it.id },
                            contentType = { "checkbox_option" },
                        ) { option ->
                            val isChecked = option.id in selectedIds
                            ListItem(
                                leadingContent = {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            val updated = selectedIds.toMutableSet()
                                            if (checked) updated.add(option.id) else updated.remove(option.id)
                                            onSelectionChanged(updated)
                                        },
                                    )
                                },
                                headlineContent = {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                    )
                                },
                                supportingContent = option.subtitle?.let { sub ->
                                    { Text(text = sub, style = MaterialTheme.typography.bodySmall) }
                                },
                                trailingContent = option.badge?.let { badge ->
                                    {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text = badge,
                                                style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clickable {
                                        val updated = selectedIds.toMutableSet()
                                        if (isChecked) updated.remove(option.id) else updated.add(option.id)
                                        onSelectionChanged(updated)
                                    },
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    }

                    if (onLoadMore != null) {
                        item(key = "pagination_footer") {
                            PaginatedFooter(
                                isLoading = isLoadingMore,
                                hasMore = hasMore,
                                onRetry = onLoadMore,
                            )
                        }
                    }
                }
            }

            // Sticky Bottom Footer Bar with 52.dp Apply Pill CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Box(
                    modifier = Modifier.padding(16.dp),
                ) {
                    Button(
                        onClick = {
                            onApply(selectedIds)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp),
                    ) {
                        Text(
                            text = "Apply (${selectedIds.size} selected)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared Paginated Footer handling Loading, Error with Retry button, and End of List states.
 */
@Composable
fun PaginatedFooter(
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    error: String? = null,
    hasMore: Boolean = true,
    onRetry: (() -> Unit)? = null,
    endOfListText: String = "No more items",
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Loading more...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            !error.isNullOrBlank() -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (onRetry != null) {
                        OutlinedButton(
                            onClick = onRetry,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
            !hasMore -> {
                Text(
                    text = endOfListText,
                    style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@androidx.compose.ui.tooling.preview.Preview(
    name = "Selector Field Preview - Light",
    showBackground = true,
    widthDp = 390,
)
@Composable
private fun NoteKoiSelectorFieldPreview() {
    com.notekoi.core.ui.theme.NoteKoiTheme(darkTheme = false) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NoteKoiSelectorField(
                label = "College",
                selectedTitle = "Rajshahi University of Engineering & Technology",
                onClick = {},
            )
            NoteKoiSelectorField(
                label = "Target Sessions",
                selectedPills = listOf("CSE 2023-24", "CSE 2022-23", "EEE 2023-24", "ME 2021-22", "Civil 2020-21"),
                onRemovePill = {},
                onClick = {},
            )
        }
    }
}

@Preview(name = "Compact Sheet Short List", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun CompactSheetShortListPreview() {
    NoteKoiTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = (844 * 0.78f).dp),
            ) {
                SearchableSingleSelectSheetContent(
                    title = "Select College",
                    filteredGroups = listOf(
                        PickerGroup(
                            "Colleges",
                            listOf(
                                PickerOption("c1", "NoteKoi Demo College", badge = "NDC"),
                                PickerOption("c2", "Rajshahi University of Engineering & Technology", badge = "RUET"),
                            ),
                        ),
                    ),
                    selectedId = "c1",
                    badgeCount = 2,
                    localQuery = "",
                    onLocalQueryChange = {},
                    onSelect = {},
                    onDismiss = {},
                )
            }
        }
    }
}
