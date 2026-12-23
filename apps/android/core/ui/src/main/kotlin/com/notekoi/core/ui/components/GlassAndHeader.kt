package com.notekoi.core.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/**
 * Translucent glass surface backed by Haze (`dev.chrisbanes.haze:haze:1.1.1`) when [hazeState]
 * is provided (applied only to the summary card and floating bottom bar).
 *
 * Haze 1.1.1 uses native RenderEffect blur on Android 12+ (API 31+) and falls back to the
 * translucent [fallbackTint] scrim on Android 11 and below (API 26-30).
 * Real blur on Android 11 and below needs a newer Haze release (RenderScript fallback) and
 * a Kotlin/Compose upgrade, planned as a separate task (see SCALABILITY-ISSUES.md once merged).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    cornerRadius: Dp = NoteKoiTokens.radii.xl,
    elevation: Dp = 8.dp,
    blurRadius: Dp = 20.dp,
    borderColor: Color = NoteKoiTokens.colors.glassBorder,
    content: @Composable BoxScope.() -> Unit,
) {
    val ext = NoteKoiTokens.colors
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(cornerRadius)

    val topFill = if (ext.isDark) {
        colors.surfaceContainer.copy(alpha = if (hazeState != null) 0.72f else 0.86f)
    } else {
        colors.surfaceContainerLowest.copy(alpha = if (hazeState != null) 0.68f else 0.80f)
    }
    val bottomFill = if (ext.isDark) {
        colors.surfaceContainer.copy(alpha = if (hazeState != null) 0.88f else 0.96f)
    } else {
        colors.surfaceContainerLowest.copy(alpha = if (hazeState != null) 0.88f else 0.97f)
    }
    val fallbackColor = if (ext.isDark) {
        colors.surfaceContainer.copy(alpha = 0.86f)
    } else {
        colors.surfaceContainerLowest.copy(alpha = 0.82f)
    }
    val tintColor = if (ext.isDark) {
        colors.surfaceContainer.copy(alpha = 0.58f)
    } else {
        colors.surfaceContainerLowest.copy(alpha = 0.58f)
    }

    val blurModifier = if (hazeState != null) {
        val hazeBackgroundColor = if (ext.isDark) colors.background else colors.surfaceContainerLowest
        Modifier.hazeChild(state = hazeState) {
            blurEnabled = true
            backgroundColor = hazeBackgroundColor
            this.blurRadius = blurRadius
            tints = listOf(HazeTint(tintColor))
            fallbackTint = HazeTint(fallbackColor)
        }
    } else {
        Modifier.background(
            Brush.verticalGradient(colors = listOf(topFill, bottomFill)),
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = ext.adminHeader.copy(alpha = 0.22f),
                spotColor = ext.adminHeader.copy(alpha = 0.24f),
            )
            .clip(shape)
            .then(blurModifier)
            .then(
                if (hazeState != null) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.surfaceContainerLowest.copy(alpha = if (ext.isDark) 0.08f else 0.26f),
                                Color.Transparent,
                            ),
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .border(
                width = NoteKoiTokens.sizes.hairline,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        if (ext.isDark) colors.onSurface.copy(alpha = 0.16f) else colors.surfaceContainerLowest.copy(alpha = 0.90f),
                        borderColor,
                    ),
                ),
                shape = shape,
            ),
        content = content,
    )
}

/**
 * Pill-shaped SearchBar matching the redesign PNGs.
 * Supports either read-only tappable mode (for Home -> Library routing) or inline editing.
 */
@Composable
fun NoteKoiSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    readOnlyClick: (() -> Unit)? = null,
    showLeadingIcon: Boolean = false,
    isLoading: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val ext = NoteKoiTokens.colors
    val spacing = NoteKoiTokens.spacing
    val sizes = NoteKoiTokens.sizes
    val radii = NoteKoiTokens.radii
    val shape = RoundedCornerShape(radii.pill)

    val pillContainer = if (ext.isDark) {
        colors.surfaceContainerHigh
    } else {
        colors.surfaceContainerLowest.copy(alpha = 0.92f)
    }

    val searchInteractionSource = remember { MutableInteractionSource() }
    val interactionModifier = if (readOnlyClick != null) {
        Modifier
            .pressScale(searchInteractionSource)
            .clip(shape)
            .clickable(
                interactionSource = searchInteractionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = readOnlyClick,
            )
    } else {
        Modifier
    }

    Surface(
        color = pillContainer,
        contentColor = colors.onSurface,
        shape = shape,
        border = BorderStroke(sizes.hairline, ext.glassBorder),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sizes.searchBarHeight)
            .then(interactionModifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            if (showLeadingIcon) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (readOnlyClick != null) {
                    Text(
                        text = if (query.isBlank()) placeholder else query,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (query.isBlank()) colors.onSurfaceVariant else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = placeholder },
                    )
                }
            }
            if (isLoading && readOnlyClick == null) {
                CircularProgressIndicator(
                    color = colors.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(sizes.iconSm),
                )
            } else if (readOnlyClick == null && query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(sizes.minTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                }
            }
        }
    }
}

/**
 * Curved monochrome black header with a 1px border below, search bar, circular
 * notification bell, greeting/subtitle, and vector-drawn three-layer stack mark.
 */
@Composable
fun BookHeader(
    title: String,
    subtitle: String,
    searchPlaceholder: String,
    onSearchClick: () -> Unit,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAdminTone: Boolean = false,
    unreadNotificationCount: Int = 0,
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    onSearchSubmit: () -> Unit = onSearchClick,
    bottomOverlapSpace: Dp = 44.dp,
    animateBook: Boolean = true,
    applyStatusBarPadding: Boolean = true,
) {
    val ext = NoteKoiTokens.colors
    val colors = MaterialTheme.colorScheme
    val spacing = NoteKoiTokens.spacing
    val sizes = NoteKoiTokens.sizes

    val headerBrush = Brush.verticalGradient(
        colors = listOf(ext.headerGradientStart, ext.headerGradientEnd),
    )

    val reducedMotion = rememberIsReducedMotionEnabled()
    val floatOffsetDp: Float
    if (animateBook && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "stack_mark_motion")
        val floatAnim by transition.animateFloat(
            initialValue = 3f,
            targetValue = -6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "stack_mark_float_y",
        )
        floatOffsetDp = floatAnim
    } else {
        floatOffsetDp = 0f
    }

    val shape = RoundedCornerShape(
        bottomStart = 28.dp,
        bottomEnd = 28.dp,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(headerBrush)
            .border(
                width = Dp.Hairline,
                color = ext.headerBorder,
                shape = shape,
            )
            .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(
                start = spacing.lg,
                end = spacing.lg,
                top = spacing.md,
                bottom = bottomOverlapSpace,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        // Top Search + Notification Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            NoteKoiSearchBar(
                query = searchQuery,
                placeholder = searchPlaceholder,
                onQueryChange = { onSearchQueryChange?.invoke(it) },
                onSearch = onSearchSubmit,
                readOnlyClick = if (onSearchQueryChange == null) onSearchClick else null,
                modifier = Modifier.weight(1f),
            )

            val bellInteractionSource = remember { MutableInteractionSource() }
            val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f
            val bellDesc = if (unreadNotificationCount > 0) {
                "Inbox, $unreadNotificationCount unread"
            } else {
                "Inbox"
            }
            val badgeLabel = if (unreadNotificationCount > 99) "99+" else unreadNotificationCount.toString()

            if (unreadNotificationCount > 0 && isLargeFont) {
                Surface(
                    onClick = onNotificationClick,
                    interactionSource = bellInteractionSource,
                    shape = RoundedCornerShape(NoteKoiTokens.radii.pill),
                    color = if (ext.isDark) colors.surfaceContainerHigh else colors.surfaceContainerLowest.copy(alpha = 0.92f),
                    contentColor = colors.onSurface,
                    border = BorderStroke(sizes.hairline, ext.glassBorder),
                    modifier = Modifier
                        .defaultMinSize(minWidth = sizes.searchBarHeight, minHeight = sizes.searchBarHeight)
                        .pressScale(bellInteractionSource),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = bellDesc,
                            tint = colors.onSurface,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                        Surface(
                            color = ext.gold,
                            contentColor = ext.onGold,
                            shape = RoundedCornerShape(NoteKoiTokens.radii.pill),
                        ) {
                            Text(
                                text = badgeLabel,
                                style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            } else {
                Box(contentAlignment = Alignment.TopEnd) {
                    Surface(
                        onClick = onNotificationClick,
                        interactionSource = bellInteractionSource,
                        shape = CircleShape,
                        color = if (ext.isDark) colors.surfaceContainerHigh else colors.surfaceContainerLowest.copy(alpha = 0.92f),
                        contentColor = colors.onSurface,
                        border = BorderStroke(sizes.hairline, ext.glassBorder),
                        modifier = Modifier
                            .size(sizes.searchBarHeight)
                            .pressScale(bellInteractionSource),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = bellDesc,
                                tint = colors.onSurface,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }
                    }

                    if (unreadNotificationCount > 0) {
                        Surface(
                            color = ext.gold,
                            contentColor = ext.onGold,
                            shape = RoundedCornerShape(NoteKoiTokens.radii.pill),
                        ) {
                            Text(
                                text = badgeLabel,
                                style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }

        // Greeting + Vector Floating Book Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    color = ext.onAdminHeader,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = ext.onAdminHeaderMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FloatingBookIllustration(
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer { translationY = floatOffsetDp * density },
            )
        }
    }
}

/**
 * Three-layer stack vector mark on an 80x80 viewport with round caps and joins:
 * - top: M40 10 L70 25 L40 40 L10 25 Z, fill and stroke #FFFFFF (width 4)
 * - middle: M10 40 L40 55 L70 40, stroke #A2AAAD (width 6)
 * - bottom: M10 54 L40 69 L70 54, stroke #5C6366 (width 6)
 */
@Composable
fun FloatingBookIllustration(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") leftPageRotationDeg: Float = 0f,
    @Suppress("UNUSED_PARAMETER") rightPageRotationDeg: Float = 0f,
) {
    val topColor = Color(0xFFFFFFFF)
    val middleColor = Color(0xFFA2AAAD)
    val bottomColor = Color(0xFF5C6366)

    Canvas(modifier = modifier) {
        val sx = size.width / 80f
        val sy = size.height / 80f
        val strokeScale = (sx + sy) / 2f

        // Bottom layer: M10 54 L40 69 L70 54, stroke #5C6366, width 6
        val bottomPath = Path().apply {
            moveTo(10f * sx, 54f * sy)
            lineTo(40f * sx, 69f * sy)
            lineTo(70f * sx, 54f * sy)
        }
        drawPath(
            path = bottomPath,
            color = bottomColor,
            style = Stroke(
                width = 6f * strokeScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Middle layer: M10 40 L40 55 L70 40, stroke #A2AAAD, width 6
        val middlePath = Path().apply {
            moveTo(10f * sx, 40f * sy)
            lineTo(40f * sx, 55f * sy)
            lineTo(70f * sx, 40f * sy)
        }
        drawPath(
            path = middlePath,
            color = middleColor,
            style = Stroke(
                width = 6f * strokeScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Top layer: M40 10 L70 25 L40 40 L10 25 Z, fill and stroke #FFFFFF, width 4
        val topPath = Path().apply {
            moveTo(40f * sx, 10f * sy)
            lineTo(70f * sx, 25f * sy)
            lineTo(40f * sx, 40f * sy)
            lineTo(10f * sx, 25f * sy)
            close()
        }
        drawPath(path = topPath, color = topColor)
        drawPath(
            path = topPath,
            color = topColor,
            style = Stroke(
                width = 4f * strokeScale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
