package com.notekoi.feature.inbox

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.notekoi.core.model.NotificationItem
import com.notekoi.core.model.NotificationPayload
import com.notekoi.core.model.NotificationType
import com.notekoi.core.network.ApiErrorMapper
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.ui.components.NoteKoiEmptyState
import com.notekoi.core.ui.components.NoteKoiErrorState
import com.notekoi.core.ui.components.NoteKoiLoadingState
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class InboxUiState(
    val items: List<NotificationItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val unreadCount: Int get() = items.count { it.readAt == null }
}

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val api: NoteKoiApi,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InboxUiState())
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { api.listNotifications().data }
                .onSuccess { list -> _uiState.update { it.copy(isLoading = false, items = list) } }
                .onFailure { err ->
                    val mapped = ApiErrorMapper.fromThrowable(err)
                    _uiState.update { it.copy(isLoading = false, errorMessage = mapped.message) }
                }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    items = current.items.map { item ->
                        if (item.readAt == null) item.copy(readAt = Instant.now().toString()) else item
                    }
                )
            }
            runCatching { api.markAllNotificationsRead() }
                .onSuccess { load() }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    items = current.items.map { item ->
                        if (item.id == id && item.readAt == null) item.copy(readAt = Instant.now().toString()) else item
                    }
                )
            }
            runCatching { api.markNotificationRead(id) }
        }
    }
}

// ---------------------------------------------------------------------------
// Stateful Inbox Screen
// ---------------------------------------------------------------------------

@Composable
fun InboxScreen(
    onOpenResource: (String) -> Unit = {},
    onOpenMySpace: () -> Unit = {},
    onOpenReview: () -> Unit = {},
    onBrowseLibrary: () -> Unit = {},
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    InboxContent(
        state = state,
        onMarkAllRead = viewModel::markAllRead,
        onNotificationClick = { notification ->
            if (notification.readAt == null) {
                viewModel.markNotificationRead(notification.id)
            }
            val resId = notification.payload.resourceId
            if (resId != null) {
                onOpenResource(resId)
            } else {
                when (notification.type) {
                    NotificationType.RESOURCE_APPROVED,
                    NotificationType.RESOURCE_REJECTED,
                    NotificationType.RESOURCE_DELETED,
                    NotificationType.RESOURCE_UPDATED -> onOpenMySpace()
                    NotificationType.DELETION_APPROVED,
                    NotificationType.DELETION_DENIED -> onOpenReview()
                    NotificationType.RESOURCE_SHARED,
                    NotificationType.PROMOTION_REQUESTED,
                    NotificationType.PROMOTION_APPROVED,
                    NotificationType.PROMOTION_DISMISSED -> onOpenMySpace()
                }
            }
        },
        onBrowseLibrary = onBrowseLibrary,
        onRetry = viewModel::load,
    )
}

// ---------------------------------------------------------------------------
// Stateless Inbox Content
// ---------------------------------------------------------------------------

@Composable
fun InboxContent(
    state: InboxUiState,
    onMarkAllRead: () -> Unit,
    onNotificationClick: (NotificationItem) -> Unit,
    onBrowseLibrary: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Unread Summary & Mark All Read Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (state.unreadCount > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(
                    text = if (state.unreadCount > 0) "${state.unreadCount} unread" else "All caught up",
                    style = NoteKoiMonoStyle.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (state.unreadCount > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            if (state.unreadCount > 0) {
                TextButton(
                    onClick = onMarkAllRead,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        text = "Mark all read",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        when {
            state.isLoading && state.items.isEmpty() -> NoteKoiLoadingState("Loading notifications...")
            state.errorMessage != null && state.items.isEmpty() -> NoteKoiErrorState(
                message = state.errorMessage,
                onRetry = onRetry,
            )
            state.items.isEmpty() -> NoteKoiEmptyState(
                title = "All caught up",
                description = "Approvals, rejections, and shared resource updates will appear here.",
                icon = Icons.Outlined.NotificationsNone,
                actionLabel = "Browse Library",
                onAction = onBrowseLibrary,
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.items, key = { it.id }) { item ->
                    NotificationCard(
                        item = item,
                        onClick = { onNotificationClick(item) },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Notification Card
// ---------------------------------------------------------------------------

@Composable
private fun NotificationCard(
    item: NotificationItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUnread = item.readAt == null
    val (icon, iconTint, iconBg) = when (item.type) {
        NotificationType.RESOURCE_APPROVED -> Triple(
            Icons.Outlined.CheckCircle,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer,
        )
        NotificationType.RESOURCE_REJECTED -> Triple(
            Icons.Outlined.ErrorOutline,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer,
        )
        NotificationType.RESOURCE_SHARED -> Triple(
            Icons.Outlined.Share,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer,
        )
        NotificationType.RESOURCE_DELETED -> Triple(
            Icons.Outlined.DeleteOutline,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer,
        )
        NotificationType.DELETION_APPROVED -> Triple(
            Icons.Outlined.DeleteForever,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        NotificationType.DELETION_DENIED -> Triple(
            Icons.Outlined.Security,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer,
        )
        NotificationType.RESOURCE_UPDATED -> Triple(
            Icons.Outlined.Update,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer,
        )
        NotificationType.PROMOTION_REQUESTED -> Triple(
            Icons.Outlined.Upgrade,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer,
        )
        NotificationType.PROMOTION_APPROVED -> Triple(
            Icons.Outlined.Verified,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer,
        )
        NotificationType.PROMOTION_DISMISSED -> Triple(
            Icons.Outlined.Block,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer,
        )
    }

    Surface(
        color = if (isUnread) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isUnread) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Icon container
            Surface(
                shape = CircleShape,
                color = iconBg,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Text column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.displayTitle(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp),
                    )
                    Text(
                        text = formatRelativeTimestamp(item.createdAt),
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = item.displayBody(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )

                if (isUnread) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            text = "Unread",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

private fun formatRelativeTimestamp(isoDate: String): String {
    return runCatching {
        val instant = Instant.parse(isoDate)
        val now = Instant.now()
        val minutes = ChronoUnit.MINUTES.between(instant, now)
        val hours = ChronoUnit.HOURS.between(instant, now)
        val days = ChronoUnit.DAYS.between(instant, now)

        when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days == 1L -> "Yesterday"
            days < 7 -> "${days}d ago"
            else -> {
                val zdt = instant.atZone(ZoneId.systemDefault())
                DateTimeFormatter.ofPattern("MMM d").format(zdt)
            }
        }
    }.getOrDefault("Recently")
}

// ---------------------------------------------------------------------------
// Previews (Warm Paper Light & Pine Charcoal Dark)
// ---------------------------------------------------------------------------

private val previewNotifications = listOf(
    NotificationItem(
        id = "n1",
        type = NotificationType.RESOURCE_APPROVED,
        payload = NotificationPayload(resourceId = "r1", resourceTitle = "Operating Systems Virtual Memory"),
        readAt = null,
        createdAt = Instant.now().minus(35, ChronoUnit.MINUTES).toString(),
    ),
    NotificationItem(
        id = "n2",
        type = NotificationType.RESOURCE_SHARED,
        payload = NotificationPayload(resourceId = "r2", resourceTitle = "DBMS Normalization Cheat Sheet", sessionName = "CSE 2022-23"),
        readAt = null,
        createdAt = Instant.now().minus(2, ChronoUnit.HOURS).toString(),
    ),
    NotificationItem(
        id = "n3",
        type = NotificationType.RESOURCE_REJECTED,
        payload = NotificationPayload(resourceId = "r3", resourceTitle = "Compiler Design Lab 3", reason = "Pages 3 and 4 cut off"),
        readAt = "2026-11-29T10:00:00Z",
        createdAt = Instant.now().minus(1, ChronoUnit.DAYS).toString(),
    ),
    NotificationItem(
        id = "n4",
        type = NotificationType.RESOURCE_DELETED,
        payload = NotificationPayload(resourceTitle = "Duplicate Midterm Qs"),
        readAt = "2026-11-28T09:00:00Z",
        createdAt = Instant.now().minus(3, ChronoUnit.DAYS).toString(),
    ),
)

@Preview(name = "Inbox - Light (Warm Paper)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun InboxLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        InboxContent(
            state = InboxUiState(items = previewNotifications),
            onMarkAllRead = {},
            onNotificationClick = {},
            onBrowseLibrary = {},
            onRetry = {},
        )
    }
}

@Preview(name = "Inbox - Empty Dark (Pine Charcoal)", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun InboxEmptyDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        InboxContent(
            state = InboxUiState(items = emptyList()),
            onMarkAllRead = {},
            onNotificationClick = {},
            onBrowseLibrary = {},
            onRetry = {},
        )
    }
}
