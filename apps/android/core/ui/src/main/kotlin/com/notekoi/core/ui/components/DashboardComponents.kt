package com.notekoi.core.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTokens
import com.notekoi.core.ui.theme.noteKoiCardContainerColor
import dev.chrisbanes.haze.HazeState

// =============================================================================
// SegmentedSummaryCard
// =============================================================================

data class SegmentedSummaryData(
    val leftTabLabel: String,
    val rightTabLabel: String,
    val valueText: String,
    val description: String,
    val actionLabel: String,
)

/**
 * Overlapping GlassSurface summary card matching the PNG top floating card.
 * Includes Ready, Loading, Empty, Error (with retry) and Offline states.
 */
@Composable
fun SegmentedSummaryCard(
    state: NoteKoiSectionState<SegmentedSummaryData>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    compactErrorTabs: Pair<String, String>? = null,
    onRetry: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ext = NoteKoiTokens.colors
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    when (state) {
        is NoteKoiSectionState.Loading -> GlassSurface(hazeState = hazeState, modifier = modifier.fillMaxWidth()) {
            NoteKoiLoadingCard(label = "Loading summary…", modifier = Modifier.padding(spacing.sm))
        }
        is NoteKoiSectionState.Empty -> GlassSurface(hazeState = hazeState, modifier = modifier.fillMaxWidth()) {
            NoteKoiEmptyCard(state = state, onAction = onActionClick, modifier = Modifier.padding(spacing.sm))
        }
        is NoteKoiSectionState.Error -> GlassSurface(hazeState = hazeState, modifier = modifier.fillMaxWidth()) {
            if (compactErrorTabs != null && onRetry != null) {
                val trackColor = if (ext.isDark) {
                    colors.onSurface.copy(alpha = 0.10f)
                } else {
                    colors.primary.copy(alpha = 0.12f)
                }
                val activePillColor = if (ext.isDark) ext.activeTab else colors.surfaceContainerLowest
                val activeTextColor = if (ext.isDark) ext.onActiveTab else colors.onSurface
                val reducedMotion = rememberIsReducedMotionEnabled()
                val slideFraction by animateFloatAsState(
                    targetValue = selectedIndex.coerceIn(0, 1).toFloat(),
                    animationSpec = if (reducedMotion) {
                        snap()
                    } else {
                        tween(
                            durationMillis = 450,
                            easing = CubicBezierEasing(0.34f, 1.35f, 0.64f, 1f),
                        )
                    },
                    label = "segmented_pill_slide_err",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    SegmentedToggleTrack(
                        leftLabel = compactErrorTabs.first,
                        rightLabel = compactErrorTabs.second,
                        selectedIndex = selectedIndex,
                        slideFraction = slideFraction,
                        trackColor = trackColor,
                        activePillColor = activePillColor,
                        activeTextColor = activeTextColor,
                        onSelectTab = onSelectTab,
                    )
                    NoteKoiCompactRetryRow(
                        message = "Couldn't load courses",
                        retryLabel = state.retryLabel,
                        onRetry = onRetry,
                    )
                }
            } else {
                NoteKoiErrorCard(state = state, onRetry = onRetry, modifier = Modifier.padding(spacing.sm))
            }
        }
        is NoteKoiSectionState.Offline -> GlassSurface(hazeState = hazeState, modifier = modifier.fillMaxWidth()) {
            NoteKoiOfflineCard(state = state, onRetry = onRetry, modifier = Modifier.padding(spacing.sm))
        }
        is NoteKoiSectionState.Ready -> {
            val data = state.data
            val trackColor = if (ext.isDark) {
                colors.onSurface.copy(alpha = 0.10f)
            } else {
                colors.primary.copy(alpha = 0.12f)
            }
            val activePillColor = if (ext.isDark) {
                ext.activeTab
            } else {
                colors.surfaceContainerLowest
            }
            val activeTextColor = if (ext.isDark) {
                ext.onActiveTab
            } else {
                colors.onSurface
            }
            val reducedMotion = rememberIsReducedMotionEnabled()
            val slideFraction by animateFloatAsState(
                targetValue = selectedIndex.coerceIn(0, 1).toFloat(),
                animationSpec = if (reducedMotion) {
                    snap()
                } else {
                    tween(
                        durationMillis = 450,
                        easing = CubicBezierEasing(0.34f, 1.35f, 0.64f, 1f),
                    )
                },
                label = "segmented_pill_slide",
            )
            val ctaInteractionSource = remember { MutableInteractionSource() }

            GlassSurface(hazeState = hazeState, modifier = modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg),
                ) {
                    // Sliding Segmented Toggle Track (450ms overshoot)
                    SegmentedToggleTrack(
                        leftLabel = data.leftTabLabel,
                        rightLabel = data.rightTabLabel,
                        selectedIndex = selectedIndex,
                        slideFraction = slideFraction,
                        trackColor = trackColor,
                        activePillColor = activePillColor,
                        activeTextColor = activeTextColor,
                        onSelectTab = onSelectTab,
                    )

                    // KPI Value + Description + Pill CTA
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Text(
                            text = data.valueText,
                            style = MaterialTheme.typography.displayLarge,
                            color = colors.primary,
                            maxLines = 1,
                        )
                        Text(
                            text = data.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = onActionClick,
                            interactionSource = ctaInteractionSource,
                            shape = RoundedCornerShape(radii.pill),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (ext.isDark) colors.primary else ext.adminHeader,
                                contentColor = if (ext.isDark) colors.onPrimary else ext.onAdminHeader,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = sizes.minTouchTarget)
                                .pressScale(ctaInteractionSource),
                        ) {
                            Text(
                                text = data.actionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pure geometry for the sliding pill inside [SegmentedToggleTrack].
 * Pill width equals `(trackWidth - 2 * horizontalPadding) / tabCount`, and offset equals
 * `slideFraction * pillWidth` so both ends stay aligned with the tab halves.
 */
data class SegmentedPillLayout(
    val pillWidthPx: Float,
    val pillOffsetPx: Float,
)

fun computeSegmentedPillLayout(
    trackWidthPx: Float,
    horizontalPaddingPx: Float,
    tabCount: Int,
    slideFraction: Float,
): SegmentedPillLayout {
    val safeTabCount = tabCount.coerceAtLeast(1)
    val innerWidth = (trackWidthPx - horizontalPaddingPx * 2f).coerceAtLeast(0f)
    val pillWidth = innerWidth / safeTabCount
    val maxOffset = (innerWidth - pillWidth).coerceAtLeast(0f)
    val overshootPad = pillWidth * 0.15f
    val offset = (slideFraction * pillWidth).coerceIn(-overshootPad, maxOffset + overshootPad)
    return SegmentedPillLayout(
        pillWidthPx = pillWidth,
        pillOffsetPx = offset,
    )
}

@Composable
private fun SegmentedToggleTrack(
    leftLabel: String,
    rightLabel: String,
    selectedIndex: Int,
    slideFraction: Float,
    trackColor: androidx.compose.ui.graphics.Color,
    activePillColor: androidx.compose.ui.graphics.Color,
    activeTextColor: androidx.compose.ui.graphics.Color,
    onSelectTab: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes
    val density = LocalDensity.current
    val tabs = listOf(leftLabel, rightLabel)
    val pillShape = RoundedCornerShape(radii.pill)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(pillShape)
            .background(trackColor),
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val paddingPx = with(density) { spacing.xs.toPx() }
        val pillLayout = computeSegmentedPillLayout(
            trackWidthPx = trackWidthPx,
            horizontalPaddingPx = paddingPx,
            tabCount = tabs.size,
            slideFraction = slideFraction,
        )
        val pillWidth = with(density) { pillLayout.pillWidthPx.toDp() }

        // Inner container clipped to the track so the 450ms overshoot never paints outside.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xs)
                .clip(pillShape),
        ) {
            // Pill layer sized strictly to pillWidth x Row height (matchParentSize is only on the wrapper).
            Box(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .width(pillWidth)
                        .fillMaxHeight()
                        .graphicsLayer { translationX = pillLayout.pillOffsetPx }
                        .shadow(elevation = 2.dp, shape = pillShape)
                        .background(activePillColor, pillShape),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, label ->
                    val isSelected = selectedIndex == index
                    val tabInteractionSource = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = sizes.minTouchTarget)
                            .pressScale(tabInteractionSource)
                            .clip(pillShape)
                            .clickable(
                                interactionSource = tabInteractionSource,
                                indication = null,
                                role = Role.Tab,
                            ) { onSelectTab(index) }
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isSelected) activeTextColor else colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// ShortcutGrid (ROLE ACTIONS ONLY — never used on Student Home)
// =============================================================================

data class ShortcutActionItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val onClick: () -> Unit,
)

/**
 * Role-actions grid (4 columns normally, automatically reflows to 2 columns at >=1.5x font scale).
 * Not intended for Student Home per approved UX rules.
 */
@Composable
fun ShortcutGrid(
    title: String,
    state: NoteKoiSectionState<List<ShortcutActionItem>>,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val spacing = NoteKoiTokens.spacing
    val fontScale = LocalDensity.current.fontScale
    val columns = if (fontScale >= 1.5f) 2 else 4

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        when (state) {
            is NoteKoiSectionState.Loading -> NoteKoiLoadingCard(label = "Loading actions…")
            is NoteKoiSectionState.Empty -> NoteKoiEmptyCard(state = state)
            is NoteKoiSectionState.Error -> NoteKoiErrorCard(state = state, onRetry = onRetry)
            is NoteKoiSectionState.Offline -> NoteKoiOfflineCard(state = state, onRetry = onRetry)
            is NoteKoiSectionState.Ready -> {
                val rows = state.data.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            rowItems.forEach { item ->
                                ShortcutTile(
                                    item = item,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    item: ShortcutActionItem,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val ext = NoteKoiTokens.colors
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(radii.md))
            .clickable(role = Role.Button, onClick = item.onClick)
            .padding(vertical = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                color = noteKoiCardContainerColor(),
                contentColor = ext.orchid,
                shape = RoundedCornerShape(radii.lg),
                shadowElevation = 2.dp,
                border = BorderStroke(sizes.hairline, colors.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.size(58.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = if (ext.isDark) colors.primary else ext.orchid,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                }
            }

            if (item.badgeCount > 0) {
                val badgeText = if (item.badgeCount > 99) "99+" else item.badgeCount.toString()
                Surface(
                    color = colors.primary,
                    contentColor = colors.onPrimary,
                    shape = RoundedCornerShape(radii.pill),
                ) {
                    Text(
                        text = badgeText,
                        style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }

        Text(
            text = item.label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = colors.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// =============================================================================
// ContinueCard
// =============================================================================

data class ContinueCardData(
    val title: String,
    val subtitle: String,
    val progressFraction: Float,
    val isProtected: Boolean = false,
)

/**
 * Resume-reading card with rounded amber progress bar matching the PNG.
 */
@Composable
fun ContinueCard(
    state: NoteKoiSectionState<ContinueCardData>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sectionTitle: String? = "Continue reading",
    onRetry: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ext = NoteKoiTokens.colors
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (!sectionTitle.isNullOrBlank()) {
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when (state) {
            is NoteKoiSectionState.Loading -> NoteKoiLoadingCard(label = "Loading reading history…")
            is NoteKoiSectionState.Empty -> NoteKoiEmptyCard(state = state, onAction = onClick)
            is NoteKoiSectionState.Error -> NoteKoiErrorCard(state = state, onRetry = onRetry)
            is NoteKoiSectionState.Offline -> NoteKoiOfflineCard(state = state, onRetry = onRetry)
            is NoteKoiSectionState.Ready -> {
                val data = state.data
                val cardInteractionSource = remember { MutableInteractionSource() }
                Surface(
                    onClick = onClick,
                    interactionSource = cardInteractionSource,
                    color = noteKoiCardContainerColor(),
                    shape = RoundedCornerShape(radii.xl),
                    shadowElevation = 3.dp,
                    border = BorderStroke(sizes.hairline, colors.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = sizes.minTouchTarget)
                        .pressScale(cardInteractionSource),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.xl, vertical = spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = data.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (data.isProtected) {
                                Surface(
                                    color = colors.tertiaryContainer,
                                    contentColor = colors.onTertiaryContainer,
                                    shape = RoundedCornerShape(radii.pill),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "Protected",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = data.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(modifier = Modifier.height(spacing.xs))

                        LinearProgressIndicator(
                            progress = { data.progressFraction.coerceIn(0f, 1f) },
                            color = ext.progress,
                            trackColor = ext.progressTrack,
                            drawStopIndicator = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.progressBarHeight)
                                .clip(RoundedCornerShape(radii.pill)),
                        )
                    }
                }
            }
        }
    }
}
