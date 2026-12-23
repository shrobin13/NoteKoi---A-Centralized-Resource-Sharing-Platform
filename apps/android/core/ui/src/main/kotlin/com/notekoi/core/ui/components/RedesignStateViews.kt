package com.notekoi.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notekoi.core.ui.theme.NoteKoiTokens

/**
 * Compact single-line retry row used inside individual sections whose request failed
 * (avoids stacking duplicate full offline/error banners below the main status banner).
 */
@Composable
fun NoteKoiCompactRetryRow(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = "Retry",
) {
    val colors = MaterialTheme.colorScheme
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    Surface(
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurfaceVariant,
        shape = RoundedCornerShape(radii.md),
        border = BorderStroke(sizes.hairline, colors.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sizes.minTouchTarget),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacing.md, end = spacing.xs, top = spacing.xs, bottom = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconSm),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.defaultMinSize(minHeight = sizes.minTouchTarget),
            ) {
                Text(
                    text = retryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Shared UI state wrapper for independently loaded sections and redesigned components.
 */
sealed interface NoteKoiSectionState<out T> {
    data object Loading : NoteKoiSectionState<Nothing>
    data class Empty(
        val title: String,
        val message: String,
        val actionLabel: String? = null,
    ) : NoteKoiSectionState<Nothing>
    data class Error(
        val title: String = "Couldn't load this section",
        val message: String = "Please check your connection and try again.",
        val retryLabel: String = "Retry",
    ) : NoteKoiSectionState<Nothing>
    data class Offline(
        val title: String = "Offline mode",
        val message: String = "Saved files remain available offline.",
        val actionLabel: String? = "Retry",
    ) : NoteKoiSectionState<Nothing>
    data class Ready<T>(val data: T) : NoteKoiSectionState<T>
}

@Composable
fun NoteKoiInlineStateCard(
    title: String,
    message: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    isLoading: Boolean = false,
) {
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(radii.lg),
        border = BorderStroke(sizes.hairline, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = contentColor,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(sizes.iconMd),
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(sizes.iconMd),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.9f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(radii.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = sizes.minTouchTarget),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun NoteKoiLoadingCard(
    label: String = "Loading…",
    modifier: Modifier = Modifier,
) {
    NoteKoiInlineStateCard(
        title = label,
        message = "Fetching the latest data.",
        icon = Icons.Outlined.Inbox,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        isLoading = true,
        modifier = modifier,
    )
}

@Composable
internal fun NoteKoiEmptyCard(
    state: NoteKoiSectionState.Empty,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    NoteKoiInlineStateCard(
        title = state.title,
        message = state.message,
        icon = Icons.Outlined.Inbox,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        actionLabel = state.actionLabel,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
internal fun NoteKoiErrorCard(
    state: NoteKoiSectionState.Error,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    NoteKoiInlineStateCard(
        title = state.title,
        message = state.message,
        icon = Icons.Outlined.ErrorOutline,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        actionLabel = if (onRetry != null) state.retryLabel else null,
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
internal fun NoteKoiOfflineCard(
    state: NoteKoiSectionState.Offline,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ext = NoteKoiTokens.colors
    NoteKoiInlineStateCard(
        title = state.title,
        message = state.message,
        icon = Icons.Outlined.CloudOff,
        containerColor = ext.warningContainer,
        contentColor = ext.onWarningContainer,
        actionLabel = if (onRetry != null) state.actionLabel else null,
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
internal fun NoteKoiLoadingBarPlaceholder(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(NoteKoiTokens.sizes.progressBarHeight),
    )
}

/**
 * Pagination state for server-paginated LazyColumns and pickers.
 * [total] is nullable so lists without a server count never display a fabricated total.
 */
data class NoteKoiPaginationState(
    val loadedCount: Int,
    val total: Int? = null,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Reusable footer for paginated lists (load more, loading, error retry, and
 * "Showing X" vs "Showing X of Y" when total is known vs unknown).
 */
@Composable
fun NoteKoiPaginationFooter(
    state: NoteKoiPaginationState,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = spacing.md, horizontal = spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        if (state.loadedCount > 0) {
            val countLabel = if (state.total != null) {
                "Showing ${state.loadedCount} of ${state.total}"
            } else if (state.hasMore) {
                "Showing ${state.loadedCount}+"
            } else {
                "Showing ${state.loadedCount}"
            }
            Text(
                text = countLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when {
            state.isLoadingMore -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    modifier = Modifier.defaultMinSize(minHeight = sizes.minTouchTarget),
                ) {
                    CircularProgressIndicator(
                        color = colors.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                    Text(
                        text = "Loading more…",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            !state.errorMessage.isNullOrBlank() -> {
                NoteKoiInlineStateCard(
                    title = "Couldn't load more items",
                    message = state.errorMessage,
                    icon = Icons.Outlined.ErrorOutline,
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                    actionLabel = "Retry",
                    onAction = onLoadMore,
                )
            }
            state.hasMore -> {
                Button(
                    onClick = onLoadMore,
                    shape = RoundedCornerShape(radii.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = sizes.minTouchTarget),
                ) {
                    Text(
                        text = "Load more",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Row model for server-searched pickers (courses, sessions, colleges, students, teachers).
 */
data class NoteKoiPickerOption(
    val id: String,
    val title: String,
    val subtitle: String? = null,
)

/**
 * Reusable server-searched, paginated picker body built strictly from core/ui primitives.
 * Caller supplies debounced server search and page loading; handles loading, empty,
 * error, offline, and load-more footer (with nullable total count).
 */
@Composable
fun NoteKoiServerSearchPickerContent(
    title: String,
    query: String,
    placeholder: String,
    state: NoteKoiSectionState<List<NoteKoiPickerOption>>,
    onQueryChange: (String) -> Unit,
    onSelect: (NoteKoiPickerOption) -> Unit,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    isSearching: Boolean = false,
    pagination: NoteKoiPaginationState? = null,
    onSearchSubmit: () -> Unit = {},
    onLoadMore: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        NoteKoiSearchBar(
            query = query,
            placeholder = placeholder,
            onQueryChange = onQueryChange,
            onSearch = onSearchSubmit,
            showLeadingIcon = true,
            isLoading = isSearching,
        )

        when (state) {
            is NoteKoiSectionState.Loading -> NoteKoiLoadingCard(label = "Searching…")
            is NoteKoiSectionState.Empty -> NoteKoiEmptyCard(state = state, onAction = onRetry)
            is NoteKoiSectionState.Error -> NoteKoiErrorCard(state = state, onRetry = onRetry)
            is NoteKoiSectionState.Offline -> NoteKoiOfflineCard(state = state, onRetry = onRetry)
            is NoteKoiSectionState.Ready -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    items(state.data, key = { it.id }) { option ->
                        val isSelected = option.id == selectedId
                        Surface(
                            onClick = { onSelect(option) },
                            color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
                            contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                            shape = RoundedCornerShape(radii.md),
                            border = BorderStroke(
                                sizes.hairline,
                                if (isSelected) colors.primary else colors.outlineVariant.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = sizes.minTouchTarget),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.md, vertical = spacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!option.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = option.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Selected",
                                        tint = colors.primary,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                }
                            }
                        }
                    }

                    if (pagination != null && onLoadMore != null) {
                        item(key = "__pagination_footer__") {
                            NoteKoiPaginationFooter(
                                state = pagination,
                                onLoadMore = onLoadMore,
                            )
                        }
                    }
                }
            }
        }
    }
}


