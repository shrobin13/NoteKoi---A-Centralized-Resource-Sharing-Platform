package com.notekoi.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTokens
import com.notekoi.core.ui.theme.noteKoiCardContainerColor
import dev.chrisbanes.haze.HazeState

// =============================================================================
// FileRow (named NoteKoiRedesignedFileRow to avoid clashing with legacy NoteKoiFileRow)
// =============================================================================

data class FileRowBadge(
    val label: String,
    val isWarning: Boolean = false,
    val isSuccess: Boolean = false,
    val isProtected: Boolean = false,
)

data class FileRowData(
    val id: String,
    val title: String,
    val metadata: String,
    val fileTypeLabel: String,
    val badges: List<FileRowBadge> = emptyList(),
)

/**
 * Scalable file row enforcing >= 12sp text, 48dp overflow touch target,
 * wrapping FlowRow badges, and long-text resilience.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteKoiRedesignedFileRow(
    state: NoteKoiSectionState<FileRowData>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMoreClick: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ext = NoteKoiTokens.colors
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    when (state) {
        is NoteKoiSectionState.Loading -> NoteKoiLoadingCard(label = "Loading file…", modifier = modifier)
        is NoteKoiSectionState.Empty -> NoteKoiEmptyCard(state = state, onAction = onClick, modifier = modifier)
        is NoteKoiSectionState.Error -> NoteKoiErrorCard(state = state, onRetry = onRetry, modifier = modifier)
        is NoteKoiSectionState.Offline -> NoteKoiOfflineCard(state = state, onRetry = onRetry, modifier = modifier)
        is NoteKoiSectionState.Ready -> {
            val data = state.data
            val rowInteractionSource = remember { MutableInteractionSource() }
            Surface(
                onClick = onClick,
                interactionSource = rowInteractionSource,
                color = noteKoiCardContainerColor(),
                shape = RoundedCornerShape(radii.lg),
                border = BorderStroke(sizes.hairline, colors.outlineVariant.copy(alpha = 0.6f)),
                modifier = modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = sizes.minTouchTarget)
                    .pressScale(rowInteractionSource),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = spacing.md,
                            end = if (onMoreClick != null) spacing.xs else spacing.md,
                            top = spacing.md,
                            bottom = spacing.md,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    // File-type pill badge (>= 12sp)
                    Surface(
                        color = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        shape = RoundedCornerShape(radii.sm),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 44.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = spacing.sm),
                        ) {
                            Text(
                                text = data.fileTypeLabel,
                                style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                        }
                    }

                    // Title + metadata + wrapping status badges
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = data.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = data.metadata,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (data.badges.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                data.badges.forEach { badge ->
                                    val container = when {
                                        badge.isProtected -> colors.tertiaryContainer
                                        badge.isWarning -> ext.warningContainer
                                        badge.isSuccess -> ext.successContainer
                                        else -> colors.secondaryContainer
                                    }
                                    val content = when {
                                        badge.isProtected -> colors.onTertiaryContainer
                                        badge.isWarning -> ext.onWarningContainer
                                        badge.isSuccess -> ext.onSuccessContainer
                                        else -> colors.onSecondaryContainer
                                    }
                                    Surface(
                                        color = container,
                                        contentColor = content,
                                        shape = RoundedCornerShape(radii.pill),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                        ) {
                                            if (badge.isProtected) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Lock,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                            }
                                            Text(
                                                text = badge.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (onMoreClick != null) {
                        IconButton(
                            onClick = onMoreClick,
                            modifier = Modifier.size(sizes.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More actions for ${data.title}",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// Floating BottomBar
// =============================================================================

data class BottomBarTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val hasDot: Boolean = false,
)

/**
 * Floating pill-shaped glass BottomBar matching the PNGs.
 * Uses Haze backdrop blur when [hazeState] is provided (RenderEffect on API 31+,
 * translucent frosted fallback on API 26-30).
 * Active tab uses the warm gold activeTab pill (#F0D9AC light / #50391A dark).
 * Keeps full tab labels (including "My Space") and shows labels only on the selected
 * tab when fontScale >= 1.5f (avoids "My S..." / "Cons..." truncation on 360dp phones)
 * while preserving TalkBack contentDescription on all tabs.
 */
@Composable
fun NoteKoiBottomBar(
    tabs: List<BottomBarTabItem>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ext = NoteKoiTokens.colors
    val spacing = NoteKoiTokens.spacing
    val sizes = NoteKoiTokens.sizes
    val hideUnselectedLabels = LocalDensity.current.fontScale >= 1.5f
    val outerHorizontalPadding = if (tabs.size >= 5) spacing.md else spacing.lg
    val tabInnerHorizontalPadding = if (tabs.size >= 5) 2.dp else spacing.xs
    val tabGap = if (tabs.size >= 5) 2.dp else spacing.xs

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = outerHorizontalPadding, vertical = spacing.sm),
    ) {
        GlassSurface(
            hazeState = hazeState,
            cornerRadius = 32.dp,
            elevation = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tabGap),
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab.id == selectedTabId
                    val showLabel = !hideUnselectedLabels || isSelected
                    val tabInteractionSource = remember { MutableInteractionSource() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(if (hideUnselectedLabels && isSelected) 1.55f else 1f)
                            .defaultMinSize(minHeight = sizes.minTouchTarget)
                            .pressScale(tabInteractionSource)
                            .clip(RoundedCornerShape(28.dp))
                            .then(
                                if (isSelected) Modifier.background(ext.activeTab) else Modifier,
                            )
                            .semantics {
                                contentDescription = if (tab.hasDot) "${tab.label}, items need review" else tab.label
                            }
                            .clickable(
                                interactionSource = tabInteractionSource,
                                indication = null,
                                role = Role.Tab,
                            ) { onSelectTab(tab.id) }
                            .padding(horizontal = tabInnerHorizontalPadding, vertical = spacing.sm),
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.icon,
                                contentDescription = null,
                                tint = if (isSelected) ext.onActiveTab else colors.onSurfaceVariant,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                            if (tab.hasDot) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(colors.error),
                                )
                            }
                        }
                        if (showLabel) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isSelected) ext.onActiveTab else colors.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
